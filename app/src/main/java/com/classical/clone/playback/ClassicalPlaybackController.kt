package com.classical.clone.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val positionMs: Long = 0L,
    val durationMs: Long = 60_000L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
)

class ClassicalPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var tickerJob: Job? = null

    init {
        exoPlayer.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        handleTrackEnded()
                    } else if (playbackState == Player.STATE_READY) {
                        val realDur = exoPlayer.duration.takeIf { it > 0 } ?: _state.value.durationMs
                        _state.update { it.copy(durationMs = realDur) }
                    }
                }
            },
        )
        startPositionTicker()
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val cur = _state.value
                if (cur.currentTrack != null && exoPlayer.isPlaying) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.takeIf { it > 0 } ?: cur.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(200L)
            }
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
        _state.update {
            it.copy(
                currentTrack = track,
                queue = tracks,
                currentIndex = idx,
                positionMs = 0L,
                durationMs = track.durationMs,
            )
        }
        loadAndPlay(track)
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
        if (exoPlayer.mediaItemCount == 0) {
            loadAndPlay(track)
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        if (exoPlayer.mediaItemCount > 0) {
            exoPlayer.seekTo(clamped)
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
                exoPlayer.seekTo(0L)
                exoPlayer.play()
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

    private fun loadAndPlay(track: MovementTrack) {
        val uri: Uri = if (!track.audioUri.isNullOrBlank()) {
            Uri.parse(track.audioUri)
        } else {
            Uri.fromFile(getOrGeneratePreviewWav(track))
        }
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    // Generates a gentle classical arpeggio WAV in cacheDir so demo tracks play real audio via ExoPlayer
    private fun getOrGeneratePreviewWav(track: MovementTrack): File {
        val out = File(context.cacheDir, "preview_${track.id}.wav")
        if (out.exists() && out.length() > 44) return out

        val sampleRate = 22_050
        val seconds = ((track.durationMs / 1000L).coerceIn(18L, 60L)).toInt()
        val totalSamples = sampleRate * seconds
        val pcm = ByteArray(totalSamples * 2)
        val ratios = doubleArrayOf(1.0, 1.25, 1.5, 2.0, 1.5, 1.25, 1.125, 1.5)
        val noteLen = sampleRate * 3 / 4 // 0.75s per gentle harp/piano note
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
            header.putShort(1) // PCM
            header.putShort(1) // Mono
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
        exoPlayer.release()
    }
}
