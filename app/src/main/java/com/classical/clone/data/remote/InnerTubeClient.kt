package com.classical.clone.data.remote

import java.net.URI
import java.net.URLDecoder
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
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
 * Ported from Laya (https://github.com/impin2rex/Laya, GPL-3.0) Innertube.kt & PlayerClient.kt.
 * Uses direct-URL InnerTube clients (IOS 20.10.4, IOS 20.03.02, ANDROID_VR 1.65.10/1.43.32)
 * paired with live visitorData from /youtubei/v1/visitor_id (avoiding LOGIN_REQUIRED bot blocks),
 * sticky last-good client, monotonic 3-hour stream cache, in-flight coalescing, and exact
 * googlevideo c=/cver= header matching so ExoPlayer byte-range fetches return HTTP 206.
 */
object InnerTubeClient {
    private const val TAG = "InnerTubeClient"

    // IOS 20.10.4 and 20.03.02 return direct unencrypted audio URLs (unlike 21.x which require JS signatureCipher)
    const val IOS_VERSION = "20.10.4"
    const val IOS_USER_AGENT =
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

    private const val IOS_ALT_VERSION = "20.03.02"
    private const val IOS_ALT_USER_AGENT =
        "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X;)"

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

    private const val TVHTML5_UA =
        "Mozilla/5.0(SMART-TV; Linux; Tizen 4.0.0.2) AppleWebkit/605.1.15 (KHTML, like Gecko) SamsungBrowser/9.2 TV Safari/605.1.15"

    private const val VISIONOS_UA =
        "com.google.ios.youtube/1.02 (RealityDevice14,1; U; CPU visionOS 1_2 like Mac OS X;)"

    private const val WEB_REMIX_URL = "https://music.youtube.com/youtubei/v1"
    private const val YOUTUBE_API_URL = "https://www.youtube.com/youtubei/v1"
    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

    // Raw base64 YouTube Music SONGS filter (never URL-encode inside JSON!)
    private const val YTM_SONGS_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="

    private const val STREAM_CACHE_TTL_MS = 3L * 60L * 60L * 1000L // 3 hours
    private const val STREAM_CACHE_MAX_ENTRIES = 120
    private const val VISITOR_DATA_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val streamClient = client.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val probeClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private data class ClientProfile(
        val tag: String,
        val apiClientName: String,
        val clientVersion: String,
        val userAgent: String,
        val origin: String? = null,
    )

    private val allClients = listOf(
        ClientProfile("IOS", "IOS", IOS_VERSION, IOS_USER_AGENT),
        ClientProfile("ANDROID_VR", "ANDROID_VR", ANDROID_VR_VERSION, STREAM_USER_AGENT),
        ClientProfile("IOS_ALT", "IOS", IOS_ALT_VERSION, IOS_ALT_USER_AGENT),
        ClientProfile("ANDROID_VR_LEGACY", "ANDROID_VR", ANDROID_VR_LEGACY_VERSION, ANDROID_VR_LEGACY_UA),
        ClientProfile("ANDROID_MUSIC", "ANDROID_MUSIC", ANDROID_MUSIC_VERSION, ANDROID_MUSIC_UA),
    )

    private data class CachedStream(
        val stream: ResolvedStream,
        val expiresAtElapsedMs: Long,
    )

    @Volatile
    private var lastGoodClientTag: String? = null

    @Volatile
    private var cachedVisitorData: String? = null

    @Volatile
    private var visitorDataExpiresAtMs: Long = 0L

    private val visitorLock = Any()

    private val streamCache = ConcurrentHashMap<String, CachedStream>()
    private val evictionGen = ConcurrentHashMap<String, Long>()
    private val genCounter = AtomicLong(0L)
    private val inFlight = ConcurrentHashMap<String, Deferred<ResolvedStream?>>()
    private val resolveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun evictCachedStream(videoId: String) {
        if (videoId.isBlank()) return
        evictionGen[videoId] = genCounter.incrementAndGet()
        streamCache.remove(videoId)
        inFlight.remove(videoId)?.cancel()
    }

    private fun ensureVisitorData(): String? {
        val now = monotonicMs()
        cachedVisitorData?.takeIf { it.isNotBlank() && now < visitorDataExpiresAtMs }?.let { return it }
        synchronized(visitorLock) {
            val nowLocked = monotonicMs()
            cachedVisitorData?.takeIf { it.isNotBlank() && nowLocked < visitorDataExpiresAtMs }?.let { return it }
            val fetched = runCatching {
                val payload = JSONObject().apply {
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", "IOS")
                                    put("clientVersion", IOS_VERSION)
                                    put("hl", "en")
                                    put("gl", "US")
                                },
                            )
                        },
                    )
                }
                val req = Request.Builder()
                    .url("$YOUTUBE_API_URL/visitor_id?prettyPrint=false")
                    .header("User-Agent", IOS_USER_AGENT)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                streamClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val root = JSONObject(resp.body?.string().orEmpty())
                    root.optJSONObject("responseContext")?.optString("visitorData", "")?.takeIf { it.isNotBlank() }
                }
            }.getOrNull()
            if (!fetched.isNullOrBlank()) {
                cachedVisitorData = fetched
                visitorDataExpiresAtMs = monotonicMs() + VISITOR_DATA_TTL_MS
                Log.d(TAG, "Fetched fresh visitorData (${fetched.take(16)}...)")
            }
            return fetched
        }
    }

    private fun monotonicMs(): Long = System.nanoTime() / 1_000_000L

    private fun parseQueryParam(url: String, key: String): String? {
        val query = runCatching { URI(url).rawQuery }.getOrNull() ?: return null
        for (part in query.split('&')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val k = part.substring(0, eq)
            if (k == key) {
                return runCatching { URLDecoder.decode(part.substring(eq + 1), "UTF-8") }.getOrNull()
            }
        }
        return null
    }

    fun headersForStreamUrl(url: String): Map<String, String> {
        val name = parseQueryParam(url, "c")?.uppercase() ?: "IOS"
        val version = parseQueryParam(url, "cver")
        return when {
            name == "VISIONOS" -> mapOf("User-Agent" to VISIONOS_UA)
            name.startsWith("IOS") -> mapOf(
                "User-Agent" to if (version == IOS_ALT_VERSION) IOS_ALT_USER_AGENT else IOS_USER_AGENT,
            )
            name == "ANDROID_VR" -> mapOf(
                "User-Agent" to if (version == ANDROID_VR_LEGACY_VERSION) ANDROID_VR_LEGACY_UA else STREAM_USER_AGENT,
            )
            name == "ANDROID_MUSIC" -> mapOf("User-Agent" to ANDROID_MUSIC_UA)
            name.startsWith("ANDROID") -> mapOf("User-Agent" to ANDROID_UA)
            name.startsWith("TVHTML5") -> mapOf(
                "User-Agent" to TVHTML5_UA,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/",
            )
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

            if (ct == cleanTitle) {
                score += 70
            } else if (ct.contains(cleanTitle) || cleanTitle.contains(ct)) {
                score += 45
            } else if (titleTokens.isNotEmpty()) {
                val matched = titleTokens.count { ct.contains(it) }
                score += (matched * 40) / titleTokens.size
            }

            if (cleanArtist.isNotBlank()) {
                if (ca == cleanArtist || ca.contains(cleanArtist) || cleanArtist.contains(ca)) {
                    score += 45
                } else if (artistTokens.isNotEmpty()) {
                    val matched = artistTokens.count { ca.contains(it) || ct.contains(it) }
                    score += (matched * 35) / artistTokens.size
                }
            }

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
        best?.takeIf { bestScore >= 25 }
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
                entry.optJSONObject("musicResponsiveListItemRenderer")?.let { item ->
                    parseResponsiveTrack(item)?.let { t ->
                        if (seenVideoIds.add(t.videoId)) tracks.add(t)
                    }
                }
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

        // Retry path with explicit skipClients bypasses cache and in-flight coalescing
        if (skipClients.isNotEmpty()) {
            return@withContext resolveStreamUncached(videoId, skipClients)
        }

        // Fast-path monotonic cache check
        val now = monotonicMs()
        streamCache[videoId]?.let { cached ->
            if (cached.expiresAtElapsedMs > now) {
                Log.d(TAG, "Cache hit for $videoId (${cached.stream.clientName} ${cached.stream.codecLabel})")
                return@withContext cached.stream
            } else {
                streamCache.remove(videoId, cached)
            }
        }

        // Coalesce concurrent resolves for the same videoId safely using CoroutineStart.LAZY + putIfAbsent
        val candidate = resolveScope.async(start = CoroutineStart.LAZY) {
            resolveStreamUncached(videoId, emptySet())
        }
        val existing = inFlight.putIfAbsent(videoId, candidate)
        val active = if (existing != null) {
            candidate.cancel()
            existing
        } else {
            candidate.invokeOnCompletion { inFlight.remove(videoId, candidate) }
            candidate.start()
            candidate
        }
        try {
            active.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.w(TAG, "Coalesced resolveStream failed for $videoId: ${e.message}")
            null
        }
    }

    private suspend fun resolveStreamUncached(
        videoId: String,
        skipClients: Set<String>,
    ): ResolvedStream? {
        val startGen = evictionGen[videoId] ?: 0L
        val visitorData = ensureVisitorData()
        val preferred = lastGoodClientTag
        val ordered = if (preferred != null && preferred !in skipClients) {
            val top = allClients.firstOrNull { it.tag == preferred }
            if (top != null) listOf(top) + allClients.filter { it.tag != preferred } else allClients
        } else {
            allClients
        }

        // Tier 1: Fast direct-URL InnerTube clients (200-500ms, zero JS overhead)
        for (profile in ordered) {
            if (profile.tag in skipClients) continue
            val stream = runCatching {
                fetchPlayerStream(videoId, profile, visitorData)
            }.getOrNull()
            if (stream != null) {
                lastGoodClientTag = profile.tag
                val resolved = stream.copy(clientName = profile.tag, userAgent = profile.userAgent)
                if ((evictionGen[videoId] ?: 0L) == startGen) {
                    putStreamCache(videoId, resolved)
                }
                Log.d(TAG, "Resolved $videoId via ${profile.tag} -> ${resolved.codecLabel} ${resolved.bitrateKbps}kbps")
                return resolved
            }
        }

        // Tier 2: Independent NewPipeExtractor failsafe (Rhino JS signatureCipher + n-param solver)
        if ("NEWPIPE" !in skipClients) {
            Log.d(TAG, "Direct InnerTube exhausted for $videoId; falling back to NewPipeExtractor")
            val npStream = NewPipeStreamResolver.resolve(videoId)
            if (npStream != null) {
                if ((evictionGen[videoId] ?: 0L) == startGen) {
                    putStreamCache(videoId, npStream)
                }
                Log.d(TAG, "Resolved $videoId via NEWPIPE -> ${npStream.codecLabel} ${npStream.bitrateKbps}kbps")
                return npStream
            }
        }

        Log.w(TAG, "All stream resolvers (InnerTube + NewPipe) failed for $videoId (skipped=$skipClients)")
        return null
    }

    private fun putStreamCache(videoId: String, stream: ResolvedStream) {
        val now = monotonicMs()
        if (streamCache.size >= STREAM_CACHE_MAX_ENTRIES) {
            val iter = streamCache.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if (entry.value.expiresAtElapsedMs <= now) iter.remove()
            }
            if (streamCache.size >= STREAM_CACHE_MAX_ENTRIES) {
                streamCache.entries.minByOrNull { it.value.expiresAtElapsedMs }?.key?.let {
                    streamCache.remove(it)
                }
            }
        }
        streamCache[videoId] = CachedStream(stream, now + STREAM_CACHE_TTL_MS)
    }

    private fun fetchPlayerStream(
        videoId: String,
        profile: ClientProfile,
        visitorData: String?,
    ): ResolvedStream? {
        val clientName = profile.apiClientName
        val clientVersion = profile.clientVersion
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
                            if (!visitorData.isNullOrBlank()) {
                                put("visitorData", visitorData)
                            }
                            when (clientName) {
                                "IOS" -> {
                                    put("deviceMake", "Apple")
                                    put("deviceModel", "iPhone16,2")
                                    put("osName", "iOS")
                                    put("osVersion", if (clientVersion == IOS_ALT_VERSION) "18.2" else "18.3.2")
                                }
                                "ANDROID_VR" -> {
                                    put("deviceMake", "Oculus")
                                    put("deviceModel", "Quest 3")
                                    put("osName", "Android")
                                    put("osVersion", if (clientVersion == ANDROID_VR_LEGACY_VERSION) "12" else "12L")
                                    put("androidSdkVersion", if (clientVersion == ANDROID_VR_LEGACY_VERSION) 31 else 32)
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
        val reqBuilder = Request.Builder()
            .url("$YOUTUBE_API_URL/player?prettyPrint=false")
            .header("User-Agent", profile.userAgent)
            .post(payload.toString().toRequestBody(jsonMediaType))
        if (!visitorData.isNullOrBlank()) {
            reqBuilder.header("X-Goog-Visitor-Id", visitorData)
        }
        profile.origin?.let { orig ->
            reqBuilder.header("Origin", orig)
            reqBuilder.header("Referer", "$orig/")
        }

        return streamClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                Log.d(TAG, "${profile.tag} HTTP ${resp.code} for $videoId")
                return@use null
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val status = root.optJSONObject("playabilityStatus")?.optString("status", "")
            if (status != "OK") {
                Log.d(TAG, "${profile.tag} playability=$status for $videoId")
                return@use null
            }
            val streamingData = root.optJSONObject("streamingData") ?: return@use null
            val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()

            // Collect direct-URL audio formats ranked by reliability & quality; cap probes to top 2 candidates
            val candidates = mutableListOf<Pair<Int, JSONObject>>()
            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType", "")
                val url = fmt.optString("url", "")
                if (!mime.startsWith("audio/") || url.isBlank()) continue
                val itag = fmt.optInt("itag", 0)
                val bitrate = fmt.optInt("bitrate", 0)
                val bonus = when (itag) {
                    141 -> 95_000 // AAC 256kbps
                    140 -> 90_000 // AAC 44.1kHz MP4 — highest 206 reliability
                    251 -> 80_000 // Opus 48kHz WebM
                    else -> when {
                        mime.contains("mp4a", ignoreCase = true) -> 30_000
                        mime.contains("opus", ignoreCase = true) -> 20_000
                        else -> 0
                    }
                }
                candidates.add((bitrate + bonus) to fmt)
            }
            if (candidates.isEmpty()) {
                Log.d(TAG, "${profile.tag} returned 0 direct audio URLs for $videoId")
                return@use null
            }
            candidates.sortByDescending { it.first }

            var chosen: JSONObject? = null
            for ((_, fmt) in candidates.take(2)) {
                val candUrl = fmt.optString("url", "")
                if (candUrl.isBlank()) continue
                if (probeStreamUrl(candUrl)) {
                    chosen = fmt
                    break
                } else {
                    Log.d(TAG, "Probe rejected itag=${fmt.optInt("itag")} for $videoId (${profile.tag})")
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
                clientName = profile.tag,
                userAgent = profile.userAgent,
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
        probeClient.newCall(reqBuilder.build()).execute().use { resp ->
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
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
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
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 210_000L
        }
    }
}
