package com.classical.clone.data.remote

import com.classical.clone.data.db.CachedAppleArtEntity
import com.classical.clone.data.db.ClassicalDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppleMusicMatch(
    val artworkUrl: String?,
    val canonicalTitle: String?,
    val canonicalArtist: String?,
    val albumName: String?,
    val previewUrl: String?,
)

data class AppleChartSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val artworkUrl: String?,
)

data class AppleChartAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val releaseYear: Int,
    val artworkUrl: String?,
)

data class AppleAlbumTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val isExplicit: Boolean = false,
    val discNumber: Int = 1,
)

/**
 * Ported from Laya's ItunesPreviews.kt & AppleArtistArtRepository.kt (GPL-3.0).
 * Provides live Apple Music Top Charts (Songs + Albums), full album tracklists,
 * and strict verified 1000x1000 artwork enrichment backed by Room cache.
 */

data class AppleArtistSummary(
    val id: String,
    val name: String,
    val genre: String,
    val artworkUrl: String?,
)

data class AppleAlbumSummary(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String,
    val year: Int,
    val artworkUrl: String?,
    val trackCount: Int,
)

data class AppleCatalogSearchResult(
    val artists: List<AppleArtistSummary> = emptyList(),
    val albums: List<AppleAlbumSummary> = emptyList(),
    val suggestions: List<String> = emptyList(),
)

data class AppleArtistDetailResult(
    val artistId: String,
    val name: String,
    val genre: String,
    val artworkUrl: String?,
    val topSongs: List<AppleAlbumTrack> = emptyList(),
    val albums: List<AppleAlbumSummary> = emptyList(),
)

