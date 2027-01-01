package com.classical.clone.data.remote

import android.util.Log
import com.classical.clone.data.MovementTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Optional ListenBrainz v1 scrobbling client (Off by default).
 * Submits `playing_now` when a track starts and `single` when played >= min(4 min, 50% duration).
 */
object ListenBrainzClient {
    private const val TAG = "ListenBrainz"
    private const val SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"
    private const val VALIDATE_URL = "https://api.listenbrainz.org/1/validate-token"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun validateToken(token: String): String? = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank()) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(VALIDATE_URL)
                .header("Authorization", "Token $clean")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.optBoolean("valid", false)) {
                    json.optString("user_name").takeIf { it.isNotBlank() } ?: "Valid token"
                } else {
                    null
                }
            }
        }.onFailure { Log.w(TAG, "validateToken failed", it) }.getOrNull()
    }

    suspend fun submitPlayingNow(token: String, track: MovementTrack): Boolean =
        submitPayload(token, listenType = "playing_now", track = track, listenedAtSec = null)

    suspend fun submitSingleListen(token: String, track: MovementTrack, listenedAtSec: Long): Boolean =
        submitPayload(token, listenType = "single", track = track, listenedAtSec = listenedAtSec)

    private suspend fun submitPayload(
        token: String,
        listenType: String,
        track: MovementTrack,
        listenedAtSec: Long?,
    ): Boolean = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank()) return@withContext false
        val artistName = track.artists.ifBlank { track.composerName }.ifBlank { "Unknown Artist" }
        val trackName = track.title.ifBlank { return@withContext false }

        val metadata = JSONObject().apply {
            put("artist_name", artistName)
            put("track_name", trackName)
            if (track.workTitle.isNotBlank()) {
                put("release_name", track.workTitle)
            }
            put("additional_info", JSONObject().apply {
                put("media_player", "Classical Compose")
                put("submission_client", "Classical Compose")
                if (track.durationMs > 0L) {
                    put("duration_ms", track.durationMs)
                }
            })
        }
        val item = JSONObject().apply {
            if (listenedAtSec != null) {
                put("listened_at", listenedAtSec)
            }
            put("track_metadata", metadata)
        }
        val bodyJson = JSONObject().apply {
            put("listen_type", listenType)
            put("payload", JSONArray().put(item))
        }.toString()

        runCatching {
            val req = Request.Builder()
                .url(SUBMIT_URL)
                .header("Authorization", "Token $clean")
                .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "ListenBrainz $listenType HTTP ${resp.code}")
                }
                resp.isSuccessful
            }
        }.onFailure { Log.w(TAG, "ListenBrainz $listenType failed", it) }.getOrDefault(false)
    }
}
