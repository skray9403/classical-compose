package com.classical.clone.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Ported directly from Laya (https://github.com/impin2rex/Laya, GPL-3.0):
 * Races LyricsPlus v2 syllable-synced mirrors (Apple Music / Musixmatch / QQ Music) in parallel
 * with LRCLIB synced LRC fallback, cancelling losing OkHttp sockets immediately on first win.
 */
object LyricsRepository {
    private val LYRICS_PLUS_MIRRORS = listOf(
        "https://lyricsplus.atomix.one",
        "https://lyricsplus.binimum.org",
        "https://lyricsplus.prjktla.my.id",
        "https://lyricsplus.prjktla.workers.dev",
        "https://lyricsplus-seven.vercel.app",
        "https://lyrics-plus-backend.vercel.app",
    )
    private const val LRCLIB_BASE = "https://lrclib.net/api"
    private const val USER_AGENT = "ClassicalCompose/1.0 (Android; Laya Lyrics Engine)"

    private val lrcStamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{2,3}))?]""")
    private val cache = ConcurrentHashMap<String, LyricsFetchResult>()

    @Volatile
    private var lastGoodMirror: String? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist)
        val key = "${cleanTitle.lowercase()}|${cleanArtist.lowercase()}"
        cache[key]?.let { return@withContext it }

        coroutineScope {
            val plusDeferred = async { fetchLyricsPlusRace(cleanTitle, cleanArtist, album, durationMs) }
            val lrcDeferred = async { fetchLrcLib(cleanTitle, cleanArtist, durationMs) }

            // Give syllable-synced LyricsPlus up to 2.2s to win; otherwise use synced LRCLIB immediately
            val plusResult = withTimeoutOrNull(2_200L) { plusDeferred.await() }
            if (plusResult != null) {
                lrcDeferred.cancel()
                cache[key] = plusResult
                return@coroutineScope plusResult
            }

            val lrcResult = lrcDeferred.await()
            if (lrcResult != null) {
                plusDeferred.cancel()
                cache[key] = lrcResult
                return@coroutineScope lrcResult
            }

            // If LRCLIB had nothing, allow LyricsPlus remaining time up to 3.5s
            val latePlus = withTimeoutOrNull(3_500L) { plusDeferred.await() }
            if (latePlus != null) {
                cache[key] = latePlus
                return@coroutineScope latePlus
            }
            plusDeferred.cancel()
            null
        }
    }

    private suspend fun fetchLyricsPlusRace(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = coroutineScope {
        val preferred = lastGoodMirror
        val hosts = if (preferred != null) {
            listOf(preferred) + LYRICS_PLUS_MIRRORS.filterNot { it == preferred }
        } else {
            LYRICS_PLUS_MIRRORS
        }

        val results = Channel<Pair<String, LyricsFetchResult?>>(capacity = hosts.size)
        val jobs = hosts.map { host ->
            launch {
                val res = try {
                    fetchLyricsPlusHost(host, title, artist, album, durationMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                results.trySend(host to res)
            }
        }

        var winner: LyricsFetchResult? = null
        try {
            repeat(hosts.size) {
                val (host, res) = results.receive()
                if (res != null) {
                    lastGoodMirror = host
                    winner = res
                    return@repeat
                }
            }
        } finally {
            jobs.forEach { it.cancel() }
            results.close()
        }
        winner
    }

    private suspend fun fetchLyricsPlusHost(
        host: String,
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? {
        val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .addQueryParameter("artist", artist)
            .apply {
                val sec = durationMs / 1000L
                if (sec > 0) addQueryParameter("duration", sec.toString())
                if (!album.isNullOrBlank()) addQueryParameter("album", cleanQuery(album))
            }
            .build()
        val body = httpGetCancellable(url.toString()) ?: return null
        val lines = parseLyricsPlusV2(body)
        if (!isValidLyricsMatch(lines, durationMs)) return null
        val isWord = lines.any { it.isWordSynced }
        return LyricsFetchResult(lines, if (isWord) "Apple Music" else "LyricsPlus", isWord)
    }

    private fun parseLyricsPlusV2(body: String): List<LyricLine> = runCatching {
        val root = JSONObject(body)
        val arr = root.optJSONArray("lyrics") ?: return@runCatching emptyList()
        val parsed = mutableListOf<LyricLine>()

        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val start = item.optLong("time", -1L)
            if (start < 0L) continue
            val duration = item.optLong("duration", 0L).coerceAtLeast(0L)
            val syllabus = item.optJSONArray("syllabus")
            val words = if (syllabus != null && syllabus.length() > 0) {
                mergeLyricsPlusSyllables(syllabus)
            } else {
                emptyList()
            }
            val alignEnd = item.optJSONObject("element")?.optString("singer", "")?.let {
                it.equals("v2", ignoreCase = true) || it.equals("v2000", ignoreCase = true)
            } == true

            if (words.isNotEmpty()) {
                val lineStart = minOf(start, words.first().startMs)
                val lineEnd = maxOf(start + duration, words.last().endMs)
                parsed.add(
                    LyricLine(
                        timeMs = lineStart,
                        endMs = lineEnd,
                        text = words.joinToString(" ") { it.text },
                        words = words,
                        alignEnd = alignEnd,
                    ),
                )
            } else {
                val text = item.optString("text", "").trim()
                if (text.isNotEmpty()) {
                    parsed.add(
                        LyricLine(
                            timeMs = start,
                            endMs = if (duration > 0L) start + duration else start + 4_000L,
                            text = text,
                            words = emptyList(),
                            alignEnd = alignEnd,
                        ),
                    )
                }
            }
        }

        parsed.sortBy { it.timeMs }
        parsed.mapIndexed { idx, line ->
            val nextStart = parsed.getOrNull(idx + 1)?.timeMs
            val end = when {
                line.endMs > line.timeMs -> line.endMs
                nextStart != null && nextStart > line.timeMs -> nextStart
                else -> line.timeMs + 4_500L
            }
            line.copy(endMs = end)
        }
    }.getOrDefault(emptyList())

    private fun mergeLyricsPlusSyllables(arr: JSONArray): List<LyricWord> {
        val words = mutableListOf<LyricWord>()
        val group = mutableListOf<Triple<Long, Long, String>>()

        fun flush() {
            if (group.isEmpty()) return
            val sb = StringBuilder()
            val syllables = mutableListOf<LyricSyllable>()
            for ((s, e, t) in group) {
                val startChar = sb.length
                sb.append(t)
                syllables.add(LyricSyllable(s, maxOf(s, e), startChar, sb.length))
            }
            val wordText = sb.toString()
            if (wordText.isNotEmpty()) {
                words.add(
                    LyricWord(
                        startMs = group.first().first,
                        endMs = group.maxOf { it.second },
                        text = wordText,
                        syllables = LyricSyllable.normalized(syllables, wordText.length),
                    ),
                )
            }
            group.clear()
        }

        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            val raw = sObj.optString("text", "")
            val t = sObj.optLong("time", -1L)
            val d = sObj.optLong("duration", 0L).coerceAtLeast(0L)
            if (raw.isEmpty() || t < 0L) continue
            val leadingSpace = raw.first().isWhitespace()
            val trailingSpace = raw.last().isWhitespace()
            val trimmed = raw.trim()
            if (leadingSpace) flush()
            if (trimmed.isNotEmpty()) {
                group.add(Triple(t, t + d, trimmed))
            }
            if (trailingSpace) flush()
        }
        flush()
        return words
    }

    private suspend fun fetchLrcLib(
        title: String,
        artist: String,
        durationMs: Long,
    ): LyricsFetchResult? {
        val seconds = (durationMs / 1000L).toInt()
        val exactUrl = "$LRCLIB_BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply { if (seconds > 0) addQueryParameter("duration", seconds.toString()) }
            .build()
        val exactSynced = httpGetCancellable(exactUrl.toString())?.let { body ->
            runCatching { JSONObject(body).optString("syncedLyrics", "").takeIf { it.isNotBlank() } }.getOrNull()
        }
        val syncedLrc = exactSynced ?: run {
            val searchUrl = "$LRCLIB_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
                .build()
            val arrBody = httpGetCancellable(searchUrl.toString()) ?: return null
            val arr = runCatching { JSONArray(arrBody) }.getOrNull() ?: return null
            var bestLrc: String? = null
            var bestDiff = Double.MAX_VALUE
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lrc = obj.optString("syncedLyrics", "")
                if (lrc.isBlank()) continue
                val dur = obj.optDouble("duration", seconds.toDouble())
                val diff = abs(dur - seconds)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestLrc = lrc
                }
            }
            bestLrc
        } ?: return null

        val lines = parseLrc(syncedLrc)
        return if (lines.isEmpty()) null else LyricsFetchResult(lines, "LRCLIB", false)
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val raw = mutableListOf<Pair<Long, String>>()
        for (line in lrc.lineSequence()) {
            val match = lrcStamp.find(line) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val fracStr = match.groupValues[3]
            val fracMs = when (fracStr.length) {
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val ms = (min * 60L + sec) * 1000L + fracMs
            val text = line.substring(match.range.last + 1).trim()
            if (text.isNotEmpty()) raw.add(ms to text)
        }
        raw.sortBy { it.first }
        return raw.mapIndexed { idx, (start, text) ->
            val end = raw.getOrNull(idx + 1)?.first?.takeIf { it > start } ?: (start + 4_500L)
            LyricLine(timeMs = start, endMs = end, text = text, words = emptyList())
        }
    }


    /**
     * Rejects truncated, stub, or corrupted lyric matches (e.g. a 5-line repetitive stub
     * covering only 10 seconds of a 5-minute song) so we cleanly fall back to LRCLIB.
     */
    internal fun isValidLyricsMatch(lines: List<LyricLine>, durationMs: Long): Boolean {
        if (lines.isEmpty()) return false
        val normalizedTexts = lines.map { it.text.trim().lowercase() }.filter { it.isNotEmpty() }
        if (normalizedTexts.isEmpty()) return false

        // Reject corrupt repetitive stubs where >= 60% of all lines are the exact same phrase
        if (normalizedTexts.size >= 4) {
            val mostCommonCount = normalizedTexts.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
            if (mostCommonCount.toFloat() / normalizedTexts.size.toFloat() >= 0.60f && normalizedTexts.size < 16) {
                return false
            }
        }

        // For full-length songs (>= 90s), require reasonable line count & >= 35% timestamp coverage
        if (durationMs >= 90_000L) {
            if (lines.size < 6) return false
            val lastEnd = maxOf(lines.last().timeMs, lines.last().endMs)
            if (lastEnd < (durationMs * 0.35).toLong()) return false
        }
        return true
    }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\s*\((Official|Audio|Video|Lyrics|Remastered|From\s+[^)]*).*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[.*?]"""), "")
            .replace(Regex("""\s*-\s*Single$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private suspend fun httpGetCancellable(url: String): String? = suspendCancellableCoroutine { cont ->
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
                if (cont.isActive) cont.resume(result)
            }
        })
    }
}