class AppleMusicMetadataClient(private val dao: ClassicalDao) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun storefront(): String = Locale.getDefault().country.lowercase(Locale.ROOT).ifBlank { "us" }

    private fun upgradeArtwork(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.replace(Regex("\\d+x\\d+bb"), "1000x1000bb")
    }

    suspend fun fetchTopSongs(limit: Int = 25): List<AppleChartSong> = withContext(Dispatchers.IO) {
        val cc = storefront()
        fetchRssSongs(cc, limit).ifEmpty { if (cc != "us") fetchRssSongs("us", limit) else emptyList() }
    }

    private fun fetchRssSongs(country: String, limit: Int): List<AppleChartSong> = runCatching {
        val url = "https://rss.applemarketingtools.com/api/v2/$country/music/most-played/$limit/songs.json"
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("feed")
                ?.optJSONArray("results") ?: return@use emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id", "").ifBlank { return@mapNotNull null }
                val name = obj.optString("name", "").ifBlank { return@mapNotNull null }
                val artist = obj.optString("artistName", "").ifBlank { "Unknown Artist" }
                val genres = obj.optJSONArray("genres")
                val genre = genres?.optJSONObject(0)?.optString("name", "").orEmpty().ifBlank { "Music" }
                AppleChartSong(
                    id = id,
                    title = name,
                    artist = artist,
                    album = name,
                    genre = genre,
                    artworkUrl = upgradeArtwork(obj.optString("artworkUrl100", "")),
                )
            }
        }
    }.getOrElse { emptyList() }

    suspend fun fetchTopAlbums(limit: Int = 20): List<AppleChartAlbum> = withContext(Dispatchers.IO) {
        val cc = storefront()
        fetchRssAlbums(cc, limit).ifEmpty { if (cc != "us") fetchRssAlbums("us", limit) else emptyList() }
    }

    private fun fetchRssAlbums(country: String, limit: Int): List<AppleChartAlbum> = runCatching {
        val url = "https://rss.applemarketingtools.com/api/v2/$country/music/most-played/$limit/albums.json"
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val arr = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("feed")
                ?.optJSONArray("results") ?: return@use emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id", "").ifBlank { return@mapNotNull null }
                val name = obj.optString("name", "").ifBlank { return@mapNotNull null }
                val artist = obj.optString("artistName", "").ifBlank { "Unknown Artist" }
                val genres = obj.optJSONArray("genres")
                val genre = genres?.optJSONObject(0)?.optString("name", "").orEmpty().ifBlank { "Music" }
                val year = obj.optString("releaseDate", "").take(4).toIntOrNull() ?: 2026
                AppleChartAlbum(
                    id = id,
                    title = name,
                    artist = artist,
                    genre = genre,
                    releaseYear = year,
                    artworkUrl = upgradeArtwork(obj.optString("artworkUrl100", "")),
                )
            }
        }
    }.getOrElse { emptyList() }

    suspend fun fetchAlbumTracks(
        albumId: String,
        albumTitle: String = "",
        artistName: String = "",
    ): List<AppleAlbumTrack> = withContext(Dispatchers.IO) {
        if (albumId.isBlank()) return@withContext emptyList()
        val ampTracks = runCatching {
            AppleMotionPosterClient.fetchAlbumTracksFromAmp(albumId, albumTitle, artistName)
        }.getOrElse { emptyList() }
        if (ampTracks.isNotEmpty()) return@withContext ampTracks
        runCatching {
            val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                .addQueryParameter("id", albumId)
                .addQueryParameter("entity", "song")
                .addQueryParameter("limit", "200")
                .addQueryParameter("country", Locale.getDefault().country.ifBlank { "US" })
                .build()
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    if (obj.optString("wrapperType") != "track") return@mapNotNull null
                    val tid = obj.optLong("trackId", 0L).takeIf { it > 0L }?.toString() ?: return@mapNotNull null
                    val name = obj.optString("trackName", "").ifBlank { return@mapNotNull null }
                    val artist = obj.optString("artistName", "").ifBlank { "Unknown Artist" }
                    val album = obj.optString("collectionName", "").ifBlank { name }
                    val dur = obj.optLong("trackTimeMillis", 210_000L).coerceAtLeast(15_000L)
                    AppleAlbumTrack(
                        id = tid,
                        title = name,
                        artist = artist,
                        album = album,
                        durationMs = dur,
                        artworkUrl = upgradeArtwork(obj.optString("artworkUrl100", "")),
                        isExplicit = obj.optString("trackExplicitness", "").equals("explicit", ignoreCase = true),
                        discNumber = obj.optInt("discNumber", 1).coerceAtLeast(1),
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    /**
     * Strictly verifies both title AND artist before enriching metadata so Apple Music
     * NEVER overwrites a song with an unrelated search hit.
     */
    suspend fun enrich(title: String, artist: String): AppleMusicMatch? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist)
        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}"
        if (cleanTitle.isBlank()) return@withContext null

        dao.getCachedAppleArt(key)?.let { cached ->
            if (isReasonableMatch(cleanTitle, cleanArtist, cached.canonicalTitle.orEmpty(), cached.canonicalArtist.orEmpty())) {
                return@withContext AppleMusicMatch(
                    artworkUrl = cached.artworkUrl,
                    canonicalTitle = cached.canonicalTitle,
                    canonicalArtist = cached.canonicalArtist,
                    albumName = cached.albumName,
                    previewUrl = cached.previewUrl,
                )
            }
        }

        val fetched = runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", "$cleanTitle $cleanArtist".trim())
                .addQueryParameter("entity", "song")
                .addQueryParameter("limit", "6")
                .addQueryParameter("country", Locale.getDefault().country.ifBlank { "US" })
                .build()
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                var hit: JSONObject? = null
                var bestScore = Int.MIN_VALUE
                val variantMarkers = listOf("encore", "deluxe", "commentary", "karaoke", "tribute", "remix", "acoustic", "live", "single", "sped up", "slowed")
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val tName = item.optString("trackName", "")
                    val aName = item.optString("artistName", "")
                    if (!isReasonableMatch(cleanTitle, cleanArtist, tName, aName)) continue
                    val cName = item.optString("collectionName", "").lowercase(Locale.ROOT)
                    var score = 100 - i
                    if (variantMarkers.any { cName.contains(it) }) score -= 35
                    if (item.optInt("trackCount", 0) >= 6) score += 15
                    if (score > bestScore) {
                        bestScore = score
                        hit = item
                    }
                }
                // Strict: never fall back to an unrelated results[0] hit!
                val chosen = hit ?: return@use null
                val art1000 = upgradeArtwork(chosen.optString("artworkUrl100", ""))
                AppleMusicMatch(
                    artworkUrl = art1000,
                    canonicalTitle = chosen.optString("trackName", "").takeIf { it.isNotBlank() },
                    canonicalArtist = chosen.optString("artistName", "").takeIf { it.isNotBlank() },
                    albumName = chosen.optString("collectionName", "").takeIf { it.isNotBlank() },
                    previewUrl = chosen.optString("previewUrl", "").takeIf { it.startsWith("https://") },
                )
            }
        }.getOrNull()

        if (fetched != null) {
            dao.putCachedAppleArt(
                CachedAppleArtEntity(
                    lookupKey = key,
                    artworkUrl = fetched.artworkUrl,
                    canonicalTitle = fetched.canonicalTitle,
                    canonicalArtist = fetched.canonicalArtist,
                    albumName = fetched.albumName,
                    previewUrl = fetched.previewUrl,
                ),
            )
        }
        fetched
    }

    private fun cleanQuery(raw: String): String {
        return raw
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s&]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isReasonableMatch(qTitle: String, qArtist: String, candTitle: String, candArtist: String): Boolean {
        val qt = cleanQuery(qTitle).lowercase(Locale.ROOT)
        val ct = cleanQuery(candTitle).lowercase(Locale.ROOT)
        val qa = cleanQuery(qArtist).lowercase(Locale.ROOT)
        val ca = cleanQuery(candArtist).lowercase(Locale.ROOT)
        if (qt.isBlank() || ct.isBlank()) return false

        val qTokens = qt.split(" ").filter { it.length >= 2 }
        val titleOk = ct == qt || ct.contains(qt) || qt.contains(ct) ||
            (qTokens.isNotEmpty() && qTokens.count { ct.contains(it) } * 100 / qTokens.size >= 70)

        val aTokens = qa.split(" ", "&").filter { it.length >= 2 }
        val artistOk = qa.isBlank() || ca == qa || ca.contains(qa) || qa.contains(ca) ||
            (aTokens.isNotEmpty() && aTokens.any { ca.contains(it) })

        return titleOk && artistOk
    }

    suspend fun searchCatalog(query: String): AppleCatalogSearchResult = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext AppleCatalogSearchResult()
        val country = Locale.getDefault().country.ifBlank { "US" }

        val artists = runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", trimmed)
                .addQueryParameter("entity", "musicArtist")
                .addQueryParameter("limit", "4")
                .addQueryParameter("country", country)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optLong("artistId", 0L).takeIf { it > 0L }?.toString() ?: return@mapNotNull null
                    val name = o.optString("artistName", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val genre = o.optString("primaryGenreName", "Artist").ifBlank { "Artist" }
                    AppleArtistSummary(id = id, name = name, genre = genre, artworkUrl = null)
                }
            }
        }.getOrElse { emptyList() }

        val albums = runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", trimmed)
                .addQueryParameter("entity", "album")
                .addQueryParameter("limit", "8")
                .addQueryParameter("country", country)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optLong("collectionId", 0L).takeIf { it > 0L }?.toString() ?: return@mapNotNull null
                    val title = o.optString("collectionName", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val artistName = o.optString("artistName", "Unknown Artist").ifBlank { "Unknown Artist" }
                    val artistId = o.optLong("artistId", 0L).takeIf { it > 0L }?.toString() ?: "name_${artistName.lowercase(Locale.ROOT).hashCode()}"
                    val year = o.optString("releaseDate", "").take(4).toIntOrNull() ?: 2024
                    val art = upgradeArtwork(o.optString("artworkUrl100", ""))
                    val count = o.optInt("trackCount", 0)
                    AppleAlbumSummary(id, title, artistName, artistId, year, art, count)
                }
            }
        }.getOrElse { emptyList() }

        // Hydrate artist avatars with real Apple Music editorial portraits first, falling back to album art
        val hydratedArtists = artists.mapIndexed { idx, artist ->
            val editorialPortrait = if (idx < 3) {
                runCatching { AppleMotionPosterClient.fetchArtistPortrait(artist.id, artist.name) }.getOrNull()
            } else null
            val fromAlbums = albums.firstOrNull {
                it.artistId == artist.id || it.artistName.equals(artist.name, ignoreCase = true)
            }?.artworkUrl
            val art = editorialPortrait ?: fromAlbums ?: if (idx < 3) {
                runCatching {
                    val lookupUrl = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                        .addQueryParameter("id", artist.id)
                        .addQueryParameter("entity", "album")
                        .addQueryParameter("limit", "1")
                        .addQueryParameter("country", country)
                        .build()
                    client.newCall(Request.Builder().url(lookupUrl).build()).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                        (0 until arr.length()).firstNotNullOfOrNull { i ->
                            val o = arr.optJSONObject(i) ?: return@firstNotNullOfOrNull null
                            if (o.optString("wrapperType") == "collection") {
                                upgradeArtwork(o.optString("artworkUrl100", ""))
                            } else null
                        }
                    }
                }.getOrNull()
            } else null
            artist.copy(artworkUrl = art)
        }

        val suggestions = buildList {
            hydratedArtists.forEach { add(it.name) }
            albums.take(4).forEach { add(it.title) }
        }
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(4)

        AppleCatalogSearchResult(
            artists = hydratedArtists,
            albums = albums,
            suggestions = suggestions,
        )
    }

    suspend fun fetchArtistDetail(artistId: String, artistName: String): AppleArtistDetailResult? = withContext(Dispatchers.IO) {
        val country = Locale.getDefault().country.ifBlank { "US" }
        val numericId = artistId.removePrefix("am_artist_").takeIf { it.isNotBlank() && it.all(Char::isDigit) }

        val resolvedId = numericId ?: runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", artistName.trim())
                .addQueryParameter("entity", "musicArtist")
                .addQueryParameter("limit", "3")
                .addQueryParameter("country", country)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                (0 until arr.length()).firstNotNullOfOrNull { i ->
                    val o = arr.optJSONObject(i) ?: return@firstNotNullOfOrNull null
                    val id = o.optLong("artistId", 0L).takeIf { it > 0L }?.toString()
                    val name = o.optString("artistName", "")
                    if (id != null && (name.equals(artistName, ignoreCase = true) || i == 0)) id else null
                }
            }
        }.getOrNull() ?: return@withContext null

        val songs = runCatching {
            val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                .addQueryParameter("id", resolvedId)
                .addQueryParameter("entity", "song")
                .addQueryParameter("limit", "20")
                .addQueryParameter("country", country)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                    if (obj.optString("wrapperType") != "track") return@mapNotNull null
                    val name = obj.optString("trackName", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val artist = obj.optString("artistName", artistName).ifBlank { artistName }
                    val album = obj.optString("collectionName", "").ifBlank { "Single" }
                    val dur = obj.optLong("trackTimeMillis", 200_000L).coerceAtLeast(30_000L)
                    AppleAlbumTrack(
                        id = obj.optLong("trackId", 0L).toString().ifBlank { "am_${resolvedId}_$i" },
                        title = name,
                        artist = artist,
                        album = album,
                        durationMs = dur,
                        artworkUrl = upgradeArtwork(obj.optString("artworkUrl100", "")),
                    )
                }
            }
        }.getOrElse { emptyList() }

        var canonicalName = artistName
        var genre = "Artist"
        val albums = runCatching {
            val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                .addQueryParameter("id", resolvedId)
                .addQueryParameter("entity", "album")
                .addQueryParameter("limit", "15")
                .addQueryParameter("country", country)
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    if (o.optString("wrapperType") == "artist") {
                        canonicalName = o.optString("artistName", canonicalName).ifBlank { canonicalName }
                        genre = o.optString("primaryGenreName", genre).ifBlank { genre }
                        return@mapNotNull null
                    }
                    if (o.optString("wrapperType") != "collection") return@mapNotNull null
                    val id = o.optLong("collectionId", 0L).takeIf { it > 0L }?.toString() ?: return@mapNotNull null
                    val title = o.optString("collectionName", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val aName = o.optString("artistName", canonicalName).ifBlank { canonicalName }
                    val year = o.optString("releaseDate", "").take(4).toIntOrNull() ?: 2024
                    val art = upgradeArtwork(o.optString("artworkUrl100", ""))
                    val count = o.optInt("trackCount", 0)
                    AppleAlbumSummary(id, title, aName, resolvedId, year, art, count)
                }
            }
        }.getOrElse { emptyList() }

        val portrait = runCatching {
            AppleMotionPosterClient.fetchArtistPortrait(resolvedId, canonicalName)
        }.getOrNull()
        val heroArt = portrait ?: albums.firstOrNull()?.artworkUrl ?: songs.firstOrNull()?.artworkUrl
        AppleArtistDetailResult(
            artistId = "am_artist_$resolvedId",
            name = canonicalName,
            genre = genre,
            artworkUrl = heroArt,
            topSongs = songs,
            albums = albums,
        )
    }

}
