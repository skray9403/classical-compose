package com.classical.clone.data.remote

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class AppleAlbumBundle(
    val tracks: List<AppleAlbumTrack> = emptyList(),
    val canonicalArtworkUrl: String? = null,
    val genre: String? = null,
    val releaseDateLabel: String? = null,
    val copyright: String? = null,
    val editorialNotes: String? = null,
    val isExplicit: Boolean = false,
)

data class MotionPosterResult(
    val tallMp4Url: String? = null,
    val squareMp4Url: String? = null,
    val previewFrameUrl: String? = null,
    val canonicalArtworkUrl: String? = null,
) {
    val hasAny: Boolean get() = !tallMp4Url.isNullOrBlank() || !squareMp4Url.isNullOrBlank()
}

/**
 * Apple Music real Animated Artwork (Motion Poster) resolver ported from Laya's
 * AppleMusicCanvas + AppleClip (GPL-3.0):
 *  1. Scrapes the anonymous Apple Music web player JWT token (cached until expiry).
 *  2. Queries amp-api.music.apple.com for `editorialVideo` (motionDetailTall + motionDetailSquare).
 *  3. Flattens Apple's single-file HLS `.m3u8` into a direct H.264 `.mp4` URL playable by ExoPlayer
 *     with zero extra HLS dependency.
 */
object AppleMotionPosterClient {
    private const val TAG = "AppleMotionPoster"
    private const val AMP_BASE = "https://amp-api.music.apple.com/v1/catalog"
    private const val WEB_PLAYER = "https://music.apple.com/us/browse"
    private const val UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val TOKEN_RETRY_MS = 30L * 60_000L
    private const val MAX_WIDTH = 1080
    private const val DISK_CACHE_FILE = "motion_poster_cache_v2.json"
    private const val DISK_CACHE_VERSION = 2
    private const val MAX_DISK_ENTRIES = 250
    private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val diskLock = Any()
    @Volatile private var appCacheDir: File? = null
    @Volatile private var diskLoaded: Boolean = false

    fun init(context: Context) {
        val dir = context.applicationContext.cacheDir
        appCacheDir = dir
        if (diskLoaded) return
        diskLoaded = true
        diskScope.launch {
            loadDiskCache(dir)
        }
    }

