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
)

/**
 * Ported from Laya's ItunesPreviews.kt & AppleArtistArtRepository.kt (GPL-3.0).
 * Provides live Apple Music Top Charts (Songs + Albums), full album tracklists,
 * and strict verified 1000x1000 artwork enrichment backed by Room cache.
 */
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

    suspend fun fetchAlbumTracks(albumId: String): List<AppleAlbumTrack> = withContext(Dispatchers.IO) {
        if (albumId.isBlank()) return@withContext emptyList()
        runCatching {
            val url = "https://itunes.apple.com/lookup".toHttpUrl().newBuilder()
                .addQueryParameter("id", albumId)
                .addQueryParameter("entity", "song")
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
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val tName = item.optString("trackName", "")
                    val aName = item.optString("artistName", "")
                    if (isReasonableMatch(cleanTitle, cleanArtist, tName, aName)) {
                        hit = item
                        break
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
}
