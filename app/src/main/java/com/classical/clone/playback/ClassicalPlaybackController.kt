package com.classical.clone.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.RepeatMode
import com.classical.clone.data.db.ClassicalDao
import com.classical.clone.data.db.RecentTrackEntity
import com.classical.clone.data.remote.AppleMusicMetadataClient
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.service.ClassicalMediaService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class PlaybackUiState(
    val currentTrack: MovementTrack? = null,
    val queue: List<MovementTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 60_000L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val codecLabel: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val isLosslessStream: Boolean = false,
    val streamSource: String = "",
)

class ClassicalPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dao: ClassicalDao,
    private val appleClient: AppleMusicMetadataClient,
) {
    companion object {
        private const val TAG = "ClassicalPlayback"
    }

    private var controller: MediaController? = null
    private var loadJob: Job? = null
    private var upNextJob: Job? = null
    private var tickerJob: Job? = null
    private var lastClientUsed: String? = null
    private var retriedTrackId: String? = null
    private val resolvedVideoIdCache = mutableMapOf<String, String>()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true) }
                Player.STATE_READY -> {
                    val realDur = controller?.duration?.takeIf { it > 0 } ?: _state.value.durationMs
                    _state.update { it.copy(isBuffering = false, durationMs = realDur) }
                }
                Player.STATE_ENDED -> {
                    _state.update { it.copy(isBuffering = false) }
                    handleTrackEnded()
                }
                else -> _state.update { it.copy(isBuffering = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer error (${error.errorCodeName}): ${error.message}", error)
            val cur = _state.value.currentTrack
            _state.update { it.copy(isBuffering = false, isPlaying = false) }
            if (cur != null && retriedTrackId != cur.id) {
                retriedTrackId = cur.id
                val skip = lastClientUsed?.let { setOf(it) } ?: emptySet()
                Log.w(TAG, "Retrying ${cur.title} skipping client $skip")
                loadAndPlay(cur, skipClients = skip)
            }
        }
    }

    init {
        connectSession()
        startPositionTicker()
    }

    private fun connectSession() {
        scope.launch(Dispatchers.Main) {
            runCatching {
                val token = SessionToken(context, ComponentName(context, ClassicalMediaService::class.java))
                val mc = MediaController.Builder(context, token).buildAsync().await()
                controller = mc
                mc.addListener(playerListener)
                if (mc.mediaItemCount > 0) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0 } ?: _state.value.durationMs
                    _state.update {
                        it.copy(
                            isPlaying = mc.isPlaying,
                            positionMs = pos,
                            durationMs = dur,
                        )
                    }
                }
            }.onFailure { Log.e(TAG, "connectSession failed", it) }
        }
    }

    private suspend fun ensureController(): MediaController? {
        controller?.let { return it }
        return runCatching {
            val token = SessionToken(context, ComponentName(context, ClassicalMediaService::class.java))
            val mc = MediaController.Builder(context, token).buildAsync().await()
            controller = mc
            mc.addListener(playerListener)
            mc
        }.onFailure { Log.e(TAG, "ensureController failed", it) }.getOrNull()
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val cur = _state.value
                val mc = controller
                if (cur.currentTrack != null && mc != null && mc.isPlaying) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0 } ?: cur.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(200L)
            }
        }
    }

    /** Restores last played track(s) from Room on app restart so it never resets to the old mockup. */
    fun restoreLastTracks(tracks: List<MovementTrack>) {
        if (tracks.isEmpty()) return
        val cur = _state.value
        if (cur.isPlaying || (cur.currentTrack != null && !cur.currentTrack.id.startsWith("trk_"))) return
        val first = tracks.first()
        _state.update {
            it.copy(
                currentTrack = first,
                queue = tracks,
                currentIndex = 0,
                positionMs = 0L,
                durationMs = first.durationMs,
            )
        }
        if (!first.youtubeVideoId.isNullOrBlank() && tracks.size <= 1) {
            fetchYouTubeUpNext(first)
        }
    }

    fun primeDefault(tracks: List<MovementTrack>) {
        if (_state.value.currentTrack == null && tracks.isNotEmpty()) {
            _state.update {
                it.copy(
                    currentTrack = tracks.first(),
                    queue = tracks,
                    currentIndex = 0,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = tracks.first().durationMs,
                )
            }
        }
    }

    fun playQueue(tracks: List<MovementTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val idx = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[idx]
        retriedTrackId = null
        _state.update {
            it.copy(
                currentTrack = track,
                queue = tracks,
                currentIndex = idx,
                positionMs = 0L,
                durationMs = track.durationMs,
                isBuffering = true,
            )
        }
        loadAndPlay(track)
        recordRecent(track)
        if (!track.youtubeVideoId.isNullOrBlank() && tracks.size <= 1) {
            fetchYouTubeUpNext(track)
        }
    }

    fun playNextInQueue(track: MovementTrack) {
        _state.update { cur ->
            val list = cur.queue.toMutableList()
            val insertAt = (cur.currentIndex + 1).coerceIn(0, list.size)
            list.add(insertAt, track)
            cur.copy(queue = list)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _state.update { cur ->
            if (fromIndex !in cur.queue.indices || toIndex !in cur.queue.indices) return@update cur
            val list = cur.queue.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            val newCurrentIdx = list.indexOfFirst { it.id == cur.currentTrack?.id }
            cur.copy(queue = list, currentIndex = newCurrentIdx)
        }
    }

    fun togglePlayPause() {
        val track = _state.value.currentTrack ?: return
        val mc = controller
        if (mc == null || mc.mediaItemCount == 0 || mc.playbackState == Player.STATE_IDLE) {
            retriedTrackId = null
            loadAndPlay(track)
        } else if (mc.isPlaying) {
            mc.pause()
        } else {
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        val mc = controller
        if (mc != null && mc.mediaItemCount > 0) {
            mc.seekTo(clamped)
        }
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val nextIdx = (cur.currentIndex + 1) % cur.queue.size
        playQueue(cur.queue, nextIdx)
    }

    fun skipPrevious() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        if (cur.positionMs > 3_000L) {
            seekTo(0L)
        } else {
            val prevIdx = if (cur.currentIndex <= 0) cur.queue.lastIndex else cur.currentIndex - 1
            playQueue(cur.queue, prevIdx)
        }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    private fun handleTrackEnded() {
        val cur = _state.value
        when (cur.repeatMode) {
            RepeatMode.ONE -> {
                controller?.seekTo(0L)
                controller?.play()
            }
            RepeatMode.ALL -> skipNext()
            RepeatMode.OFF -> {
                if (cur.currentIndex + 1 < cur.queue.size) {
                    skipNext()
                } else {
                    _state.update { it.copy(isPlaying = false) }
                }
            }
        }
    }

    private fun recordRecent(track: MovementTrack) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                dao.upsertRecentTrack(
                    RecentTrackEntity(
                        trackId = track.id,
                        videoId = track.youtubeVideoId,
                        title = track.title,
                        artist = track.artists,
                        album = track.workTitle,
                        durationMs = track.durationMs,
                        artworkUri = track.artwork.uri,
                    ),
                )
            }
        }
    }

    private fun fetchYouTubeUpNext(seedTrack: MovementTrack) {
        val vid = seedTrack.youtubeVideoId ?: return
        upNextJob?.cancel()
        upNextJob = scope.launch(Dispatchers.IO) {
            val recs = InnerTubeClient.getUpNextRecommendations(vid, limit = 12)
            if (recs.isEmpty()) return@launch
            val enriched = recs.map { rec ->
                async {
                    val apple = appleClient.enrich(rec.title, rec.artist)
                    val artUrl = apple?.artworkUrl ?: rec.youtubeThumbnailUrl
                    MovementTrack(
                        id = "yt_${rec.videoId}",
                        recordingId = "yt_rec_${rec.videoId}",
                        workId = "yt_work_${rec.videoId}",
                        workTitle = apple?.albumName ?: rec.album,
                        composerName = apple?.canonicalArtist ?: rec.artist,
                        composerShort = (apple?.canonicalArtist ?: rec.artist).uppercase().take(18),
                        catalogNumber = "",
                        title = apple?.canonicalTitle ?: rec.title,
                        artists = apple?.canonicalArtist ?: rec.artist,
                        durationMs = rec.durationMs,
                        artwork = ArtworkPalette(
                            primary = Color(0xFF282830),
                            secondary = Color(0xFF42424E),
                            accent = Color(0xFFFA2D48),
                            monogram = rec.title.take(2).uppercase(),
                            uri = artUrl,
                        ),
                        youtubeVideoId = rec.videoId,
                        recordLabel = "YouTube Music",
                    )
                }
            }.awaitAll()

            _state.update { cur ->
                if (cur.currentTrack?.youtubeVideoId != vid) cur
                else cur.copy(queue = listOf(cur.currentTrack) + enriched, currentIndex = 0)
            }
        }
    }

    private fun loadAndPlay(track: MovementTrack, skipClients: Set<String> = emptySet()) {
        loadJob?.cancel()
        loadJob = scope.launch(Dispatchers.Main) {
            _state.update { it.copy(isBuffering = true) }
            val mc = ensureController() ?: run {
                _state.update { it.copy(isBuffering = false) }
                return@launch
            }

            // Play exact YouTube videoId directly when present; otherwise run strict title+artist+duration match
            val effectiveVideoId = track.youtubeVideoId?.takeIf { it.isNotBlank() }
                ?: resolvedVideoIdCache[track.id]
                ?: if (track.audioUri.isNullOrBlank()) {
                    val matched = InnerTubeClient.findBestSongMatch(
                        title = track.title,
                        artist = track.artists.ifBlank { track.composerName },
                        targetDurationMs = track.durationMs,
                    )
                    matched?.videoId?.also { resolvedVideoIdCache[track.id] = it }
                } else {
                    null
                }

            val bundle = when {
                !effectiveVideoId.isNullOrBlank() -> {
                    val resolved = InnerTubeClient.resolveStream(effectiveVideoId, skipClients = skipClients)
                    if (resolved != null) {
                        lastClientUsed = resolved.clientName
                        StreamBundle(
                            uri = Uri.parse(resolved.url),
                            codec = resolved.codecLabel,
                            bitrate = resolved.bitrateKbps,
                            sampleRate = resolved.sampleRateHz,
                            lossless = resolved.isLossless,
                            source = resolved.sourceName,
                        )
                    } else {
                        null
                    }
                }
                !track.audioUri.isNullOrBlank() -> {
                    StreamBundle(Uri.parse(track.audioUri), "Local", 0, 48000, true, "Local Library")
                }
                else -> null
            }

            if (bundle == null) {
                Log.w(TAG, "Unable to resolve playable stream for '${track.title}' by '${track.artists}'")
                _state.update { it.copy(isBuffering = false, isPlaying = false) }
                return@launch
            }

            _state.update {
                it.copy(
                    codecLabel = bundle.codec,
                    bitrateKbps = bundle.bitrate,
                    sampleRateHz = bundle.sampleRate,
                    isLosslessStream = bundle.lossless,
                    streamSource = bundle.source,
                )
            }

            val metaBuilder = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artists)
                .setAlbumTitle(track.workTitle)
            track.artwork.uri?.takeIf { it.isNotBlank() }?.let { art ->
                metaBuilder.setArtworkUri(Uri.parse(art))
            }

            val mediaItem = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(bundle.uri)
                .setMediaMetadata(metaBuilder.build())
                .build()

            Log.d(TAG, "Playing ${track.title} from ${bundle.source} (${bundle.codec} ${bundle.bitrate}kbps)")
            mc.setMediaItem(mediaItem)
            mc.prepare()
            mc.play()
            if (!effectiveVideoId.isNullOrBlank() && _state.value.queue.size <= 1) {
                fetchYouTubeUpNext(track.copy(youtubeVideoId = effectiveVideoId))
            }
        }
    }

    private data class StreamBundle(
        val uri: Uri,
        val codec: String,
        val bitrate: Int,
        val sampleRate: Int,
        val lossless: Boolean,
        val source: String,
    )

    private fun getOrGeneratePreviewWav(track: MovementTrack): File {
        val out = File(context.cacheDir, "preview_${track.id}.wav")
        if (out.exists() && out.length() > 44) return out

        val sampleRate = 22_050
        val seconds = ((track.durationMs / 1000L).coerceIn(18L, 60L)).toInt()
        val totalSamples = sampleRate * seconds
        val pcm = ByteArray(totalSamples * 2)
        val ratios = doubleArrayOf(1.0, 1.25, 1.5, 2.0, 1.5, 1.25, 1.125, 1.5)
        val noteLen = sampleRate * 3 / 4
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until totalSamples) {
            val noteIdx = (i / noteLen) % ratios.size
            val local = (i % noteLen).toDouble() / sampleRate
            val freq = track.previewBaseFreqHz * ratios[noteIdx]
            val env = (1.0 - exp(-local * 38.0)) * exp(-local * 2.8)
            val fundamental = sin(2.0 * PI * freq * local)
            val harmonic2 = 0.28 * sin(2.0 * PI * freq * 2.0 * local)
            val harmonic3 = 0.10 * sin(2.0 * PI * freq * 3.0 * local)
            val sample = ((fundamental + harmonic2 + harmonic3) * env * 0.26 * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            buf.putShort(sample)
        }

        FileOutputStream(out).use { fos ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + pcm.size)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1)
            header.putShort(1)
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2)
            header.putShort(16)
            header.put("data".toByteArray())
            header.putInt(pcm.size)
            fos.write(header.array())
            fos.write(pcm)
        }
        return out
    }

    fun release() {
        tickerJob?.cancel()
        loadJob?.cancel()
        upNextJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }
}
