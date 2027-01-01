package com.classical.clone.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.RepeatMode
import com.classical.clone.data.db.ClassicalDao
import com.classical.clone.data.db.RecentTrackEntity
import com.classical.clone.data.prefs.PlaybackQueueStore
import com.classical.clone.data.remote.AppleMusicMetadataClient
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.data.remote.ListenBrainzClient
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
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val isShuffled: Boolean = false,
)

class ClassicalPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val dao: ClassicalDao,
    private val appleClient: AppleMusicMetadataClient,
    private val isLosslessEnabled: () -> Boolean = { true },
    private val offlineFileResolver: (String) -> java.io.File? = { null },
    private val crossfadeSecondsProvider: () -> Int = { 0 },
    private val queueStore: PlaybackQueueStore? = null,
    private val listenBrainzProvider: () -> Pair<Boolean, String> = { false to "" },
) {
    companion object {
        private const val TAG = "ClassicalPlayback"
        private const val LOSSLESS_GRACE_MS = 1_500L
        private const val MAX_PLAYBACK_RETRIES = 2
        private const val PREBUFFER_LEAD_MS = 20_000L
        private const val PERSIST_INTERVAL_MS = 5_000L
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
    private val preBufferedBundles = ConcurrentHashMap<String, Pair<String?, StreamBundle>>()
    private var preBufferedNextTrackId: String? = null
    private var pendingResumePositionMs: Long = 0L
    private var lastPersistAtMs: Long = 0L
    private var crossfadeActive: Boolean = false
    private var crossfadeFadeInStartMs: Long = 0L
    private var sleepTimerDeadlineMs: Long? = null
    private var sleepTimerFading: Boolean = false
    private var unshuffledQueue: List<MovementTrack> = emptyList()
    private var scrobbleTrackId: String? = null
    private var scrobbleStartedAtSec: Long = 0L
    private var scrobbleAccumulatedMs: Long = 0L
    private var scrobbleSubmitted: Boolean = false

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
    private fun resetCrossfadeVolume(mc: MediaController? = controller) {
        if (crossfadeActive || crossfadeFadeInStartMs > 0L) {
            crossfadeActive = false
            crossfadeFadeInStartMs = 0L
            mc?.let { runCatching { it.volume = 1.0f } }
        }
    }
    fun updateTrackArtwork(trackId: String, canonicalArtworkUrl: String) {
        if (canonicalArtworkUrl.isBlank()) return
        var changed = false
        _state.update { cur ->
            val updatedCurrent = if (cur.currentTrack?.id == trackId && cur.currentTrack.artwork.uri != canonicalArtworkUrl) {
                changed = true
                cur.currentTrack.copy(artwork = cur.currentTrack.artwork.copy(uri = canonicalArtworkUrl))
            } else cur.currentTrack
            val updatedQueue = cur.queue.map { t ->
                if (t.id == trackId && t.artwork.uri != canonicalArtworkUrl) {
                    changed = true
                    t.copy(artwork = t.artwork.copy(uri = canonicalArtworkUrl))
                } else t
            }
            if (changed) cur.copy(currentTrack = updatedCurrent, queue = updatedQueue) else cur
        }
        if (changed) {
            persistQueueSnapshot(force = true)
            scope.launch(Dispatchers.IO) {
                runCatching { dao.updateRecentTrackArtwork(trackId, canonicalArtworkUrl) }
                runCatching { dao.updateFavoriteTrackArtwork(trackId, canonicalArtworkUrl) }
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        val mc = controller ?: return
        val params = if (kotlin.math.abs(clamped - 1.0f) < 0.01f) {
            PlaybackParameters.DEFAULT
        } else {
            PlaybackParameters(clamped)
        }
        runCatching { mc.setPlaybackParameters(params) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val durationMs = minutes * 60_000L
        sleepTimerDeadlineMs = System.currentTimeMillis() + durationMs
        sleepTimerFading = false
        _state.update {
            it.copy(
                sleepTimerRemainingMs = durationMs,
                sleepTimerEndOfTrack = false,
            )
        }
        Log.i(TAG, "Sleep timer set for $minutes min")
    }

    fun setSleepTimerEndOfTrack() {
        sleepTimerDeadlineMs = null
        sleepTimerFading = false
        _state.update {
            it.copy(
                sleepTimerRemainingMs = null,
                sleepTimerEndOfTrack = true,
            )
        }
        Log.i(TAG, "Sleep timer set for End of Track")
    }

    fun cancelSleepTimer() {
        sleepTimerDeadlineMs = null
        if (sleepTimerFading) {
            sleepTimerFading = false
            controller?.let { runCatching { it.volume = 1.0f } }
        }
        _state.update {
            it.copy(
                sleepTimerRemainingMs = null,
                sleepTimerEndOfTrack = false,
            )
        }
    }


    private fun persistQueueSnapshot(force: Boolean = false) {
        val store = queueStore ?: return
        val now = System.currentTimeMillis()
        if (!force && (now - lastPersistAtMs) < PERSIST_INTERVAL_MS) return
        val cur = _state.value
        if (cur.queue.isEmpty() || cur.currentIndex !in cur.queue.indices) return
        lastPersistAtMs = now
        val queueCopy = cur.queue.toList()
        val idx = cur.currentIndex
        val pos = cur.positionMs.coerceAtLeast(0L)
        val rep = cur.repeatMode
        val shuf = cur.isShuffled
        scope.launch(Dispatchers.IO) {
            store.save(queueCopy, idx, pos, rep, shuf)
        }
    }

    suspend fun restorePersistedQueue(): Boolean {
        val store = queueStore ?: return false
        val saved = store.load() ?: return false
        if (_state.value.currentTrack != null) return true
        val track = saved.queue.getOrNull(saved.currentIndex) ?: return false
        val clampedPos = saved.positionMs.coerceIn(0L, track.durationMs.coerceAtLeast(1L))
        pendingResumePositionMs = clampedPos
        _state.update {
            it.copy(
                currentTrack = track,
                queue = saved.queue,
                currentIndex = saved.currentIndex,
                isPlaying = false,
                isBuffering = false,
                positionMs = clampedPos,
                durationMs = track.durationMs,
                repeatMode = saved.repeatMode,
                isShuffled = saved.isShuffled,
            )
        }
        Log.i(TAG, "Restored persisted queue (${saved.queue.size} tracks, index=${saved.currentIndex}, pos=${clampedPos}ms)")
        return true
    }

    private fun nextTrackInQueue(cur: PlaybackUiState): MovementTrack? {
        if (cur.queue.isEmpty()) return null
        return when (cur.repeatMode) {
            RepeatMode.ONE -> null
            RepeatMode.ALL -> if (cur.queue.size > 1) cur.queue[(cur.currentIndex + 1) % cur.queue.size] else null
            RepeatMode.OFF -> cur.queue.getOrNull(cur.currentIndex + 1)
        }
    }


    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val synced = isControllerSyncedWithCurrent(controller)
            if (isPlaying && !synced) {
                Log.w(TAG, "Ignoring isPlaying=true for mismatched mediaId=${controller?.currentMediaItem?.mediaId} vs currentTrack=${_state.value.currentTrack?.id}")
                return
            }
            _state.update { it.copy(isPlaying = if (synced) isPlaying else false) }
            if (synced && !isPlaying) {
                resetCrossfadeVolume(controller)
                persistQueueSnapshot(force = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || mediaItem == null) return
            val mc = controller ?: return
            val cur = _state.value
            val targetId = mediaItem.mediaId
            if (targetId.isBlank() || targetId == cur.currentTrack?.id) return

            val expectedNextIdx = when (cur.repeatMode) {
                RepeatMode.ALL -> if (cur.queue.isNotEmpty()) (cur.currentIndex + 1) % cur.queue.size else -1
                else -> cur.currentIndex + 1
            }
            val newIdx = if (expectedNextIdx in cur.queue.indices && cur.queue[expectedNextIdx].id == targetId) {
                expectedNextIdx
            } else {
                cur.queue.indexOfFirst { it.id == targetId }
            }
            if (newIdx !in cur.queue.indices) return

            val nextTrack = cur.queue[newIdx]
            val preBuffered = preBufferedBundles.remove(targetId)
            val effectiveVid = preBuffered?.first ?: nextTrack.youtubeVideoId
            val bundle = preBuffered?.second
            val updatedTrack = if (!effectiveVid.isNullOrBlank() && nextTrack.youtubeVideoId.isNullOrBlank()) {
                nextTrack.copy(youtubeVideoId = effectiveVid)
            } else {
                nextTrack
            }
            val dur = mc.duration.takeIf { it > 0 } ?: updatedTrack.durationMs

            preBufferedNextTrackId = null
            resetRetryState()
            _state.update {
                it.copy(
                    currentTrack = updatedTrack,
                    currentIndex = newIdx,
                    isPlaying = mc.isPlaying,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = dur,
                    codecLabel = bundle?.codec ?: it.codecLabel,
                    bitrateKbps = bundle?.bitrate ?: it.bitrateKbps,
                    sampleRateHz = bundle?.sampleRate ?: it.sampleRateHz,
                    isLosslessStream = bundle?.lossless ?: it.isLosslessStream,
                    streamSource = bundle?.source ?: it.streamSource,
                )
            }
            Log.i(TAG, "Gapless auto-transition -> ${updatedTrack.title} (index=$newIdx)")
            if (_state.value.sleepTimerEndOfTrack) {
                cancelSleepTimer()
                resetCrossfadeVolume(mc)
                mc.pause()
                _state.update { it.copy(isPlaying = false) }
                persistQueueSnapshot(force = true)
                Log.i(TAG, "Sleep timer (End of Track) paused playback")
                return
            }
            val cfSec = crossfadeSecondsProvider().coerceIn(0, 12)
            if (cfSec > 0 && crossfadeActive) {
                crossfadeFadeInStartMs = System.currentTimeMillis()
                runCatching { mc.volume = 0.15f }
            } else {
                resetCrossfadeVolume(mc)
            }
            recordRecent(updatedTrack)
            persistQueueSnapshot(force = true)
            preResolveNext()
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
                        if (realDur <= 30_000L) {
                            preBufferNextTrack()
                        } else {
                            preResolveNext()
                        }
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
                    val resumePos = (controller?.currentPosition?.takeIf { it > 0L } ?: _state.value.positionMs).coerceAtLeast(0L)
                    Log.w(TAG, "Retrying ${cur.title} (attempt=$retryCount, resumeAt=${resumePos}ms, skipLossless=$failedLosslessForTrack, skipClients=$skipSnapshot)")
                    loadAndPlay(cur, skipClients = skipSnapshot, skipLossless = failedLosslessForTrack, initialPositionMs = resumePos)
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

                    val remainingMs = (dur - pos).coerceAtLeast(0L)
                    val nextTrack = nextTrackInQueue(cur)

                    // Gapless pre-buffer ~20s before track end
                    if (nextTrack != null && dur > 0L && remainingMs <= PREBUFFER_LEAD_MS && preBufferedNextTrackId != nextTrack.id) {
                        preBufferNextTrack()
                    }

                    // Bit-perfect neutral crossfade (never touches player.volume when crossfadeSeconds == 0)
                    val cfSec = crossfadeSecondsProvider().coerceIn(0, 12)
                    if (cfSec <= 0) {
                        if (crossfadeActive || crossfadeFadeInStartMs > 0L) {
                            resetCrossfadeVolume(mc)
                        }
                    } else {
                        val cfMs = cfSec * 1_000L
                        val fadeInMs = (cfMs / 2L).coerceIn(600L, 1_800L)
                        if (crossfadeFadeInStartMs > 0L) {
                            val elapsed = System.currentTimeMillis() - crossfadeFadeInStartMs
                            if (elapsed >= fadeInMs) {
                                resetCrossfadeVolume(mc)
                            } else {
                                val frac = (elapsed.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
                                runCatching { mc.volume = (0.15f + 0.85f * frac).coerceIn(0.15f, 1.0f) }
                            }
                        } else if (nextTrack != null && dur > cfMs + 1_000L && remainingMs in 1L..cfMs) {
                            crossfadeActive = true
                            val frac = (remainingMs.toFloat() / cfMs.toFloat()).coerceIn(0.08f, 1.0f)
                            runCatching { mc.volume = frac }
                        } else if (crossfadeActive) {
                            resetCrossfadeVolume(mc)
                        }
                    }

                    // Optional ListenBrainz scrobbling (Off by default)
                    val curTrack = cur.currentTrack
                    if (curTrack != null) {
                        val (lbEnabled, lbToken) = listenBrainzProvider()
                        if (lbEnabled && lbToken.isNotBlank()) {
                            if (scrobbleTrackId != curTrack.id) {
                                scrobbleTrackId = curTrack.id
                                scrobbleStartedAtSec = System.currentTimeMillis() / 1000L
                                scrobbleAccumulatedMs = 0L
                                scrobbleSubmitted = false
                                scope.launch(Dispatchers.IO) {
                                    ListenBrainzClient.submitPlayingNow(lbToken, curTrack)
                                }
                            } else if (!scrobbleSubmitted) {
                                scrobbleAccumulatedMs += 200L
                                val thresholdMs = minOf(240_000L, (dur / 2L).coerceAtLeast(30_000L))
                                if (scrobbleAccumulatedMs >= thresholdMs) {
                                    scrobbleSubmitted = true
                                    val startedSec = scrobbleStartedAtSec
                                    scope.launch(Dispatchers.IO) {
                                        ListenBrainzClient.submitSingleListen(lbToken, curTrack, startedSec)
                                    }
                                }
                            }
                        }
                    }

                    persistQueueSnapshot(force = false)
                }

                // Sleep timer countdown & gentle fade-out
                val deadline = sleepTimerDeadlineMs
                if (deadline != null) {
                    val leftMs = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                    if (leftMs <= 0L) {
                        sleepTimerDeadlineMs = null
                        sleepTimerFading = false
                        mc?.let {
                            runCatching { it.pause() }
                            runCatching { it.volume = 1.0f }
                        }
                        _state.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false, isPlaying = false) }
                        persistQueueSnapshot(force = true)
                        Log.i(TAG, "Sleep timer expired — paused playback")
                    } else {
                        _state.update { it.copy(sleepTimerRemainingMs = leftMs) }
                        if (leftMs <= 2_000L && mc != null && mc.isPlaying) {
                            sleepTimerFading = true
                            val frac = (leftMs.toFloat() / 2_000f).coerceIn(0.05f, 1.0f)
                            runCatching { mc.volume = frac }
                        }
                    }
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

    /** Resolves and appends the next track MediaItem directly to ExoPlayer for gapless handoff. */
    private fun preBufferNextTrack() {
        val snapshot = _state.value
        val curTrack = snapshot.currentTrack ?: return
        val nextTrack = nextTrackInQueue(snapshot) ?: return
        if (preBufferedNextTrackId == nextTrack.id) return
        if (preResolveJob?.isActive == true && preBufferedNextTrackId == "pending_${nextTrack.id}") return
        preBufferedNextTrackId = "pending_${nextTrack.id}"
        preResolveJob?.cancel()
        preResolveJob = scope.launch(Dispatchers.IO) {
            try {
                val resolved = resolveStreamBundle(nextTrack, skipClients = emptySet(), skipLossless = false)
                if (resolved == null) {
                    if (preBufferedNextTrackId == "pending_${nextTrack.id}") preBufferedNextTrackId = null
                    return@launch
                }
                val (effectiveVid, bundle) = resolved
                val updatedNext = if (!effectiveVid.isNullOrBlank() && nextTrack.youtubeVideoId.isNullOrBlank()) {
                    nextTrack.copy(youtubeVideoId = effectiveVid)
                } else {
                    nextTrack
                }
                preBufferedBundles[nextTrack.id] = effectiveVid to bundle
                val nextMediaItem = buildMediaItem(updatedNext, bundle)
                withContext(Dispatchers.Main) {
                    val mc = controller ?: return@withContext
                    if (_state.value.currentTrack?.id != curTrack.id) return@withContext
                    if (!isControllerSyncedWithCurrent(mc)) return@withContext
                    val curIdx = mc.currentMediaItemIndex
                    while (mc.mediaItemCount > curIdx + 1) {
                        mc.removeMediaItem(curIdx + 1)
                    }
                    mc.addMediaItem(nextMediaItem)
                    preBufferedNextTrackId = nextTrack.id
                    Log.i(TAG, "Gapless pre-buffered next track: ${updatedNext.title} (${bundle.source})")
                }
            } catch (e: CancellationException) {
                if (preBufferedNextTrackId == "pending_${nextTrack.id}") preBufferedNextTrackId = null
                throw e
            } catch (e: Throwable) {
                if (preBufferedNextTrackId == "pending_${nextTrack.id}") preBufferedNextTrackId = null
                Log.d(TAG, "Pre-buffer skipped for ${nextTrack.title}: ${e.message}")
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

    fun playQueue(tracks: List<MovementTrack>, startIndex: Int = 0, suppressAutoUpNext: Boolean = false) {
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
        pendingResumePositionMs = 0L
        preBufferedNextTrackId = null
        preBufferedBundles.clear()
        resetCrossfadeVolume()
        controller?.let { mc ->
            mc.stop()
            mc.clearMediaItems()
        }
        persistQueueSnapshot(force = true)
        loadAndPlay(track)
        if (!suppressAutoUpNext && !track.youtubeVideoId.isNullOrBlank() && tracks.size <= 1) {
            fetchYouTubeUpNext(track)
        }
    }

    fun appendToQueue(tracks: List<MovementTrack>) {
        if (tracks.isEmpty()) return
        _state.update { cur ->
            val updated = cur.queue + tracks
            cur.copy(queue = updated)
        }
        preBufferedNextTrackId = null
        persistQueueSnapshot(force = true)
        preResolveNext()
    }

    fun playNextInQueue(track: MovementTrack) {
        _state.update { cur ->
            val list = cur.queue.toMutableList()
            val insertAt = (cur.currentIndex + 1).coerceIn(0, list.size)
            list.add(insertAt, track)
            cur.copy(queue = list)
        }
        preBufferedNextTrackId = null
        persistQueueSnapshot(force = true)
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
        preBufferedNextTrackId = null
        persistQueueSnapshot(force = true)
    }
    fun toggleShuffle() {
        val cur = _state.value
        if (cur.queue.size <= 1) {
            _state.update { it.copy(isShuffled = !it.isShuffled) }
            persistQueueSnapshot(force = true)
            return
        }
        val active = cur.currentTrack ?: cur.queue.getOrNull(cur.currentIndex)
        if (!cur.isShuffled) {
            unshuffledQueue = cur.queue.toList()
            val others = cur.queue.filterIndexed { i, _ -> i != cur.currentIndex }.shuffled()
            val newQueue = if (active != null) listOf(active) + others else others
            _state.update {
                it.copy(
                    queue = newQueue,
                    currentIndex = 0,
                    isShuffled = true,
                )
            }
        } else {
            val restored = if (unshuffledQueue.isNotEmpty()) unshuffledQueue else cur.queue
            val newIdx = if (active != null) {
                restored.indexOfFirst { it.id == active.id }.coerceAtLeast(0)
            } else {
                0
            }
            unshuffledQueue = emptyList()
            _state.update {
                it.copy(
                    queue = restored,
                    currentIndex = newIdx,
                    isShuffled = false,
                )
            }
        }
        preBufferedNextTrackId = null
        controller?.let { mc ->
            val curIdx = mc.currentMediaItemIndex
            while (mc.mediaItemCount > curIdx + 1) {
                mc.removeMediaItem(curIdx + 1)
            }
        }
        persistQueueSnapshot(force = true)
        preResolveNext()
    }

    fun removeFromQueue(index: Int) {
        val cur = _state.value
        if (index !in cur.queue.indices) return
        val mutable = cur.queue.toMutableList()
        val removed = mutable.removeAt(index)
        if (unshuffledQueue.isNotEmpty()) {
            unshuffledQueue = unshuffledQueue.filterNot { it.id == removed.id }
        }
        if (mutable.isEmpty()) {
            controller?.let {
                it.stop()
                it.clearMediaItems()
            }
            _state.update {
                it.copy(
                    currentTrack = null,
                    queue = emptyList(),
                    currentIndex = -1,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = 0L,
                )
            }
            return
        }
        if (index == cur.currentIndex) {
            val nextIdx = index.coerceIn(0, mutable.lastIndex)
            playQueue(mutable, nextIdx)
        } else {
            val newCurrentIdx = if (index < cur.currentIndex) cur.currentIndex - 1 else cur.currentIndex
            _state.update { it.copy(queue = mutable, currentIndex = newCurrentIdx) }
            preBufferedNextTrackId = null
            persistQueueSnapshot(force = true)
        }
    }

    fun clearUpcomingQueue() {
        val cur = _state.value
        if (cur.currentIndex !in cur.queue.indices) return
        val trimmed = cur.queue.take(cur.currentIndex + 1)
        unshuffledQueue = emptyList()
        _state.update { it.copy(queue = trimmed, isShuffled = false) }
        preBufferedNextTrackId = null
        controller?.let { mc ->
            val curIdx = mc.currentMediaItemIndex
            while (mc.mediaItemCount > curIdx + 1) {
                mc.removeMediaItem(curIdx + 1)
            }
        }
        persistQueueSnapshot(force = true)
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
            val resumeAt = pendingResumePositionMs.takeIf { it > 0L } ?: _state.value.positionMs.takeIf { it > 1_000L } ?: 0L
            pendingResumePositionMs = 0L
            loadAndPlay(track, initialPositionMs = resumeAt)
        } else if (mc.isPlaying) {
            resetCrossfadeVolume(mc)
            mc.pause()
            persistQueueSnapshot(force = true)
        } else {
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        val mc = controller
        resetCrossfadeVolume(mc)
        if (mc != null && mc.mediaItemCount > 0 && isControllerSyncedWithCurrent(mc)) {
            mc.seekTo(clamped)
        } else {
            pendingResumePositionMs = clamped
        }
        _state.update { it.copy(positionMs = clamped) }
        persistQueueSnapshot(force = true)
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
        preBufferedNextTrackId = null
        persistQueueSnapshot(force = true)
    }

    private fun handleTrackEnded() {
        val cur = _state.value
        if (cur.sleepTimerEndOfTrack) {
            cancelSleepTimer()
            _state.update { it.copy(isPlaying = false) }
            persistQueueSnapshot(force = true)
            Log.i(TAG, "Sleep timer (End of Track) stopped playback")
            return
        }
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
                val prevCount = dao.getRecentPlayCount(track.id) ?: 0
                dao.upsertRecentTrack(
                    RecentTrackEntity(
                        trackId = track.id,
                        videoId = track.youtubeVideoId,
                        title = track.title,
                        artist = track.artists,
                        album = track.workTitle,
                        durationMs = track.durationMs,
                        artworkUri = track.artwork.uri,
                        playCount = prevCount + 1,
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

    private suspend fun resolveStreamBundle(
        track: MovementTrack,
        skipClients: Set<String>,
        skipLossless: Boolean,
    ): Pair<String?, StreamBundle>? = withContext(Dispatchers.IO) {
        val offlineFile = offlineFileResolver(track.id)?.takeIf { it.exists() && it.length() > 4_096L }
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
            return@withContext track.youtubeVideoId to bundle
        }

        if (!track.audioUri.isNullOrBlank()) {
            val bundle = StreamBundle(Uri.parse(track.audioUri), "Local", 0, 48000, true, "Local Library")
            return@withContext track.youtubeVideoId to bundle
        }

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
        } ?: return@withContext null

        effectiveVideoId to bundle
    }

    private fun buildMediaItem(track: MovementTrack, bundle: StreamBundle): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artists)
            .setAlbumTitle(track.workTitle)
        track.artwork.uri?.takeIf { it.isNotBlank() }?.let { art ->
            metaBuilder.setArtworkUri(Uri.parse(art))
        }
        val itemBuilder = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(bundle.uri)
            .setMediaMetadata(metaBuilder.build())
        val scheme = bundle.uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            itemBuilder.setCustomCacheKey("audio_${track.id}")
        }
        return itemBuilder.build()
    }

    private fun loadAndPlay(
        track: MovementTrack,
        skipClients: Set<String> = emptySet(),
        skipLossless: Boolean = false,
        initialPositionMs: Long = 0L,
    ) {
        loadJob?.cancel()
        val gen = ++loadGeneration
        loadJob = scope.launch(Dispatchers.Main) {
            _state.update { it.copy(isBuffering = true) }
            val mc = ensureController() ?: run {
                if (gen == loadGeneration) _state.update { it.copy(isBuffering = false, isPlaying = false) }
                return@launch
            }
            if (gen != loadGeneration || _state.value.currentTrack?.id != track.id) return@launch

            val resolved = resolveStreamBundle(track, skipClients = skipClients, skipLossless = skipLossless)
            if (gen != loadGeneration || _state.value.currentTrack?.id != track.id) return@launch

            if (resolved == null) {
                Log.w(TAG, "Unable to resolve playable stream for '${track.title}' by '${track.artists}'")
                mc.stop()
                mc.clearMediaItems()
                _state.update { it.copy(isBuffering = false, isPlaying = false) }
                return@launch
            }

            startPlayback(mc, track, resolved.first, resolved.second, initialPositionMs)
        }
    }

    private fun startPlayback(
        mc: MediaController,
        track: MovementTrack,
        effectiveVideoId: String?,
        bundle: StreamBundle,
        initialPositionMs: Long = 0L,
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

        val mediaItem = buildMediaItem(updatedTrack, bundle)
        resetCrossfadeVolume(mc)
        val spd = _state.value.playbackSpeed
        if (kotlin.math.abs(spd - 1.0f) >= 0.01f) {
            runCatching { mc.setPlaybackParameters(PlaybackParameters(spd)) }
        }
        Log.d(TAG, "Playing ${updatedTrack.title} [vid=$effectiveVideoId] from ${bundle.source} (${bundle.codec} ${bundle.bitrate}kbps, startAt=${initialPositionMs}ms)")
        if (initialPositionMs > 0L) {
            mc.setMediaItem(mediaItem, initialPositionMs)
        } else {
            mc.setMediaItem(mediaItem)
        }
        mc.prepare()
        mc.play()
        recordRecent(updatedTrack)
        persistQueueSnapshot(force = true)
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
