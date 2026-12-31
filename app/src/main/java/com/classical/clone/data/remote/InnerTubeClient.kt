package com.classical.clone.data.remote

import android.net.Uri
import android.util.Log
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
    val clientName: String = "IOS",
    val userAgent: String = InnerTubeClient.IOS_USER_AGENT,
)

/**
 * Ported directly from Laya (https://github.com/impin2rex/Laya, GPL-3.0) Innertube.kt & PlayerClient.kt.
 * Handles YouTube Music search, Up Next / Radio recommendations, multi-client audio stream resolution,
 * and googlevideo c=/cver= header matching so ExoPlayer byte-range fetches never 403.
 */
object InnerTubeClient {
    private const val TAG = "InnerTubeClient"

    const val IOS_VERSION = "20.10.4"
    const val IOS_USER_AGENT =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

    private const val IOS_RECENT_VERSION = "19.45.4"
    private const val IOS_RECENT_USER_AGENT =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1 like Mac OS X;)"

    const val ANDROID_VR_VERSION = "1.65.10"
    const val STREAM_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private const val ANDROID_VR_LEGACY_VERSION = "1.43.32"
    private const val ANDROID_VR_LEGACY_UA =
        "com.google.android.apps.youtube.vr.oculus/1.43.32 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)"

    private const val ANDROID_MUSIC_VERSION = "8.39.42"
    private const val ANDROID_MUSIC_UA =
        "com.google.android.apps.youtube.music/8.39.42 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip"

    private const val ANDROID_UA =
        "com.google.android.youtube/21.26.364 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002; Cronet/132.0.6834.79) gzip"

    private const val WEB_REMIX_URL = "https://music.youtube.com/youtubei/v1"
    private const val YOUTUBE_API_URL = "https://www.youtube.com/youtubei/v1"
    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Ported from Laya PlayerClient.forStreamUrl(url):
     * googlevideo bakes the minting client into `c=`/`cver=` and returns 403 if media fetch
     * headers don't match that client.
     */
    fun headersForStreamUrl(url: String): Map<String, String> {
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val name = parsed?.getQueryParameter("c")?.uppercase() ?: "IOS"
        val version = parsed?.getQueryParameter("cver")
        return when {
            name.startsWith("IOS") -> mapOf(
                "User-Agent" to if (version == IOS_RECENT_VERSION) IOS_RECENT_USER_AGENT else IOS_USER_AGENT,
            )
            name == "ANDROID_VR" -> mapOf(
                "User-Agent" to if (version == ANDROID_VR_LEGACY_VERSION) ANDROID_VR_LEGACY_UA else STREAM_USER_AGENT,
            )
            name == "ANDROID_MUSIC" -> mapOf("User-Agent" to ANDROID_MUSIC_UA)
            name.startsWith("ANDROID") -> mapOf("User-Agent" to ANDROID_UA)
            name == "WEB_REMIX" -> mapOf(
                "User-Agent" to WEB_USER_AGENT,
                "Origin" to "https://music.youtube.com",
                "Referer" to "https://music.youtube.com/",
            )
            name.startsWith("WEB") || name == "MWEB" -> mapOf(
                "User-Agent" to WEB_USER_AGENT,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/",
            )
            else -> mapOf("User-Agent" to IOS_USER_AGENT)
        }
    }

    private fun webRemixContext(): JSONObject = JSONObject().apply {
        put(
            "client",
            JSONObject().apply {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20260707.12.00")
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

    suspend fun resolveStream(
        videoId: String,
        skipClients: Set<String> = emptySet(),
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        // IOS first (verified live HTTP 206 OK), followed by IOS_RECENT, ANDROID_VR, ANDROID_MUSIC
        val attempts = listOf(
            Triple("IOS", IOS_VERSION, IOS_USER_AGENT),
            Triple("IOS_RECENT", IOS_RECENT_VERSION, IOS_RECENT_USER_AGENT),
            Triple("ANDROID_VR", ANDROID_VR_VERSION, STREAM_USER_AGENT),
            Triple("ANDROID_MUSIC", ANDROID_MUSIC_VERSION, ANDROID_MUSIC_UA),
        )
        for ((tag, clientVersion, ua) in attempts) {
            if (tag in skipClients) continue
            val apiClientName = if (tag == "IOS_RECENT") "IOS" else tag
            val stream = runCatching {
                fetchPlayerStream(videoId, apiClientName, clientVersion, ua)
            }.getOrNull()
            if (stream != null) {
                Log.d(TAG, "Resolved $videoId via $tag -> ${stream.codecLabel} ${stream.bitrateKbps}kbps")
                return@withContext stream.copy(clientName = tag, userAgent = ua)
            }
        }
        Log.w(TAG, "All InnerTube clients failed to resolve $videoId")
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
                            when (clientName) {
                                "IOS" -> {
                                    put("deviceMake", "Apple")
                                    put("deviceModel", "iPhone16,2")
                                    put("osName", "iOS")
                                    put("osVersion", if (clientVersion == IOS_RECENT_VERSION) "18.5" else "18.3.2")
                                }
                                "ANDROID_VR" -> {
                                    put("deviceMake", "Oculus")
                                    put("deviceModel", "Quest 3")
                                    put("osName", "Android")
                                    put("osVersion", "12L")
                                    put("androidSdkVersion", 32)
                                }
                                else -> {
                                    put("osName", "Android")
                                    put("osVersion", "15")
                                    put("androidSdkVersion", 35)
                                }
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
            val status = root.optJSONObject("playabilityStatus")?.optString("status", "")
            if (status != "OK") {
                Log.d(TAG, "$clientName playability=$status for $videoId")
                return@use null
            }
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
                val bonus = when {
                    mime.contains("opus", ignoreCase = true) -> 40_000
                    mime.contains("mp4a", ignoreCase = true) -> 25_000
                    else -> 0
                }
                val score = bitrate + bonus
                if (score > bestScore) {
                    bestScore = score
                    best = fmt
                }
            }
            val chosen = best ?: return@use null
            val url = chosen.optString("url", "").takeIf { it.isNotBlank() } ?: return@use null
            val mime = chosen.optString("mimeType", "audio/mp4")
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
                clientName = clientName,
                userAgent = userAgent,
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
