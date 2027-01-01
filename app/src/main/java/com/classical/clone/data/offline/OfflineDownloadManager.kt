package com.classical.clone.data.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.db.ClassicalDao
import com.classical.clone.data.db.DownloadedTrackEntity
import com.classical.clone.data.lyrics.LyricLine
import com.classical.clone.data.lyrics.LyricSyllable
import com.classical.clone.data.lyrics.LyricWord
import com.classical.clone.data.lyrics.LyricsFetchResult
import com.classical.clone.data.lyrics.LyricsRepository
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.data.remote.LosslessStreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.Call
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * App-private offline download manager:
 *  - Saves resolved progressive audio streams atomically (.part -> .m4a/.flac) inside filesDir/offline_tracks/
 *  - Caches full synced lyrics (including word timings, bgText, subText) inside filesDir/offline_lyrics/
 *  - Persists metadata in Room (downloaded_tracks) with duplicate-download guards.
 */
class OfflineDownloadManager(
    private val context: Context,
    private val dao: ClassicalDao,
) {
    private val TAG = "OfflineDownloadMgr"
    private val tracksDir: File get() = File(context.filesDir, "offline_tracks").apply { mkdirs() }
    private val lyricsDir: File get() = File(context.filesDir, "offline_lyrics").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _downloadingIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadingIds: StateFlow<Set<String>> = _downloadingIds.asStateFlow()

    /** Per-track progress: -1f = resolving stream, 0f..1f = downloading bytes. */
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _activeTrackTitles = MutableStateFlow<Map<String, String>>(emptyMap())
    val activeTrackTitles: StateFlow<Map<String, String>> = _activeTrackTitles.asStateFlow()

    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()
    private val batchSemaphore = Semaphore(2)

    fun isWifiConnected(): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun cancelDownload(trackId: String) {
        cancelledIds.add(trackId)
        activeCalls.remove(trackId)?.cancel()
        activeJobs.remove(trackId)?.cancel()
        _downloadingIds.update { it - trackId }
        _downloadProgress.update { it - trackId }
        _activeTrackTitles.update { it - trackId }
    }

    fun cancelAllDownloads() {
        val ids = (_downloadingIds.value + activeCalls.keys + activeJobs.keys).toSet()
        for (id in ids) cancelDownload(id)
    }

    fun getTotalOfflineBytes(): Long {
        val audioBytes = tracksDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        val lyricsBytes = lyricsDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        return audioBytes + lyricsBytes
    }

    fun enqueueBatchDownload(
        tracks: List<MovementTrack>,
        preferLossless: Boolean,
        wifiOnly: Boolean,
        scope: CoroutineScope,
        onComplete: (downloaded: Int, failed: Int, skippedWifi: Boolean) -> Unit = { _, _, _ -> },
    ) {
        if (wifiOnly && !isWifiConnected()) {
            onComplete(0, 0, true)
            return
        }
        val toDownload = tracks.filter { getLocalAudioFile(it.id) == null && !_downloadingIds.value.contains(it.id) }
        if (toDownload.isEmpty()) {
            onComplete(0, 0, false)
            return
        }
        scope.launch(Dispatchers.IO) {
            var ok = 0
            var fail = 0
            val jobs = toDownload.map { trk ->
                launch {
                    batchSemaphore.withPermit {
                        if (cancelledIds.contains(trk.id)) return@withPermit
                        val res = downloadTrack(trk, preferLossless = preferLossless, wifiOnly = wifiOnly)
                        if (res.isSuccess) ok++ else fail++
                    }
                }.also { activeJobs[trk.id] = it }
            }
            jobs.forEach { runCatching { it.join() } }
            onComplete(ok, fail, false)
        }
    }

    private fun safeFileName(trackId: String): String =
        trackId.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)

    fun getLocalAudioFile(trackId: String): File? {
        val base = safeFileName(trackId)
        val candidates = listOf(
            File(tracksDir, "$base.flac"),
            File(tracksDir, "$base.m4a"),
            File(tracksDir, "$base.webm"),
        )
        return candidates.firstOrNull { it.exists() && it.length() > 4_096L }
    }

    fun readOfflineLyrics(trackId: String): LyricsFetchResult? = runCatching {
        val file = File(lyricsDir, "${safeFileName(trackId)}.json")
        if (!file.exists() || file.length() < 10L) return@runCatching null
        val root = JSONObject(file.readText())
        val source = root.optString("source", "Offline")
        val isWord = root.optBoolean("isWordSynced", false)
        val arr = root.optJSONArray("lines") ?: return@runCatching null
        val lines = mutableListOf<LyricLine>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val words = mutableListOf<LyricWord>()
            val wArr = o.optJSONArray("words")
            if (wArr != null) {
                for (j in 0 until wArr.length()) {
                    val wo = wArr.optJSONObject(j) ?: continue
                    val wText = wo.optString("text", "")
                    val ws = wo.optLong("startMs", 0L)
                    val we = wo.optLong("endMs", ws)
                    words.add(
                        LyricWord(
                            startMs = ws,
                            endMs = we,
                            text = wText,
                            syllables = listOf(LyricSyllable(ws, we, 0, wText.length)),
                        ),
                    )
                }
            }
            lines.add(
                LyricLine(
                    timeMs = o.optLong("timeMs", 0L),
                    endMs = o.optLong("endMs", 0L),
                    text = o.optString("text", ""),
                    words = words,
                    alignEnd = o.optBoolean("alignEnd", false),
                    bgText = o.optString("bgText", "").takeIf { it.isNotBlank() },
                    subText = o.optString("subText", "").takeIf { it.isNotBlank() },
                ),
            )
        }
        if (lines.isEmpty()) null else LyricsFetchResult(lines, "$source (Offline)", isWord)
    }.getOrNull()

    suspend fun downloadTrack(
        track: MovementTrack,
        preferLossless: Boolean,
        wifiOnly: Boolean = false,
    ): Result<File> = withContext(Dispatchers.IO) {
        getLocalAudioFile(track.id)?.let { existing ->
            return@withContext Result.success(existing)
        }
        if (wifiOnly && !isWifiConnected()) {
            return@withContext Result.failure(IllegalStateException("Wi-Fi only downloads enabled"))
        }
        if (_downloadingIds.value.contains(track.id)) {
            return@withContext Result.failure(IllegalStateException("Already downloading"))
        }
        cancelledIds.remove(track.id)
        _downloadingIds.update { it + track.id }
        _downloadProgress.update { it + (track.id to -1f) }
        _activeTrackTitles.update { it + (track.id to track.title) }
        try {
            // 1. Resolve audio stream URL (Lossless FLAC first if enabled, else InnerTube progressive)
            var streamUrl: String? = null
            var ext = "m4a"
            var codec = "Opus"
            var bitrate = 160

            if (preferLossless) {
                val flac = runCatching {
                    LosslessStreamResolver.resolve(track.title, track.artists.ifBlank { track.composerName }, track.durationMs)
                }.getOrNull()
                if (flac != null && !flac.url.contains(".m3u8") && !flac.url.contains(".mpd")) {
                    streamUrl = flac.url
                    ext = "flac"
                    codec = flac.codecLabel
                    bitrate = flac.bitrateKbps
                }
            }

            if (streamUrl == null) {
                val vid = track.youtubeVideoId?.takeIf { it.isNotBlank() } ?: runCatching {
                    InnerTubeClient.searchSongs("${track.title} ${track.artists}".trim(), limit = 3)
                        .firstOrNull()?.videoId
                }.getOrNull()
                if (!vid.isNullOrBlank()) {
                    val resolved = runCatching { InnerTubeClient.resolveStream(vid) }.getOrNull()
                    if (resolved != null && !resolved.url.contains(".m3u8") && !resolved.url.contains(".mpd")) {
                        streamUrl = resolved.url
                        ext = if (resolved.codecLabel.contains("Opus", ignoreCase = true)) "webm" else "m4a"
                        codec = resolved.codecLabel
                        bitrate = resolved.bitrateKbps
                    }
                }
            }

            val finalUrl = streamUrl ?: return@withContext Result.failure(IllegalStateException("No downloadable stream found"))

            // 2. Atomic download to .part -> renameTo final file
            val safe = safeFileName(track.id)
            val partFile = File(tracksDir, "$safe.$ext.part")
            val destFile = File(tracksDir, "$safe.$ext")

            if (cancelledIds.contains(track.id)) {
                return@withContext Result.failure(CancellationException("Cancelled"))
            }
            val reqBuilder = Request.Builder().url(finalUrl)
            if (finalUrl.contains("googlevideo.com", ignoreCase = true) || finalUrl.contains("youtube.com", ignoreCase = true)) {
                for ((k, v) in InnerTubeClient.headersForStreamUrl(finalUrl)) {
                    reqBuilder.header(k, v)
                }
            } else {
                reqBuilder.header("User-Agent", "com.google.android.apps.youtube.music/7.16.53 (Linux; U; Android 14) gzip")
            }
            val call = client.newCall(reqBuilder.build())
            activeCalls[track.id] = call

            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                val totalBytes = body.contentLength()
                var downloadedBytes = 0L
                var lastReportedPct = -1
                FileOutputStream(partFile).use { out ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            if (cancelledIds.contains(track.id)) {
                                throw CancellationException("Download cancelled")
                            }
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                val frac = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                val pct = (frac * 100f).toInt()
                                if (pct != lastReportedPct) {
                                    lastReportedPct = pct
                                    _downloadProgress.update { it + (track.id to frac) }
                                }
                            }
                        }
                    }
                }
            }

            if (!partFile.exists() || partFile.length() < 4_096L) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded file too small"))
            }
            if (destFile.exists()) destFile.delete()
            if (!partFile.renameTo(destFile)) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Failed to finalize offline file"))
            }

            // 3. Cache synced lyrics alongside audio (best effort)
            runCatching {
                val lyrics = LyricsRepository.fetchLyrics(
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    durationMs = track.durationMs,
                )
                if (lyrics != null && lyrics.lines.isNotEmpty()) {
                    writeOfflineLyrics(track.id, lyrics)
                }
            }

            // 4. Insert Room record AFTER atomic file finalize
            dao.upsertDownloadedTrack(
                DownloadedTrackEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    durationMs = track.durationMs,
                    artworkUri = track.artwork.uri,
                    localPath = destFile.absolutePath,
                    codecLabel = codec,
                    bitrateKbps = bitrate,
                    sizeBytes = destFile.length(),
                ),
            )
            Log.d(TAG, "Downloaded '${track.title}' (${destFile.length() / 1024} KB, $codec)")
            Result.success(destFile)
        } catch (t: Throwable) {
            Log.w(TAG, "Download failed for '${track.title}': ${t.message}")
            Result.failure(t)
        } finally {
            activeCalls.remove(track.id)
            activeJobs.remove(track.id)
            cancelledIds.remove(track.id)
            _downloadingIds.update { it - track.id }
            _downloadProgress.update { it - track.id }
            _activeTrackTitles.update { it - track.id }
        }
    }

    suspend fun removeDownload(trackId: String) = withContext(Dispatchers.IO) {
        cancelDownload(trackId)
        getLocalAudioFile(trackId)?.delete()
        File(lyricsDir, "${safeFileName(trackId)}.json").delete()
        dao.deleteDownloadedTrack(trackId)
    }

    suspend fun removeAllDownloads(trackIds: List<String>) = withContext(Dispatchers.IO) {
        cancelAllDownloads()
        tracksDir.listFiles()?.forEach { runCatching { it.delete() } }
        lyricsDir.listFiles()?.forEach { runCatching { it.delete() } }
        for (id in trackIds) {
            dao.deleteDownloadedTrack(id)
        }
    }

    private fun writeOfflineLyrics(trackId: String, result: LyricsFetchResult) {
        val linesArr = JSONArray()
        for (line in result.lines) {
            val wArr = JSONArray()
            for (w in line.words) {
                wArr.put(
                    JSONObject()
                        .put("startMs", w.startMs)
                        .put("endMs", w.endMs)
                        .put("text", w.text),
                )
            }
            linesArr.put(
                JSONObject()
                    .put("timeMs", line.timeMs)
                    .put("endMs", line.endMs)
                    .put("text", line.text)
                    .put("alignEnd", line.alignEnd)
                    .put("bgText", line.bgText ?: "")
                    .put("subText", line.subText ?: "")
                    .put("words", wArr),
            )
        }
        val root = JSONObject()
            .put("source", result.source)
            .put("isWordSynced", result.isWordSynced)
            .put("lines", linesArr)
        File(lyricsDir, "${safeFileName(trackId)}.json").writeText(root.toString())
    }
}