    private fun loadDiskCache(dir: File) {
        synchronized(diskLock) {
            runCatching {
                val file = File(dir, DISK_CACHE_FILE)
                if (!file.exists()) return
                val root = JSONObject(file.readText())
                if (root.optInt("v", 0) != DISK_CACHE_VERSION) return
                val entries = root.optJSONObject("entries") ?: return
                val keys = entries.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val obj = entries.optJSONObject(k) ?: continue
                    val res = MotionPosterResult(
                        tallMp4Url = obj.optString("t", "").ifBlank { null },
                        squareMp4Url = obj.optString("s", "").ifBlank { null },
                        previewFrameUrl = obj.optString("p", "").ifBlank { null },
                        canonicalArtworkUrl = obj.optString("c", "").ifBlank { null },
                    )
                    if (res.hasAny) cache.putIfAbsent(k, res)
                }
                Log.d(TAG, "Loaded ${cache.size} cached motion poster entries from disk")
            }
        }
    }

    private fun persistDiskCacheAsync() {
        val dir = appCacheDir ?: return
        diskScope.launch {
            synchronized(diskLock) {
                runCatching {
                    val entries = JSONObject()
                    var count = 0
                    for ((k, v) in cache.entries) {
                        if (!v.hasAny) continue
                        if (count++ >= MAX_DISK_ENTRIES) break
                        entries.put(
                            k,
                            JSONObject().apply {
                                v.tallMp4Url?.let { put("t", it) }
                                v.squareMp4Url?.let { put("s", it) }
                                v.previewFrameUrl?.let { put("p", it) }
                                v.canonicalArtworkUrl?.let { put("c", it) }
                            },
                        )
                    }
                    val root = JSONObject().apply {
                        put("v", DISK_CACHE_VERSION)
                        put("entries", entries)
                    }
                    val tmp = File(dir, "$DISK_CACHE_FILE.tmp")
                    val dest = File(dir, DISK_CACHE_FILE)
                    tmp.writeText(root.toString())
                    if (!tmp.renameTo(dest)) {
                        dest.writeText(root.toString())
                        tmp.delete()
                    }
                }
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = ConcurrentHashMap<String, MotionPosterResult>()
    private val songIdCache = ConcurrentHashMap<String, String>()
    private val artistPortraitCache = ConcurrentHashMap<String, String>()
    private val artistMotionVideoCache = ConcurrentHashMap<String, String>()
    private val tokenLock = Any()
    private val rejectedTokens = mutableSetOf<String>()

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var tokenExpiresAtMs: Long = 0L

    @Volatile
    private var retryTokenAfterMs: Long = 0L

    private val scriptRegex = Regex("""/assets/index(?:-legacy)?[~-][A-Za-z0-9_-]+\.js""")
    private val jwtRegex = Regex("""ey[A-Za-z0-9_-]+\.ey[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")
    private val expRegex = Regex(""""exp"\s*:\s*(\d+)""")
    private val resRegex = Regex("""RESOLUTION=(\d+)x\d+""")
    private val bwRegex = Regex("""(?<![-_A-Z])BANDWIDTH=(\d+)""")
    private val mapUriRegex = Regex("""#EXT-X-MAP:URI="([^"]+)"""")
    private val parenRegex = Regex("""\s*[\[(][^)\]]*[\])]""")
    private val nonAlnumRegex = Regex("""[^\p{L}\p{N}\s]""")

    private val compilationMarkers = listOf(
        "playlist", "set list", "essentials", "dj mix", "mixed",
        "apple music", "today's hits", "session",
    )

    private fun extractCatalogAlbumId(albumId: String?): String? {
        if (albumId.isNullOrBlank()) return null
        if (albumId.startsWith("am_art_rec_") || albumId.startsWith("am_artist_")) return null
        val validPrefix = albumId.all(Char::isDigit) ||
            albumId.startsWith("am_album_") ||
            albumId.startsWith("am_chart_album_") ||
            albumId.startsWith("am_rec_")
        if (!validPrefix) return null
        return Regex("(\\d{5,})$").find(albumId)?.groupValues?.getOrNull(1)
    }

    fun peekCached(
        title: String,
        artist: String,
        album: String? = null,
        albumId: String? = null,
    ): MotionPosterResult? {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank()) return null
        val numericAlbumId = extractCatalogAlbumId(albumId)
        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}|${album?.trim().orEmpty().lowercase(Locale.ROOT)}|${numericAlbumId.orEmpty()}"
        return cache[key]?.takeIf { it.hasAny }
    }

    suspend fun resolve(
        title: String,
        artist: String,
        album: String? = null,
        albumId: String? = null,
    ): MotionPosterResult? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank()) return@withContext null

        val numericAlbumId = extractCatalogAlbumId(albumId)
        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}|${album?.trim().orEmpty().lowercase(Locale.ROOT)}|${numericAlbumId.orEmpty()}"
        cache[key]?.let { return@withContext it.takeIf { r -> r.hasAny } }

        val resolved = runCatching {
            if (!numericAlbumId.isNullOrBlank()) {
                val exact = fetchMotionPosterByExactAlbumId(numericAlbumId)
                // If exact album exists in Apple Music catalog, honor its exact edition result (never swap to another edition!)
                if (exact.first) return@runCatching exact.second
            }
            fetchMotionPoster(cleanTitle, cleanArtist, album?.trim())
        }.getOrNull() ?: MotionPosterResult()

        cache[key] = resolved
        if (resolved.hasAny) persistDiskCacheAsync()
        resolved.takeIf { it.hasAny }
    }

    /**
     * Returns Pair(albumFoundInCatalog, MotionPosterResult?) so if the exact album edition exists
     * in Apple Music but has NO editorialVideo, we keep that edition's real artwork instead of
     * falling back to a different edition's motion poster (e.g. Track by Track vs Standard).
     */
    private fun fetchMotionPosterByExactAlbumId(numericAlbumId: String): Pair<Boolean, MotionPosterResult?> {
        val bearer = getWebPlayerToken() ?: return false to null
        val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
            .takeIf { it.length == 2 } ?: "us"
        val albumUrl = "$AMP_BASE/$storefront/albums/$numericAlbumId".toHttpUrl().newBuilder()
            .addQueryParameter("extend", "editorialVideo")
            .build()
            .toString()
        val body = ampGet(albumUrl, bearer) ?: return false to null
        val albumObj = runCatching { JSONObject(body).optJSONArray("data")?.optJSONObject(0) }.getOrNull()
            ?: return false to null
        val attrs = albumObj.optJSONObject("attributes") ?: return false to null
        val albumName = attrs.optString("name", "")
        if (isCompilation(albumName)) return true to null
        val canonicalArt = formatArtworkUrl(attrs.optJSONObject("artwork")?.optString("url", ""))
        val video = attrs.optJSONObject("editorialVideo") ?: return true to null
        return true to extractMotionResult(video, canonicalArt)
    }

    /**
     * Resolves the canonical Apple Music catalog song ID (e.g. for PaxSenix Apple Music TTML lyrics).
     */
    suspend fun findAppleSongId(
        title: String,
        artist: String,
        album: String? = null,
    ): String? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank()) return@withContext null

        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}"
        songIdCache[key]?.let { return@withContext it.ifBlank { null } }

        val found = runCatching {
            val bearer = getWebPlayerToken() ?: return@runCatching null
            val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
                .takeIf { it.length == 2 } ?: "us"
            val term = buildString {
                if (cleanArtist.isNotBlank() && !cleanTitle.contains(cleanArtist, ignoreCase = true)) {
                    append(cleanArtist).append(' ')
                }
                append(cleanTitle)
            }.trim()
            val searchUrl = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", term)
                .addQueryParameter("types", "songs")
                .addQueryParameter("limit", "10")
                .addQueryParameter("l", "en-US")
                .build()
                .toString()
            val body = ampGet(searchUrl, bearer) ?: return@runCatching null
            val hits = JSONObject(body)
                .optJSONObject("results")
                ?.optJSONObject("songs")
                ?.optJSONArray("data") ?: return@runCatching null

            val ranked = mutableListOf<Pair<Int, String>>()
            for (i in 0 until hits.length()) {
                val song = hits.optJSONObject(i) ?: continue
                val id = song.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                val sc = scoreHit(song, cleanTitle, cleanArtist, album?.trim()) ?: continue
                if (sc >= 10) ranked.add(sc to id)
            }
            ranked.maxByOrNull { it.first }?.second
        }.getOrNull().orEmpty()

        songIdCache[key] = found
        found.ifBlank { null }
    }


    /**
     * Fetches the real Apple Music editorial artist portrait (1000x1000bb.jpg) via amp-api
     * using the cached anonymous web player JWT. Falls back cleanly to null on any error.
     */
    suspend fun fetchArtistPortrait(
        artistId: String? = null,
        artistName: String = "",
    ): String? = withContext(Dispatchers.IO) {
        val numericId = artistId?.removePrefix("am_artist_")?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
        val key = numericId ?: artistName.trim().lowercase(Locale.ROOT)
        if (key.isBlank()) return@withContext null
        artistPortraitCache[key]?.let { return@withContext it.ifBlank { null } }

        val resolved = runCatching {
            val bearer = getWebPlayerToken() ?: return@runCatching null
            val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
                .takeIf { it.length == 2 } ?: "us"
            val rawUrl = if (numericId != null) {
                val url = "$AMP_BASE/$storefront/artists/$numericId"
                val body = ampGet(url, bearer) ?: return@runCatching null
                JSONObject(body)
                    .optJSONArray("data")
                    ?.optJSONObject(0)
                    ?.optJSONObject("attributes")
                    ?.optJSONObject("artwork")
                    ?.optString("url", "")
            } else {
                val url = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
                    .addQueryParameter("term", artistName.trim())
                    .addQueryParameter("types", "artists")
                    .addQueryParameter("limit", "3")
                    .build()
                    .toString()
                val body = ampGet(url, bearer) ?: return@runCatching null
                JSONObject(body)
                    .optJSONObject("results")
                    ?.optJSONObject("artists")
                    ?.optJSONArray("data")
                    ?.optJSONObject(0)
                    ?.optJSONObject("attributes")
                    ?.optJSONObject("artwork")
                    ?.optString("url", "")
            }
            rawUrl?.takeIf { it.isNotBlank() }
                ?.replace("{w}", "1000")
                ?.replace("{h}", "1000")
                ?.replace("{f}", "jpg")
        }.getOrNull().orEmpty()

        artistPortraitCache[key] = resolved
        resolved.ifBlank { null }
    }

    /**
     * Fetches looping Apple Music editorial motion video for an artist page via amp-api
     * (`artists/{id}?extend=editorialVideo`) and flattens Apple's HLS playlist into a direct H.264 MP4 URL.
     */
    suspend fun fetchArtistMotionVideo(
        artistId: String? = null,
        artistName: String = "",
    ): String? = withContext(Dispatchers.IO) {
        val numericId = artistId?.let { Regex("(\\d{5,})$").find(it)?.groupValues?.getOrNull(1) }
        val key = numericId ?: artistName.trim().lowercase(Locale.ROOT)
        if (key.isBlank()) return@withContext null
        artistMotionVideoCache[key]?.let { return@withContext it.ifBlank { null } }

        val resolved = runCatching {
            val bearer = getWebPlayerToken() ?: return@runCatching null
            val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
                .takeIf { it.length == 2 } ?: "us"
            val artistObj: JSONObject? = if (numericId != null) {
                val url = "$AMP_BASE/$storefront/artists/$numericId".toHttpUrl().newBuilder()
                    .addQueryParameter("extend", "editorialVideo")
                    .build()
                    .toString()
                val body = ampGet(url, bearer) ?: return@runCatching null
                JSONObject(body).optJSONArray("data")?.optJSONObject(0)
            } else {
                val url = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
                    .addQueryParameter("term", artistName.trim())
                    .addQueryParameter("types", "artists")
                    .addQueryParameter("limit", "3")
                    .addQueryParameter("extend", "editorialVideo")
                    .build()
                    .toString()
                val body = ampGet(url, bearer) ?: return@runCatching null
                val hit = JSONObject(body)
                    .optJSONObject("results")
                    ?.optJSONObject("artists")
                    ?.optJSONArray("data")
                    ?.optJSONObject(0)
                val hitId = hit?.optString("id", "")?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                val inlineVid = hit?.optJSONObject("attributes")?.optJSONObject("editorialVideo")
                if (inlineVid != null) {
                    hit
                } else if (hitId != null) {
                    val detailUrl = "$AMP_BASE/$storefront/artists/$hitId".toHttpUrl().newBuilder()
                        .addQueryParameter("extend", "editorialVideo")
                        .build()
                        .toString()
                    val detailBody = ampGet(detailUrl, bearer) ?: return@runCatching null
                    JSONObject(detailBody).optJSONArray("data")?.optJSONObject(0)
                } else {
                    null
                }
            }
            val editorialVideo = artistObj?.optJSONObject("attributes")?.optJSONObject("editorialVideo")
                ?: return@runCatching null

            fun link(k: String): String? {
                val asset = editorialVideo.optJSONObject(k) ?: return null
                return listOf("video", "videoUrl", "hlsUrl", "url")
                    .firstNotNullOfOrNull { field -> asset.optString(field, "").takeIf { it.isNotBlank() } }
            }

            val preferredKeys = listOf(
                "motionDetailTall",
                "motionTallVideo3x4",
                "motionArtistSquare1x1",
                "motionDetailSquare",
                "motionSquareVideo1x1",
                "motionArtistFullscreen16x9",
                "motionArtistWide16x9",
            )
            var rawVideoUrl = preferredKeys.firstNotNullOfOrNull { link(it) }
            if (rawVideoUrl == null) {
                val itKeys = editorialVideo.keys()
                while (itKeys.hasNext() && rawVideoUrl == null) {
                    rawVideoUrl = link(itKeys.next())
                }
            }
            rawVideoUrl?.let { flattenHlsToMp4(it) }
        }.getOrNull().orEmpty()

        artistMotionVideoCache[key] = resolved
        resolved.ifBlank { null }
    }


    /**
     * Fetches full album tracklist via Apple Music amp-api (`v1/catalog/{storefront}/albums/{id}?include=tracks`).
     * If a legacy iTunes single ID returns <= 1 track (e.g. split single releases), also checks amp-api
     * album search for the canonical multi-track edition with the same title & artist.
     */
    private fun formatIsoReleaseDate(raw: String): String {
        val trimmed = raw.trim()
        val parts = trimmed.take(10).split("-")
        if (parts.size != 3) return trimmed.take(4)
        val y = parts[0]
        val m = parts[1].toIntOrNull() ?: return y
        val d = parts[2].toIntOrNull() ?: return y
        val months = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )
        val monthName = months.getOrNull(m - 1) ?: return y
        return "$d $monthName $y"
    }

    suspend fun fetchAlbumBundleFromAmp(
        albumId: String,
        albumTitle: String = "",
        artistName: String = "",
    ): AppleAlbumBundle = withContext(Dispatchers.IO) {
        val numericId = Regex("(\\d{5,})$").find(albumId)?.groupValues?.getOrNull(1)
        if (numericId.isNullOrBlank() && albumTitle.isBlank()) return@withContext AppleAlbumBundle()
        runCatching {
            val bearer = getWebPlayerToken() ?: return@runCatching AppleAlbumBundle()
            val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
                .takeIf { it.length == 2 } ?: "us"

            fun parseAmpBundle(albumObj: JSONObject?): AppleAlbumBundle {
                if (albumObj == null) return AppleAlbumBundle()
                val attrs = albumObj.optJSONObject("attributes")
                val fallbackAlbum = attrs?.optString("name", "").orEmpty().ifBlank { albumTitle }
                val canonicalArt = attrs?.optJSONObject("artwork")?.optString("url", "")
                    ?.takeIf { it.isNotBlank() }
                    ?.replace("{w}", "1000")?.replace("{h}", "1000")?.replace("{f}", "jpg")
                val genresArr = attrs?.optJSONArray("genreNames")
                val genre = (0 until (genresArr?.length() ?: 0))
                    .mapNotNull { idx -> genresArr?.optString(idx)?.takeIf { it.isNotBlank() && !it.equals("Music", ignoreCase = true) } }
                    .firstOrNull()
                    ?: genresArr?.optString(0)?.takeIf { it.isNotBlank() }
                val relDateRaw = attrs?.optString("releaseDate", "").orEmpty()
                val relDateFormatted = relDateRaw.takeIf { it.isNotBlank() }?.let(::formatIsoReleaseDate)
                val copyright = attrs?.optString("copyright", "")?.takeIf { it.isNotBlank() }
                    ?: attrs?.optString("recordLabel", "")?.takeIf { it.isNotBlank() }
                val albumExplicit = attrs?.optString("contentRating", "").equals("explicit", ignoreCase = true)
                val editorialRaw = attrs?.optJSONObject("editorialNotes")?.let { en ->
                    en.optString("standard", "").ifBlank { en.optString("short", "") }
                }.orEmpty()
                val editorialClean = if (editorialRaw.isBlank()) null else {
                    editorialRaw
                        .replace(Regex("(?i)<br\\s*/?>"), "\n")
                        .replace(Regex("(?i)</p>"), "\n\n")
                        .replace(Regex("<[^>]+>"), "")
                        .replace("&amp;", "&")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace("&apos;", "'")
                        .replace("&nbsp;", " ")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&mdash;", "—")
                        .replace("&ndash;", "–")
                        .replace("&rsquo;", "’")
                        .replace("&lsquo;", "‘")
                        .replace("&rdquo;", "”")
                        .replace("&ldquo;", "“")
                        .replace(Regex("\\n{3,}"), "\n\n")
                        .trim()
                        .takeIf { it.isNotBlank() }
                }

                val tracksArr = albumObj.optJSONObject("relationships")
                    ?.optJSONObject("tracks")
                    ?.optJSONArray("data")
                val tracks = if (tracksArr == null) emptyList() else (0 until tracksArr.length()).mapNotNull { i ->
                    val t = tracksArr.optJSONObject(i) ?: return@mapNotNull null
                    val tid = t.optString("id", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val ta = t.optJSONObject("attributes") ?: return@mapNotNull null
                    val name = ta.optString("name", "").ifBlank { return@mapNotNull null }
                    val artist = ta.optString("artistName", "").ifBlank { artistName.ifBlank { "Unknown Artist" } }
                    val alb = ta.optString("albumName", "").ifBlank { fallbackAlbum }
                    val dur = ta.optLong("durationInMillis", 210_000L).coerceAtLeast(15_000L)
                    val art = ta.optJSONObject("artwork")?.optString("url", "")
                        ?.takeIf { it.isNotBlank() }
                        ?.replace("{w}", "1000")?.replace("{h}", "1000")?.replace("{f}", "jpg")
                        ?: canonicalArt.orEmpty()
                    val isExp = ta.optString("contentRating", "").equals("explicit", ignoreCase = true)
                    val discNum = ta.optInt("discNumber", 1).coerceAtLeast(1)
                    AppleAlbumTrack(
                        id = tid,
                        title = name,
                        artist = artist,
                        album = alb,
                        durationMs = dur,
                        artworkUrl = art,
                        isExplicit = isExp,
                        discNumber = discNum,
                    )
                }
                return AppleAlbumBundle(
                    tracks = tracks,
                    canonicalArtworkUrl = canonicalArt,
                    genre = genre,
                    releaseDateLabel = relDateFormatted,
                    copyright = copyright,
                    editorialNotes = editorialClean,
                    isExplicit = albumExplicit,
                )
            }

            var best = if (!numericId.isNullOrBlank()) {
                val url = "$AMP_BASE/$storefront/albums/$numericId".toHttpUrl().newBuilder()
                    .addQueryParameter("include", "tracks")
                    .build()
                    .toString()
                val body = ampGet(url, bearer)
                val albumObj = body?.let { JSONObject(it).optJSONArray("data")?.optJSONObject(0) }
                parseAmpBundle(albumObj)
            } else {
                AppleAlbumBundle()
            }

            if (best.tracks.size <= 1 && albumTitle.isNotBlank()) {
                val wantAlbumNorm = normalize(albumTitle.replace(" - Single", "", ignoreCase = true))
                val wantArtistNorm = normalize(artistName)
                val searchUrl = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
                    .addQueryParameter("term", "$artistName $albumTitle".trim())
                    .addQueryParameter("types", "albums")
                    .addQueryParameter("limit", "6")
                    .build()
                    .toString()
                val sBody = ampGet(searchUrl, bearer)
                val hits = sBody?.let {
                    JSONObject(it).optJSONObject("results")?.optJSONObject("albums")?.optJSONArray("data")
                }
                if (hits != null) {
                    for (i in 0 until hits.length()) {
                        val hit = hits.optJSONObject(i) ?: continue
                        val ha = hit.optJSONObject("attributes") ?: continue
                        val hName = ha.optString("name", "")
                        val hArtist = ha.optString("artistName", "")
                        val hCount = ha.optInt("trackCount", 0)
                        val hId = hit.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                        if (hCount <= best.tracks.size) continue
                        val gotAlbumNorm = normalize(hName.replace(" - Single", "", ignoreCase = true))
                        val gotArtistNorm = normalize(hArtist)
                        val titleMatches = gotAlbumNorm == wantAlbumNorm
                        val artistMatches = wantArtistNorm.isBlank() ||
                            gotArtistNorm.contains(wantArtistNorm.split(" ").first()) ||
                            wantArtistNorm.contains(gotArtistNorm.split(" ").first())
                        if (titleMatches && artistMatches) {
                            val dUrl = "$AMP_BASE/$storefront/albums/$hId".toHttpUrl().newBuilder()
                                .addQueryParameter("include", "tracks")
                                .build()
                                .toString()
                            val dBody = ampGet(dUrl, bearer)
                            val dObj = dBody?.let { JSONObject(it).optJSONArray("data")?.optJSONObject(0) }
                            val upgraded = parseAmpBundle(dObj)
                            if (upgraded.tracks.size > best.tracks.size) {
                                best = upgraded
                                break
                            }
                        }
                    }
                }
            }
            best
        }.getOrElse { AppleAlbumBundle() }
    }

    suspend fun fetchAlbumTracksFromAmp(
        albumId: String,
        albumTitle: String = "",
        artistName: String = "",
    ): List<AppleAlbumTrack> = fetchAlbumBundleFromAmp(albumId, albumTitle, artistName).tracks

    private fun fetchMotionPoster(
        title: String,
        artist: String,
        album: String?,
    ): MotionPosterResult? {
        val bearer = getWebPlayerToken() ?: return null
        val storefront = Locale.getDefault().country.lowercase(Locale.ROOT)
            .takeIf { it.length == 2 } ?: "us"

        val cleanAlbumForSearch = album?.takeIf {
            !title.contains(it, ignoreCase = true) &&
                !it.equals("Single", ignoreCase = true) &&
                normalize(it).length >= 2
        }
        val term = buildString {
            if (artist.isNotBlank() && !title.contains(artist, ignoreCase = true)) {
                append(artist).append(' ')
            }
            append(title)
            if (!cleanAlbumForSearch.isNullOrBlank()) {
                append(' ').append(cleanAlbumForSearch)
            }
        }.trim()

        val searchUrl = "$AMP_BASE/$storefront/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", term)
            .addQueryParameter("types", "songs")
            .addQueryParameter("limit", "8")
            .addQueryParameter("extend", "editorialVideo")
            .addQueryParameter("include", "albums")
            .build()
            .toString()

        val body = ampGet(searchUrl, bearer) ?: return null
        val hits = runCatching {
            JSONObject(body)
                .optJSONObject("results")
                ?.optJSONObject("songs")
                ?.optJSONArray("data")
        }.getOrNull() ?: return null

        val ranked = mutableListOf<Pair<Int, JSONObject>>()
        for (i in 0 until hits.length()) {
            val song = hits.optJSONObject(i) ?: continue
            val sc = scoreHit(song, title, artist, album) ?: continue
            if (sc >= 10) ranked.add(sc to song)
        }
        ranked.sortByDescending { it.first }

        for ((_, song) in ranked) {
            val attrs = song.optJSONObject("attributes") ?: continue
            val inlineArt = formatArtworkUrl(attrs.optJSONObject("artwork")?.optString("url", ""))
            val inlineVideo = attrs.optJSONObject("editorialVideo")
            if (inlineVideo != null) {
                extractMotionResult(inlineVideo, inlineArt)?.let { return it }
            }

            val albumId = extractAlbumId(song) ?: continue
            val albumUrl = "$AMP_BASE/$storefront/albums/$albumId".toHttpUrl().newBuilder()
                .addQueryParameter("extend", "editorialVideo")
                .build()
                .toString()
            val albumBody = ampGet(albumUrl, bearer) ?: continue
            val albumObj = runCatching {
                JSONObject(albumBody).optJSONArray("data")?.optJSONObject(0)
            }.getOrNull() ?: continue
            val albumAttrs = albumObj.optJSONObject("attributes") ?: continue
            val albumName = albumAttrs.optString("name", "")
            if (isCompilation(albumName)) continue
            val albumArt = formatArtworkUrl(albumAttrs.optJSONObject("artwork")?.optString("url", ""))
            val albumVideo = albumAttrs.optJSONObject("editorialVideo") ?: continue
            extractMotionResult(albumVideo, albumArt)?.let {
                Log.d(TAG, "Resolved Apple Music motion poster for '$title' (album=$albumName)")
                return it
            }
        }
        return null
    }

    private fun formatArtworkUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.replace("{w}", "1000").replace("{h}", "1000").replace("{f}", "jpg")
    }

    private fun extractMotionResult(video: JSONObject, canonicalArtworkUrl: String? = null): MotionPosterResult? {
        fun link(key: String): String? {
            val asset = video.optJSONObject(key) ?: return null
            return listOf("video", "videoUrl", "hlsUrl", "url")
                .firstNotNullOfOrNull { k -> asset.optString(k, "").takeIf { it.isNotBlank() } }
        }

        fun previewUrl(key: String, isTall: Boolean): String? {
            val raw = video.optJSONObject(key)?.optJSONObject("previewFrame")?.optString("url", "")
                ?.takeIf { it.isNotBlank() } ?: return null
            val w = if (isTall) "750" else "600"
            val h = if (isTall) "1000" else "600"
            return raw.replace("{w}", w).replace("{h}", h).replace("{f}", "jpg")
        }

        val tallRaw = link("motionDetailTall") ?: link("motionTallVideo3x4")
        val squareRaw = link("motionDetailSquare") ?: link("motionSquareVideo1x1") ?: link("motionDetailRaw")
        val tallMp4 = tallRaw?.let { flattenHlsToMp4(it) }
        val squareMp4 = squareRaw?.let { flattenHlsToMp4(it) }
        if (tallMp4 == null && squareMp4 == null) return null
        val preview = previewUrl("motionDetailTall", isTall = true)
            ?: previewUrl("motionTallVideo3x4", isTall = true)
            ?: previewUrl("motionDetailSquare", isTall = false)
            ?: previewUrl("motionSquareVideo1x1", isTall = false)
        return MotionPosterResult(tallMp4Url = tallMp4, squareMp4Url = squareMp4, previewFrameUrl = preview, canonicalArtworkUrl = canonicalArtworkUrl ?: preview)
    }

    private fun flattenHlsToMp4(url: String): String? {
        val clean = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        if (!clean.endsWith(".m3u8")) return url
        return runCatching {
            val master = plainGet(url) ?: return url
            val variantUrl = pickH264Variant(master, url) ?: return url
            val media = plainGet(variantUrl) ?: return variantUrl
            extractSingleMp4(media, variantUrl) ?: variantUrl
        }.getOrElse { url }
    }

    private fun pickH264Variant(master: String, masterUrl: String): String? {
        val lines = master.lines().map { it.trim() }
        val variants = mutableListOf<Triple<String, Int, Long>>()
        for (i in lines.indices) {
            val info = lines[i]
            if (!info.startsWith("#EXT-X-STREAM-INF:")) continue
            val uri = lines.getOrNull(i + 1)?.takeIf { it.isNotEmpty() && !it.startsWith("#") } ?: continue
            if (!info.contains("avc1")) continue
            val width = resRegex.find(info)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
            val bw = bwRegex.find(info)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            variants.add(Triple(resolveRelative(uri, masterUrl), width, bw))
        }
        val fits = variants.filter { it.second <= MAX_WIDTH }
        val chosen = fits.maxWithOrNull(compareBy({ it.second }, { it.third }))
            ?: variants.minByOrNull { it.second }
        return chosen?.first
    }

    private fun extractSingleMp4(media: String, mediaUrl: String): String? {
        val init = mapUriRegex.find(media)?.groupValues?.getOrNull(1) ?: return null
        val segments = media.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .distinct()
        if (segments.isEmpty() || segments.any { it != init }) return null
        return resolveRelative(init, mediaUrl)
    }

    private fun resolveRelative(uri: String, base: String): String =
        if (uri.startsWith("http://") || uri.startsWith("https://")) uri
        else base.substringBefore('?').substringBeforeLast('/') + "/" + uri

    private fun scoreHit(song: JSONObject, title: String, artist: String, album: String?): Int? {
        val attrs = song.optJSONObject("attributes") ?: return null
        val hitName = attrs.optString("name", "")
        val hitArtist = attrs.optString("artistName", "")
        val hitAlbum = attrs.optString("albumName", "")
        if (isCompilation(hitName) || isCompilation(hitAlbum)) return null

        val wantArtist = normalize(artist)
        val gotArtist = normalize(hitArtist)
        if (wantArtist.isNotBlank() && gotArtist.isNotBlank()) {
            val primaryWant = wantArtist.split(" ", ",", "&").firstOrNull { it.length >= 3 } ?: wantArtist
            if (!gotArtist.contains(primaryWant) && !wantArtist.contains(gotArtist)) return null
        }

        var score = 10
        val wantTitle = normalize(title)
        val gotTitle = normalize(hitName)
        score += when {
            gotTitle == wantTitle -> 15
            gotTitle.contains(wantTitle) || wantTitle.contains(gotTitle) -> 8
            else -> -12
        }

        if (!album.isNullOrBlank() && hitAlbum.isNotBlank()) {
            val wantLower = album.lowercase(Locale.ROOT)
            val gotLower = hitAlbum.lowercase(Locale.ROOT)
            val strictMarkers = listOf(
                "track by track", "anthology", "til dawn", "acoustic",
                "piano", "live", "instrumental", "remix", "commentary", "taylor's version",
            )
            for (marker in strictMarkers) {
                val wantHas = wantLower.contains(marker)
                val gotHas = gotLower.contains(marker)
                if (wantHas != gotHas) return null
            }
            val softMarkers = listOf("deluxe", "expanded", "special", "encore", "platinum")
            for (marker in softMarkers) {
                if (wantLower.contains(marker) != gotLower.contains(marker)) score -= 3
            }
            val wa = normalize(album)
            val ga = normalize(hitAlbum)
            if (wa.isNotBlank() && ga.isNotBlank()) {
                if (ga == wa) score += 15 else if (ga.contains(wa) || wa.contains(ga)) score += 7
            }
        }
        return score
    }

    private fun extractAlbumId(song: JSONObject): String? {
        val relId = song.optJSONObject("relationships")
            ?.optJSONObject("albums")
            ?.optJSONArray("data")
            ?.optJSONObject(0)
            ?.optString("id", "")
            ?.takeIf { it.isNotBlank() && !it.startsWith("pl.") }
        if (relId != null) return relId

        val webUrl = song.optJSONObject("attributes")?.optString("url", "").orEmpty()
        return webUrl.substringAfter("/album/", "")
            .substringBefore("?")
            .substringAfterLast("/")
            .takeIf { it.isNotBlank() && it.all(Char::isDigit) }
    }

    private fun getWebPlayerToken(): String? = synchronized(tokenLock) {
        val now = System.currentTimeMillis()
        cachedToken?.let { if (now < tokenExpiresAtMs - 60_000L) return@synchronized it }
        if (now < retryTokenAfterMs) return@synchronized null

        val html = plainGet(WEB_PLAYER) ?: run {
            retryTokenAfterMs = now + TOKEN_RETRY_MS
            return@synchronized null
        }
        val scripts = scriptRegex.findAll(html).map { it.value }.distinct().toList()
        for (path in scripts) {
            val js = plainGet("https://music.apple.com$path") ?: continue
            val candidates = jwtRegex.findAll(js)
                .map { it.value }
                .distinct()
                .filter { it !in rejectedTokens }
                .mapNotNull { jwt -> jwtExpiryMs(jwt)?.let { jwt to it } }
                .filter { it.second > now }
                .toList()
            if (candidates.isEmpty()) continue

            val (jwt, expMs) = candidates.firstOrNull { isWebPlayerJwt(it.first) } ?: candidates.first()
            cachedToken = jwt
            tokenExpiresAtMs = expMs
            Log.d(TAG, "Scraped Apple Music web player token cleanly")
            return@synchronized jwt
        }
        retryTokenAfterMs = now + TOKEN_RETRY_MS
        null
    }

    private fun isWebPlayerJwt(jwt: String): Boolean = runCatching {
        val parts = jwt.split(".")
        val header = decodeB64Url(parts[0])
        val payload = decodeB64Url(parts[1])
        header.contains("WebPlayKid") || payload.contains("AMPWebPlay")
    }.getOrDefault(false)

    private fun jwtExpiryMs(jwt: String): Long? = runCatching {
        val payload = decodeB64Url(jwt.split(".")[1])
        expRegex.find(payload)?.groupValues?.getOrNull(1)?.toLongOrNull()?.times(1000L)
    }.getOrNull()

    private fun decodeB64Url(part: String): String =
        String(Base64.getUrlDecoder().decode(part), Charsets.UTF_8)

    private fun plainGet(url: String): String? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }.getOrNull()

    private fun ampGet(url: String, bearer: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Authorization", "Bearer $bearer")
            .header("Origin", "https://music.apple.com")
            .header("Referer", "https://music.apple.com/")
            .build()
        client.newCall(req).execute().use { resp ->
            when {
                resp.isSuccessful -> resp.body?.string()
                resp.code == 401 -> {
                    synchronized(tokenLock) {
                        rejectedTokens += bearer
                        if (cachedToken == bearer) {
                            cachedToken = null
                            tokenExpiresAtMs = 0L
                        }
                    }
                    null
                }
                else -> null
            }
        }
    }.getOrNull()

    private fun isCompilation(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return compilationMarkers.any { lower.contains(it) }
    }

    private fun normalize(text: String): String =
        nonAlnumRegex.replace(parenRegex.replace(text, " "), " ")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()
}
