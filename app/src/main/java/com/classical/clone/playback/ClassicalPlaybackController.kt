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
import com.classical.clone.data.remote.LosslessStreamResolver
import com.classical.clone.data.remote.ResolvedStream
import com.classical.clone.service.ClassicalMediaService
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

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
    private val isLosslessEnabled: () -> Boolean = { true },
    private val offlineFileResolver: (String) -> java.io.File? = { null },
) {
    companion object {
        private const val TAG = "ClassicalPlayback"
        private const val LOSSLESS_GRACE_MS = 1_500L
        private const val MAX_PLAYBACK_RETRIES = 2
    }

    private var controller: MediaController? = null
    private var loadJob: Job? = null
    private var preResolveJob: Job? = null
    private var upNextJob: Job? = null
    private var tickerJob: Job? = null
    private var loadGeneration: Long = 0L
    private var lastClientUsed: String? = null
    private var retryTrackId: String? = null
    private var retryCount: Int = 0
    private val failedClients = mutableSetOf<String>()
    private var failedLosslessForTrack: Boolean = false
    private val resolvedVideoIdCache = ConcurrentHashMap<String, String>()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private fun isControllerSyncedWithCurrent(mc: MediaController?, cur: PlaybackUiState = _state.value): Boolean {
        val trackId = cur.currentTrack?.id ?: return false
        val loadedId = mc?.currentMediaItem?.mediaId ?: return false
        return loadedId == trackId
    }

    private fun resetRetryState() {
        retryTrackId = null
        retryCount = 0
        failedClients.clear()
        failedLosslessForTrack = false
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val synced = isControllerSyncedWithCurrent(controller)
            if (isPlaying && !synced) {
                Log.w(TAG, "Ignoring isPlaying=true for mismatched mediaId=${controller?.currentMediaItem?.mediaId} vs currentTrack=${_state.value.currentTrack?.id}")
                return
            }
            _state.update { it.copy(isPlaying = if (synced) isPlaying else false) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val mc = controller
            val synced = isControllerSyncedWithCurrent(mc)
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    if (synced) _state.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    if (synced) {
                        resetRetryState()
                        val realDur = mc?.duration?.takeIf { it > 0 } ?: _state.value.durationMs
                        _state.update { it.copy(isBuffering = false, durationMs = realDur) }
                        preResolveNext()
                    }
                }
                Player.STATE_ENDED -> {
                    if (synced) {
                        _state.update { it.copy(isBuffering = false) }
                        handleTrackEnded()
                    }
                }
                else -> {
                    // Don't clear isBuffering if loadJob is actively resolving the next track after our stop()
                    if (loadJob?.isActive != true) {
                        _state.update { it.copy(isBuffering = false) }
                    }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!isControllerSyncedWithCurrent(controller)) {
                Log.w(TAG, "Ignoring stale ExoPlayer error for mismatched mediaId=${controller?.currentMediaItem?.mediaId}")
                return
            }
            Log.e(TAG, "ExoPlayer error (${error.errorCodeName}): ${error.message}", error)
            val cur = _state.value.currentTrack
            _state.update { it.copy(isBuffering = false, isPlaying = false) }
            if (cur != null) {
                if (retryTrackId != cur.id) {
                    retryTrackId = cur.id
                    retryCount = 0
                    failedClients.clear()
                    failedLosslessForTrack = false
                }
                if (retryCount < MAX_PLAYBACK_RETRIES) {
                    retryCount++
                    if (lastClientUsed == "LOSSLESS") {
                        failedLosslessForTrack = true
                    } else {
                        lastClientUsed?.let { failedClients.add(it) }
                    }
                    // Evict stale/403 cached stream URL before retrying on another client
                    val vid = cur.youtubeVideoId?.takeIf { it.isNotBlank() } ?: resolvedVideoIdCache[cur.id]
                    if (!vid.isNullOrBlank()) {
                        InnerTubeClient.evictCachedStream(vid)
                    }
                    val skipSnapshot = failedClients.toSet()
                    Log.w(TAG, "Retrying ${cur.title} (attempt=$retryCount, skipLossless=$failedLosslessForTrack, skipClients=$skipSnapshot)")
                    loadAndPlay(cur, skipClients = skipSnapshot, skipLossless = failedLosslessForTrack)
                }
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
                val activeItem = mc.currentMediaItem
                if (mc.mediaItemCount > 0 && activeItem != null) {
                    val cur = _state.value
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0 } ?: cur.durationMs
                    if (cur.currentTrack?.id == activeItem.mediaId) {
                        _state.update {
                            it.copy(
                                isPlaying = mc.isPlaying,
                                positionMs = pos,
                                durationMs = dur,
                            )
                        }
                    } else if (mc.isPlaying && loadJob?.isActive != true) {
                        val meta = activeItem.mediaMetadata
                        val restoredTitle = meta.title?.toString().orEmpty().ifBlank { "Now Playing" }
                        val restoredArtist = meta.artist?.toString().orEmpty().ifBlank { "Music" }
                        val restoredAlbum = meta.albumTitle?.toString().orEmpty().ifBlank { restoredTitle }
                        val restoredArt = meta.artworkUri?.toString()
                        val liveTrack = MovementTrack(
                            id = activeItem.mediaId.ifBlank { "live_session" },
                            recordingId = "rec_${activeItem.mediaId}",
                            workId = "work_${activeItem.mediaId}",
                            workTitle = restoredAlbum,
                            composerName = restoredArtist,
                            composerShort = restoredArtist.uppercase().take(18),
                            catalogNumber = "",
                            title = restoredTitle,
                            artists = restoredArtist,
                            durationMs = dur,
                            artwork = ArtworkPalette(
                                primary = Color(0xFF282830),
                                secondary = Color(0xFF42424E),
                                accent = Color(0xFFFA2D48),
                                monogram = restoredTitle.take(2).uppercase(),
                                uri = restoredArt,
                            ),
                            youtubeVideoId = activeItem.mediaId.removePrefix("yt_").takeIf { activeItem.mediaId.startsWith("yt_") },
                            recordLabel = "YouTube Music",
                        )
                        _state.update {
                            it.copy(
                                currentTrack = liveTrack,
                                queue = listOf(liveTrack),
                                currentIndex = 0,
                                isPlaying = true,
                                positionMs = pos,
                                durationMs = dur,
                            )
                        }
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
                if (mc != null && mc.isPlaying && isControllerSyncedWithCurrent(mc, cur)) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0 } ?: cur.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(200L)
            }
        }
    }

    /** Background pre-resolve of the next track in the queue once the current track is ready. */
    private fun preResolveNext() {
        preResolveJob?.cancel()
        val snapshot = _state.value
        val nextTrack = snapshot.queue.getOrNull(snapshot.currentIndex + 1) ?: return
        if (!nextTrack.audioUri.isNullOrBlank()) return
        preResolveJob = scope.launch(Dispatchers.IO) {
            try {
                val vid = nextTrack.youtubeVideoId?.takeIf { it.isNotBlank() }
                    ?: resolvedVideoIdCache[nextTrack.id]
                    ?: InnerTubeClient.findBestSongMatch(
                        title = nextTrack.title,
                        artist = nextTrack.artists.ifBlank { nextTrack.composerName },
                        targetDurationMs = nextTrack.durationMs,
                    )?.videoId?.also { resolvedVideoIdCache[nextTrack.id] = it }
                if (!vid.isNullOrBlank()) {
                    InnerTubeClient.resolveStream(vid)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.d(TAG, "Pre-resolve skipped for ${nextTrack.title}: ${e.message}")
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
        resetRetryState()
        loadJob?.cancel()
        preResolveJob?.cancel()
        _state.update {
            it.copy(
                currentTrack = track,
                queue = tracks,
                currentIndex = idx,
                isPlaying = false,
                positionMs = 0L,
                durationMs = track.durationMs,
                isBuffering = true,
                codecLabel = "",
                bitrateKbps = 0,
                sampleRateHz = 0,
                isLosslessStream = false,
                streamSource = "",
            )
        }
        // Immediately stop & clear any previous track so old audio/duration/codec NEVER leaks into the new track
        controller?.let { mc ->
            mc.stop()
            mc.clearMediaItems()
        }
        loadAndPlay(track)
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
        if (loadJob?.isActive == true) return
        val mc = controller
        if (
            mc == null ||
            mc.mediaItemCount == 0 ||
            mc.playbackState == Player.STATE_IDLE ||
            mc.currentMediaItem?.mediaId != track.id
        ) {
            resetRetryState()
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
        if (mc != null && mc.mediaItemCount > 0 && isControllerSyncedWithCurrent(mc)) {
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

    private fun loadAndPlay(track: MovementTrack, skipClients: Set<String> = emptySet(), skipLossless: Boolean = false) {
        loadJob?.cancel()
        val gen = ++loadGeneration
        loadJob = scope.launch(Dispatchers.Main) {
            _state.update { it.copy(isBuffering = true) }
            val mc = ensureController() ?: run {
                if (gen == loadGeneration) _state.update { it.copy(isBuffering = false, isPlaying = false) }
                return@launch
            }
            if (gen != loadGeneration || _state.value.currentTrack?.id != track.id) return@launch

            val offlineFile = withContext(Dispatchers.IO) {
                offlineFileResolver(track.id)?.takeIf { it.exists() && it.length() > 4_096L }
            }
            if (offlineFile != null) {
                val isFlac = offlineFile.extension.equals("flac", ignoreCase = true)
                val bundle = StreamBundle(
                    uri = Uri.fromFile(offlineFile),
                    codec = if (isFlac) "FLAC · Offline" else "Offline Audio",
                    bitrate = if (isFlac) 1411 else 160,
                    sampleRate = if (isFlac) 44100 else 48000,
                    lossless = isFlac,
                    source = "Offline Download",
                )
                startPlayback(mc, track, track.youtubeVideoId, bundle)
                return@launch
            }

            if (!track.audioUri.isNullOrBlank()) {
                val bundle = StreamBundle(Uri.parse(track.audioUri), "Local", 0, 48000, true, "Local Library")
                startPlayback(mc, track, track.youtubeVideoId, bundle)
                return@launch
            }

            // Race Lossless FLAC and YouTube InnerTube in parallel (with a bounded grace window
            // for Lossless) so playback never stalls 4-5 seconds waiting on slow lossless mirrors.
            val losslessDeferred = if (isLosslessEnabled() && !skipLossless) {
                async(Dispatchers.IO) {
                    LosslessStreamResolver.resolve(
                        title = track.title,
                        artist = track.artists.ifBlank { track.composerName },
                        targetDurationMs = track.durationMs,
                    )
                }
            } else {
                null
            }

            val ytDeferred = async(Dispatchers.IO) {
                val vid = track.youtubeVideoId?.takeIf { it.isNotBlank() }
                    ?: resolvedVideoIdCache[track.id]
                    ?: InnerTubeClient.findBestSongMatch(
                        title = track.title,
                        artist = track.artists.ifBlank { track.composerName },
                        targetDurationMs = track.durationMs,
                    )?.videoId?.also { resolvedVideoIdCache[track.id] = it }
                val stream = if (!vid.isNullOrBlank()) {
                    InnerTubeClient.resolveStream(vid, skipClients = skipClients)
                } else {
                    null
                }
                vid to stream
            }

            var chosenLossless: ResolvedStream? = null
            var chosenYtPair: Pair<String?, ResolvedStream?>? = null
            try {
                if (losslessDeferred != null) {
                    chosenLossless = withTimeoutOrNull(LOSSLESS_GRACE_MS) {
                        losslessDeferred.await()
                    }
                    if (chosenLossless != null) {
                        ytDeferred.cancel()
                    } else {
                        losslessDeferred.cancel()
                        chosenYtPair = ytDeferred.await()
                    }
                } else {
                    chosenYtPair = ytDeferred.await()
                }
            } finally {
                losslessDeferred?.cancel()
                ytDeferred.cancel()
            }

            if (gen != loadGeneration || _state.value.currentTrack?.id != track.id) return@launch

            val effectiveVideoId = chosenYtPair?.first
                ?: track.youtubeVideoId?.takeIf { it.isNotBlank() }
                ?: resolvedVideoIdCache[track.id]

            val bundle = when {
                chosenLossless != null -> {
                    lastClientUsed = chosenLossless.clientName
                    StreamBundle(
                        uri = Uri.parse(chosenLossless.url),
                        codec = chosenLossless.codecLabel,
                        bitrate = chosenLossless.bitrateKbps,
                        sampleRate = chosenLossless.sampleRateHz,
                        lossless = true,
                        source = chosenLossless.sourceName,
                    )
                }
                chosenYtPair?.second != null -> {
                    val resolved = chosenYtPair.second!!
                    lastClientUsed = resolved.clientName
                    StreamBundle(
                        uri = Uri.parse(resolved.url),
                        codec = resolved.codecLabel,
                        bitrate = resolved.bitrateKbps,
                        sampleRate = resolved.sampleRateHz,
                        lossless = resolved.isLossless,
                        source = resolved.sourceName,
                    )
                }
                else -> null
            }

            if (bundle == null) {
                Log.w(TAG, "Unable to resolve playable stream for '${track.title}' by '${track.artists}'")
                mc.stop()
                mc.clearMediaItems()
                _state.update { it.copy(isBuffering = false, isPlaying = false) }
                return@launch
            }

            startPlayback(mc, track, effectiveVideoId, bundle)
        }
    }

    private fun startPlayback(
        mc: MediaController,
        track: MovementTrack,
        effectiveVideoId: String?,
        bundle: StreamBundle,
    ) {
        val updatedTrack = if (!effectiveVideoId.isNullOrBlank() && track.youtubeVideoId.isNullOrBlank()) {
            track.copy(youtubeVideoId = effectiveVideoId)
        } else {
            track
        }

        _state.update {
            it.copy(
                currentTrack = updatedTrack,
                codecLabel = bundle.codec,
                bitrateKbps = bundle.bitrate,
                sampleRateHz = bundle.sampleRate,
                isLosslessStream = bundle.lossless,
                streamSource = bundle.source,
            )
        }

        val metaBuilder = MediaMetadata.Builder()
            .setTitle(updatedTrack.title)
            .setArtist(updatedTrack.artists)
            .setAlbumTitle(updatedTrack.workTitle)
        updatedTrack.artwork.uri?.takeIf { it.isNotBlank() }?.let { art ->
            metaBuilder.setArtworkUri(Uri.parse(art))
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId(updatedTrack.id)
            .setUri(bundle.uri)
            .setMediaMetadata(metaBuilder.build())
            .build()

        Log.d(TAG, "Playing ${updatedTrack.title} [vid=$effectiveVideoId] from ${bundle.source} (${bundle.codec} ${bundle.bitrate}kbps)")
        mc.setMediaItem(mediaItem)
        mc.prepare()
        mc.play()
        recordRecent(updatedTrack)
        if (!effectiveVideoId.isNullOrBlank() && _state.value.queue.size <= 1) {
            fetchYouTubeUpNext(updatedTrack)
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

    fun release() {
        tickerJob?.cancel()
        loadJob?.cancel()
        preResolveJob?.cancel()
        upNextJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }
}
