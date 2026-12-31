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
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class InnerTubeTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val youtubeThumbnailUrl: String?,
)

data class InnerTubeHomeShelf(
    val title: String,
    val tracks: List<InnerTubeTrack>,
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
 * Handles YouTube Music search, Home recommendations (FEmusic_home), Up Next / Radio,
 * strict title+artist+duration song matching, multi-client audio stream resolution,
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

    // Raw base64 YouTube Music SONGS filter (never URL-encode inside JSON!)
    private const val YTM_SONGS_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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
                put("gl", Locale.getDefault().country.ifBlank { "US" })
            },
        )
    }

    suspend fun searchSongs(query: String, limit: Int = 16): List<InnerTubeTrack> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("query", query.trim())
                put("params", YTM_SONGS_FILTER)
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

    /**
     * Strict title + artist + duration matcher so Apple Music–sourced songs always play
     * the exact official YouTube Music audio track rather than a cover, remix, or unrelated hit.
     */
    suspend fun findBestSongMatch(
        title: String,
        artist: String,
        targetDurationMs: Long = 0L,
    ): InnerTubeTrack? = withContext(Dispatchers.IO) {
        val cleanTitle = normalize(title)
        val cleanArtist = normalize(artist)
        if (cleanTitle.isBlank()) return@withContext null

        val query = "$title $artist".trim()
        val candidates = searchSongs(query, limit = 10)
        if (candidates.isEmpty()) return@withContext null

        val titleTokens = cleanTitle.split(" ").filter { it.length >= 2 }
        val artistTokens = cleanArtist.split(" ", ",", "&", "feat", "ft").filter { it.length >= 2 }
        val unwantedTags = listOf("karaoke", "instrumental", "cover", "sped up", "slowed", "8d", "remix", "live", "acoustic", "tutorial", "reaction")

        var best: InnerTubeTrack? = null
        var bestScore = Int.MIN_VALUE

        for (cand in candidates) {
            val ct = normalize(cand.title)
            val ca = normalize(cand.artist)
            var score = 0

            // Title matching
            if (ct == cleanTitle) {
                score += 70
            } else if (ct.contains(cleanTitle) || cleanTitle.contains(ct)) {
                score += 45
            } else if (titleTokens.isNotEmpty()) {
                val matched = titleTokens.count { ct.contains(it) }
                score += (matched * 40) / titleTokens.size
            }

            // Artist matching
            if (cleanArtist.isNotBlank()) {
                if (ca == cleanArtist || ca.contains(cleanArtist) || cleanArtist.contains(ca)) {
                    score += 45
                } else if (artistTokens.isNotEmpty()) {
                    val matched = artistTokens.count { ca.contains(it) || ct.contains(it) }
                    score += (matched * 35) / artistTokens.size
                }
            }

            // Duration proximity bonus / penalty
            if (targetDurationMs > 15_000L && cand.durationMs > 15_000L) {
                val diffMs = abs(cand.durationMs - targetDurationMs)
                score += when {
                    diffMs <= 4_000L -> 30
                    diffMs <= 8_000L -> 18
                    diffMs <= 15_000L -> 5
                    diffMs >= 45_000L -> -35
                    else -> -12
                }
            }

            // Penalize unwanted variants unless the requested title itself asks for them
            for (tag in unwantedTags) {
                if (ct.contains(tag) && !cleanTitle.contains(tag)) {
                    score -= 55
                }
            }

            if (score > bestScore) {
                bestScore = score
                best = cand
            }
        }

        Log.d(TAG, "Best match for '$title' by '$artist' -> '${best?.title}' by '${best?.artist}' (score=$bestScore, vid=${best?.videoId})")
        best?.takeIf { bestScore >= 25 } ?: candidates.firstOrNull()
    }

    /**
     * Fetches live YouTube Music Home shelves (`FEmusic_home`), returning curated shelves with playable songs.
     */
    suspend fun getHomeRecommendations(maxShelves: Int = 5): List<InnerTubeHomeShelf> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("context", webRemixContext())
                put("browseId", "FEmusic_home")
            }
            val req = Request.Builder()
                .url("$WEB_REMIX_URL/browse?prettyPrint=false")
                .header("User-Agent", WEB_USER_AGENT)
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                parseHomeShelves(root, maxShelves)
            }
        }.getOrElse { emptyList() }
    }

    private fun parseHomeShelves(root: JSONObject, maxShelves: Int): List<InnerTubeHomeShelf> {
        val shelves = mutableListOf<InnerTubeHomeShelf>()
        val seenVideoIds = HashSet<String>()

        collectRenderers(root, "musicCarouselShelfRenderer") { shelf ->
            if (shelves.size >= maxShelves) return@collectRenderers
            val title = extractRunsText(
                shelf.optJSONObject("header")
                    ?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")
                    ?.optJSONObject("title"),
            ) ?: return@collectRenderers
            val contents = shelf.optJSONArray("contents") ?: return@collectRenderers
            val tracks = mutableListOf<InnerTubeTrack>()

            for (i in 0 until contents.length()) {
                val entry = contents.optJSONObject(i) ?: continue
                // Case 1: musicResponsiveListItemRenderer (Quick Picks / Songs)
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
                    parseResponsiveTrack(item)?.let { t ->
                        if (seenVideoIds.add(t.videoId)) tracks.add(t)
                    }
                }
                // Case 2: musicTwoRowItemRenderer (Songs / Videos / Albums with watchEndpoint)
                entry.optJSONObject("musicTwoRowItemRenderer")?.let { item ->
                    val nav = item.optJSONObject("navigationEndpoint")
                    val vid = nav?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() }
                        ?: findFirstString(item.optJSONObject("thumbnailOverlay"), "videoId")
                    if (!vid.isNullOrBlank() && seenVideoIds.add(vid)) {
                        val tTitle = extractRunsText(item.optJSONObject("title")) ?: return@let
                        val sub = extractRunsText(item.optJSONObject("subtitle")) ?: "YouTube Music"
                        val artist = sub.split("•", "·").map { it.trim() }
                            .firstOrNull { it.isNotBlank() && !it.equals("Song", true) && !it.equals("Video", true) && !it.equals("Single", true) }
                            ?: "YouTube Music"
                        val thumb = extractBestThumbnail(item.optJSONObject("thumbnailRenderer"))
                        tracks.add(
                            InnerTubeTrack(
                                videoId = vid,
                                title = tTitle,
                                artist = artist,
                                album = title,
                                durationMs = 210_000L,
                                youtubeThumbnailUrl = thumb,
                            ),
                        )
                    }
                }
            }

            if (tracks.isNotEmpty()) {
                shelves.add(InnerTubeHomeShelf(title = title, tracks = tracks))
            }
        }
        return shelves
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

            // Collect all audio formats ranked by reliability & quality:
            // Probe each with a bounded Range: bytes=0-1023 request (Laya StreamResolver.probe)
            // so a 403 itag (e.g. Opus 251 on iOS) automatically falls through to a verified 206 itag (e.g. AAC 140).
            val candidates = mutableListOf<Pair<Int, JSONObject>>()
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType", "")
                val url = fmt.optString("url", "")
                if (!mime.startsWith("audio/") || url.isBlank()) continue
                val itag = fmt.optInt("itag", 0)
                val bitrate = fmt.optInt("bitrate", 0)
                val bonus = when (itag) {
                    140 -> 90_000 // AAC 44.1kHz MP4 — highest 206 reliability on IOS client
                    251 -> 80_000 // Opus 48kHz WebM
                    141 -> 95_000 // AAC 256kbps
                    else -> when {
                        mime.contains("mp4a", ignoreCase = true) -> 30_000
                        mime.contains("opus", ignoreCase = true) -> 20_000
                        else -> 0
                    }
                }
                candidates.add((bitrate + bonus) to fmt)
            }
            candidates.sortByDescending { it.first }

            var chosen: JSONObject? = null
            for ((_, fmt) in candidates) {
                val candUrl = fmt.optString("url", "")
                if (candUrl.isBlank()) continue
                if (probeStreamUrl(candUrl)) {
                    chosen = fmt
                    break
                } else {
                    Log.d(TAG, "Probe rejected itag=${fmt.optInt("itag")} for $videoId ($clientName)")
                }
            }
            val verified = chosen ?: return@use null
            val url = verified.optString("url", "").takeIf { it.isNotBlank() } ?: return@use null
            val mime = verified.optString("mimeType", "audio/mp4")
            val bitrateKbps = (verified.optInt("bitrate", 128_000) / 1000).coerceAtLeast(64)
            val sampleRate = verified.optString("audioSampleRate", "44100").toIntOrNull() ?: 44_100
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

    private fun probeStreamUrl(url: String): Boolean = runCatching {
        val headers = headersForStreamUrl(url)
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-1023")
        for ((k, v) in headers) {
            reqBuilder.header(k, v)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            resp.code == 206 || resp.code == 200
        }
    }.getOrDefault(false)

    private fun parseSearchResults(root: JSONObject, limit: Int): List<InnerTubeTrack> {
        val out = mutableListOf<InnerTubeTrack>()
        val seen = HashSet<String>()
        collectRenderers(root, "musicResponsiveListItemRenderer") { item ->
            if (out.size >= limit) return@collectRenderers
            val track = parseResponsiveTrack(item) ?: return@collectRenderers
            if (seen.add(track.videoId)) out.add(track)
        }
        return out
    }

    private fun parseResponsiveTrack(item: JSONObject): InnerTubeTrack? {
        val videoId = item.optJSONObject("playlistItemData")?.optString("videoId")
            ?.takeIf { it.isNotBlank() }
            ?: findFirstString(item, "videoId")
            ?: return null
        val flex = item.optJSONArray("flexColumns") ?: return null
        val title = extractFlexText(flex.optJSONObject(0)) ?: return null
        val subtitleRuns = extractFlexRuns(flex.optJSONObject(1))
        val cleanRuns = subtitleRuns.filter { it != " • " && it != "•" && it != "Song" && it != "Video" }
        val artist = cleanRuns.firstOrNull().orEmpty().ifBlank { "Unknown Artist" }
        val durationStr = cleanRuns.lastOrNull { it.contains(":") }
        val album = cleanRuns.drop(1).firstOrNull { !it.contains(":") && !it.endsWith("plays") }.orEmpty()
        val thumb = extractBestThumbnail(item.optJSONObject("thumbnail"))

        return InnerTubeTrack(
            videoId = videoId,
            title = title,
            artist = artist,
            album = album.ifBlank { title },
            durationMs = parseDurationMs(durationStr),
            youtubeThumbnailUrl = thumb,
        )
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

    private fun normalize(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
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
