package com.classical.clone.data.prefs

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.RepeatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PersistedPlaybackState(
    val queue: List<MovementTrack>,
    val currentIndex: Int,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val savedAtMs: Long,
    val isShuffled: Boolean = false,
)

/**
 * Atomic JSON store for playback queue, active index, exact positionMs, and repeat mode.
 * Restores paused on cold start so the user resumes exactly where they left off.
 */
class PlaybackQueueStore(context: Context) {
    companion object {
        private const val TAG = "PlaybackQueueStore"
        private const val FILE_NAME = "playback_queue_v1.json"
        private const val MAX_PERSISTED_TRACKS = 100
    }

    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val tmpFile = File(appContext.filesDir, "$FILE_NAME.tmp")
    private val ioMutex = Mutex()

    suspend fun save(
        queue: List<MovementTrack>,
        currentIndex: Int,
        positionMs: Long,
        repeatMode: RepeatMode,
        isShuffled: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        if (queue.isEmpty() || currentIndex !in queue.indices) return@withContext
        ioMutex.withLock {
            runCatching {
                val windowStart = if (queue.size > MAX_PERSISTED_TRACKS) {
                    (currentIndex - 20).coerceIn(0, queue.size - MAX_PERSISTED_TRACKS)
                } else {
                    0
                }
                val window = queue.subList(
                    windowStart,
                    (windowStart + MAX_PERSISTED_TRACKS).coerceAtMost(queue.size),
                )
                val adjustedIndex = (currentIndex - windowStart).coerceIn(0, window.lastIndex)

                val root = JSONObject().apply {
                    put("version", 1)
                    put("currentIndex", adjustedIndex)
                    put("positionMs", positionMs.coerceAtLeast(0L))
                    put("repeatMode", repeatMode.name)
                    put("isShuffled", isShuffled)
                    put("savedAtMs", System.currentTimeMillis())
                    put("queue", JSONArray().apply {
                        for (t in window) {
                            put(trackToJson(t))
                        }
                    })
                }
                tmpFile.writeText(root.toString())
                if (!tmpFile.renameTo(file)) {
                    file.writeText(root.toString())
                    tmpFile.delete()
                }
            }.onFailure {
                Log.w(TAG, "Failed to persist queue state: ${it.message}")
            }
        }
    }

    suspend fun load(): PersistedPlaybackState? = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            if (!file.exists() || file.length() <= 2L) return@withLock null
            runCatching {
                val root = JSONObject(file.readText())
                val arr = root.optJSONArray("queue") ?: return@runCatching null
                val tracks = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        jsonToTrack(obj)?.let { add(it) }
                    }
                }
                if (tracks.isEmpty()) return@runCatching null
                val idx = root.optInt("currentIndex", 0).coerceIn(0, tracks.lastIndex)
                val pos = root.optLong("positionMs", 0L).coerceAtLeast(0L)
                val rep = RepeatMode.entries.firstOrNull { it.name == root.optString("repeatMode") }
                    ?: RepeatMode.OFF
                val savedAt = root.optLong("savedAtMs", 0L)
                PersistedPlaybackState(
                    queue = tracks,
                    currentIndex = idx,
                    positionMs = pos,
                    repeatMode = rep,
                    savedAtMs = savedAt,
                    isShuffled = root.optBoolean("isShuffled", false),
                )
            }.onFailure {
                Log.w(TAG, "Failed to load persisted queue state: ${it.message}")
            }.getOrNull()
        }
    }

    private fun trackToJson(t: MovementTrack): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("recordingId", t.recordingId)
        put("workId", t.workId)
        put("workTitle", t.workTitle)
        put("composerName", t.composerName)
        put("composerShort", t.composerShort)
        put("catalogNumber", t.catalogNumber)
        put("title", t.title)
        put("artists", t.artists)
        put("conductor", t.conductor)
        put("orchestra", t.orchestra)
        put("durationMs", t.durationMs)
        put("audioUri", t.audioUri ?: "")
        put("youtubeVideoId", t.youtubeVideoId ?: "")
        put("recordLabel", t.recordLabel)
        put("isLocal", t.isLocal)
        put("releaseDateLabel", t.releaseDateLabel)
        put("artUri", t.artwork.uri ?: "")
        put("artMonogram", t.artwork.monogram)
        put("artPrimary", t.artwork.primary.value.toLong())
        put("artSecondary", t.artwork.secondary.value.toLong())
        put("artAccent", t.artwork.accent.value.toLong())
    }

    private fun jsonToTrack(o: JSONObject): MovementTrack? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = o.optString("title").takeIf { it.isNotBlank() } ?: return null
        return MovementTrack(
            id = id,
            recordingId = o.optString("recordingId", "rec_$id"),
            workId = o.optString("workId", "work_$id"),
            workTitle = o.optString("workTitle", ""),
            composerName = o.optString("composerName", ""),
            composerShort = o.optString("composerShort", ""),
            catalogNumber = o.optString("catalogNumber", ""),
            title = title,
            artists = o.optString("artists", ""),
            conductor = o.optString("conductor", ""),
            orchestra = o.optString("orchestra", ""),
            durationMs = o.optLong("durationMs", 180_000L).coerceAtLeast(1_000L),
            artwork = ArtworkPalette(
                primary = Color(o.optLong("artPrimary", Color(0xFF282830).value.toLong()).toULong()),
                secondary = Color(o.optLong("artSecondary", Color(0xFF42424E).value.toLong()).toULong()),
                accent = Color(o.optLong("artAccent", Color(0xFFFA2D48).value.toLong()).toULong()),
                monogram = o.optString("artMonogram", title.take(2).uppercase()),
                uri = o.optString("artUri").takeIf { it.isNotBlank() },
            ),
            audioUri = o.optString("audioUri").takeIf { it.isNotBlank() },
            youtubeVideoId = o.optString("youtubeVideoId").takeIf { it.isNotBlank() },
            recordLabel = o.optString("recordLabel", "Music"),
            isLocal = o.optBoolean("isLocal", false),
            releaseDateLabel = o.optString("releaseDateLabel", ""),
        )
    }
}
