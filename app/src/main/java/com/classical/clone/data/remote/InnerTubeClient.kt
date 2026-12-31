package com.classical.clone.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class InnerTubeTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val youtubeThumbnailUrl: String?,
)

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val codecLabel: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val isLossless: Boolean = false,
    val sourceName: String = "YouTube Music",
)

/**
 * Ported from Laya (https://github.com/impin2rex/Laya, GPL-3.0) Innertube.kt & PlayerClient.kt.
 * Handles YouTube Music search, Up Next / Radio recommendations, and multi-client audio stream resolution.
 */
object InnerTubeClient {
    const val STREAM_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private const val WEB_REMIX_URL = "https://music.youtube.com/youtubei/v1"
    private const val YOUTUBE_API_URL = "https://www.youtube.com/youtubei/v1"
    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val IOS_USER_AGENT =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun webRemixContext(): JSONObject = JSONObject().apply {
        put(
            "client",
            JSONObject().apply {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20250115.01.00")
                put("hl", "en")
                put("gl", "US")
            },
        )
    }

    suspend fun searchSongs(query: String, limit: Int = 16): List<InnerTubeTrack> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("query", query.trim())
                // Filter param for Songs on YouTube Music
                put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            }
            val req = Request.Builder()
                .url("$WEB_REMIX_URL/search?prettyPrint=false")
                .header("User-Agent", WEB_USER_AGENT)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                parseSearchResults(JSONObject(body), limit)
            }
        }.getOrElse { emptyList() }
    }

    suspend fun getUpNextRecommendations(videoId: String, limit: Int = 15): List<InnerTubeTrack> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
                put("isAudioOnly", true)
            }
            val req = Request.Builder()
                .url("$WEB_REMIX_URL/next?prettyPrint=false")
                .header("User-Agent", WEB_USER_AGENT)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                parseUpNext(JSONObject(body), videoId, limit)
            }
        }.getOrElse { emptyList() }
    }

    suspend fun resolveStream(videoId: String): ResolvedStream? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        // Multi-client fallback chain adapted from Laya's PlayerClient.kt
        val attempts = listOf(
            Triple("ANDROID_VR", "1.60.19", STREAM_USER_AGENT),
            Triple("IOS", "20.10.4", IOS_USER_AGENT),
            Triple("ANDROID_MUSIC", "7.29.52", "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14) gzip"),
        )
        for ((clientName, clientVersion, ua) in attempts) {
            val stream = runCatching { fetchPlayerStream(videoId, clientName, clientVersion, ua) }.getOrNull()
            if (stream != null) return@withContext stream
        }
        null
    }

    private fun fetchPlayerStream(
        videoId: String,
        clientName: String,
        clientVersion: String,
        userAgent: String,
    ): ResolvedStream? {
        val payload = JSONObject().apply {
            put(
                "context",
                JSONObject().apply {
                    put(
                        "client",
                        JSONObject().apply {
                            put("clientName", clientName)
                            put("clientVersion", clientVersion)
                            put("hl", "en")
                            put("gl", "US")
                            if (clientName == "IOS") {
                                put("deviceMake", "Apple")
                                put("deviceModel", "iPhone16,2")
                                put("osName", "iOS")
                                put("osVersion", "18.3.2")
                            } else {
                                put("androidSdkVersion", 34)
                            }
                        },
                    )
                },
            )
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val req = Request.Builder()
            .url("$YOUTUBE_API_URL/player?prettyPrint=false")
            .header("User-Agent", userAgent)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val root = JSONObject(resp.body?.string().orEmpty())
            val streamingData = root.optJSONObject("streamingData") ?: return@use null
            val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()

            var best: JSONObject? = null
            var bestScore = -1
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType", "")
                val url = fmt.optString("url", "")
                if (!mime.startsWith("audio/") || url.isBlank()) continue
                val bitrate = fmt.optInt("bitrate", 0)
                val bonus = if (mime.contains("opus", ignoreCase = true)) 40_000 else if (mime.contains("mp4a", ignoreCase = true)) 25_000 else 0
                val score = bitrate + bonus
                if (score > bestScore) {
                    bestScore = score
                    best = fmt
                }
            }
            val chosen = best ?: return@use null
            val url = chosen.optString("url", "").takeIf { it.isNotBlank() } ?: return@use null
            val mime = chosen.optString("mimeType", "audio/webm")
            val bitrateKbps = (chosen.optInt("bitrate", 128_000) / 1000).coerceAtLeast(64)
            val sampleRate = chosen.optString("audioSampleRate", "48000").toIntOrNull() ?: 48_000
            val codec = when {
                mime.contains("opus", ignoreCase = true) -> "Opus"
                mime.contains("mp4a", ignoreCase = true) -> "AAC"
                else -> "Audio"
            }
            ResolvedStream(
                url = url,
                mimeType = mime.substringBefore(';'),
                codecLabel = codec,
                bitrateKbps = bitrateKbps,
                sampleRateHz = sampleRate,
                isLossless = false,
                sourceName = "YouTube Music",
            )
        }
    }

    private fun parseSearchResults(root: JSONObject, limit: Int): List<InnerTubeTrack> {
        val out = mutableListOf<InnerTubeTrack>()
        val seen = HashSet<String>()
        collectRenderers(root, "musicResponsiveListItemRenderer") { item ->
            if (out.size >= limit) return@collectRenderers
            val videoId = item.optJSONObject("playlistItemData")?.optString("videoId")
                ?.takeIf { it.isNotBlank() }
                ?: findFirstString(item, "videoId")
                ?: return@collectRenderers
            if (!seen.add(videoId)) return@collectRenderers

            val flex = item.optJSONArray("flexColumns") ?: return@collectRenderers
            val title = extractFlexText(flex.optJSONObject(0)) ?: return@collectRenderers
            val subtitleRuns = extractFlexRuns(flex.optJSONObject(1))
            val cleanRuns = subtitleRuns.filter { it != " • " && it != "•" && it != "Song" && it != "Video" }
            val artist = cleanRuns.firstOrNull().orEmpty().ifBlank { "Unknown Artist" }
            val durationStr = cleanRuns.lastOrNull { it.contains(":") }
            val album = cleanRuns.drop(1).firstOrNull { !it.contains(":") && !it.endsWith("plays") }.orEmpty()
            val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))

            out.add(
                InnerTubeTrack(
                    videoId = videoId,
                    title = title,
                    artist = artist,
                    album = album.ifBlank { title },
                    durationMs = parseDurationMs(durationStr),
                    youtubeThumbnailUrl = thumb,
                ),
            )
        }
        return out
    }

    private fun parseUpNext(root: JSONObject, seedVideoId: String, limit: Int): List<InnerTubeTrack> {
        val out = mutableListOf<InnerTubeTrack>()
        val seen = hashSetOf(seedVideoId)
        collectRenderers(root, "playlistPanelVideoRenderer") { item ->
            if (out.size >= limit) return@collectRenderers
            val videoId = item.optString("videoId", "").takeIf { it.isNotBlank() } ?: return@collectRenderers
            if (!seen.add(videoId)) return@collectRenderers
            val title = extractRunsText(item.optJSONObject("title")) ?: return@collectRenderers
            val byline = extractRunsText(item.optJSONObject("shortBylineText"))
                ?: extractRunsText(item.optJSONObject("longBylineText"))
                ?: "YouTube Music"
            val durationStr = extractRunsText(item.optJSONObject("lengthText"))
            val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))
            out.add(
                InnerTubeTrack(
                    videoId = videoId,
                    title = title,
                    artist = byline.substringBefore(" • "),
                    album = title,
                    durationMs = parseDurationMs(durationStr),
                    youtubeThumbnailUrl = thumb,
                ),
            )
        }
        return out
    }

    private fun collectRenderers(node: Any?, key: String, onMatch: (JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                val target = node.optJSONObject(key)
                if (target != null) onMatch(target)
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != key) collectRenderers(node.opt(k), key, onMatch)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectRenderers(node.opt(i), key, onMatch)
                }
            }
        }
    }

    private fun findFirstString(node: Any?, key: String): String? {
        when (node) {
            is JSONObject -> {
                val direct = node.optString(key, "")
                if (direct.isNotBlank()) return direct
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findFirstString(node.opt(keys.next()), key)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findFirstString(node.opt(i), key)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun extractFlexText(col: JSONObject?): String? {
        val textObj = col?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")
        return extractRunsText(textObj)
    }

    private fun extractFlexRuns(col: JSONObject?): List<String> {
        val runs = col?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")
            ?.optJSONArray("runs") ?: return emptyList()
        return (0 until runs.length()).mapNotNull { runs.optJSONObject(it)?.optString("text")?.trim()?.takeIf { s -> s.isNotEmpty() } }
    }

    private fun extractRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
        }
        return sb.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun extractBestThumbnail(thumbObj: JSONObject?): String? {
        val inner = thumbObj?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail") ?: thumbObj
        val arr = inner?.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestW = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val url = t.optString("url", "")
            val w = t.optInt("width", 0)
            if (url.startsWith("http") && w >= bestW) {
                bestW = w
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun parseDurationMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 210_000L
        val parts = raw.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 210_000L
        }.coerceAtLeast(10_000L)
    }
}
