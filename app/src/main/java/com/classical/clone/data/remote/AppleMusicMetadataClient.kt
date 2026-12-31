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

/**
 * Ported from Laya's ItunesPreviews.kt & AppleArtistArtRepository.kt (GPL-3.0).
 * Prioritizes Apple Music 1000x1000 square artwork and canonical metadata over YouTube thumbnails,
 * backed by Room cache (CachedAppleArtEntity) so lookups are instant on revisit.
 */
class AppleMusicMetadataClient(private val dao: ClassicalDao) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun enrich(title: String, artist: String): AppleMusicMatch? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist)
        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}"
        if (cleanTitle.isBlank()) return@withContext null

        dao.getCachedAppleArt(key)?.let { cached ->
            return@withContext AppleMusicMatch(
                artworkUrl = cached.artworkUrl,
                canonicalTitle = cached.canonicalTitle,
                canonicalArtist = cached.canonicalArtist,
                albumName = cached.albumName,
                previewUrl = cached.previewUrl,
            )
        }

        val fetched = runCatching {
            val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("term", "$cleanTitle $cleanArtist".trim())
                .addQueryParameter("entity", "song")
                .addQueryParameter("limit", "5")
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
                val chosen = hit ?: results.optJSONObject(0) ?: return@use null
                val art100 = chosen.optString("artworkUrl100", "")
                val art1000 = art100.takeIf { it.isNotBlank() }?.replace("100x100bb", "1000x1000bb")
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
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isReasonableMatch(qTitle: String, qArtist: String, candTitle: String, candArtist: String): Boolean {
        val qt = qTitle.lowercase(Locale.ROOT)
        val ct = candTitle.lowercase(Locale.ROOT)
        val qa = qArtist.lowercase(Locale.ROOT)
        val ca = candArtist.lowercase(Locale.ROOT)
        val titleOk = ct.contains(qt) || qt.contains(ct) || qt.split(" ").take(2).all { it.length > 2 && ct.contains(it) }
        val artistOk = qa.isBlank() || ca.contains(qa) || qa.contains(ca) || qa.split(" ", ",", "&").any { it.length > 2 && ca.contains(it) }
        return titleOk && artistOk
    }
}
