package com.classical.clone.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Ported directly from Laya (https://github.com/impin2rex/Laya, GPL-3.0):
 * BetterLyrics.kt -> BiniLyrics.kt (Apple Music TTML per-syllable priority) -> LrcLib.kt (synced LRC fallback).
 */
object LyricsRepository {
    private const val BETTER_LYRICS_URL = "https://lyrics-api.boidu.dev/getLyrics"
    private const val BINI_LYRICS_URL = "https://lyrics-api.binimum.org/"
    private const val LRCLIB_BASE = "https://lrclib.net/api"
    private const val USER_AGENT = "ClassicalCompose/1.0 (Android; Laya Lyrics Engine)"

    private val lrcStamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{2,3}))?]""")
    private val cache = ConcurrentHashMap<String, LyricsFetchResult?>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchLyrics(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist)
        val key = "${cleanTitle.lowercase()}|${cleanArtist.lowercase()}"
        if (cache.containsKey(key)) return@withContext cache[key]

        // 1. BetterLyrics (Apple Music TTML per-syllable)
        fetchBetterLyrics(cleanTitle, cleanArtist, album, durationMs)?.let { res ->
            cache[key] = res
            return@withContext res
        }

        // 2. BiniLyrics (Apple Music TTML second host)
        fetchBiniLyrics(cleanTitle, cleanArtist, album, durationMs)?.let { res ->
            cache[key] = res
            return@withContext res
        }

        // 3. LRCLIB (Synced LRC fallback)
        fetchLrcLib(cleanTitle, cleanArtist, durationMs)?.let { res ->
            cache[key] = res
            return@withContext res
        }

        null
    }

    private fun fetchBetterLyrics(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = runCatching {
        val url = BETTER_LYRICS_URL.toHttpUrl().newBuilder()
            .addQueryParameter("s", title)
            .addQueryParameter("a", artist)
            .apply {
                val sec = durationMs / 1000L
                if (sec > 0) addQueryParameter("d", sec.toString())
                if (!album.isNullOrBlank()) addQueryParameter("al", cleanQuery(album))
            }
            .build()
        val body = httpGet(url.toString()) ?: return@runCatching null
        val ttml = extractTtmlFromJsonOrRaw(body) ?: return@runCatching null
        val lines = TtmlParser.parse(ttml)
        if (lines.isEmpty()) null
        else LyricsFetchResult(lines, "Apple Music", lines.any { it.isWordSynced })
    }.getOrNull()

    private fun fetchBiniLyrics(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = runCatching {
        val url = BINI_LYRICS_URL.toHttpUrl().newBuilder()
            .addQueryParameter("track", title)
            .addQueryParameter("artist", artist)
            .apply {
                if (!album.isNullOrBlank()) addQueryParameter("album", cleanQuery(album))
                val sec = durationMs / 1000L
                if (sec > 0) addQueryParameter("duration", sec.toString())
            }
            .build()
        val body = httpGet(url.toString()) ?: return@runCatching null
        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return@runCatching null
        if (results.length() == 0) return@runCatching null
        val first = results.optJSONObject(0) ?: return@runCatching null
        val docUrl = first.optString("lyrics_url", "")
            .ifBlank { first.optString("lyricsUrl", "") }
            .ifBlank { first.optString("url", "") }
        if (docUrl.isBlank()) return@runCatching null
        val ttml = httpGet(docUrl) ?: return@runCatching null
        val lines = TtmlParser.parse(ttml)
        if (lines.isEmpty()) null
        else LyricsFetchResult(lines, "Apple Music", lines.any { it.isWordSynced })
    }.getOrNull()

    private fun fetchLrcLib(
        title: String,
        artist: String,
        durationMs: Long,
    ): LyricsFetchResult? = runCatching {
        val seconds = (durationMs / 1000L).toInt()
        val exactUrl = "$LRCLIB_BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply { if (seconds > 0) addQueryParameter("duration", seconds.toString()) }
            .build()
        val exactSynced = httpGet(exactUrl.toString())?.let { body ->
            JSONObject(body).optString("syncedLyrics", "").takeIf { it.isNotBlank() }
        }
        val syncedLrc = exactSynced ?: run {
            val searchUrl = "$LRCLIB_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
                .build()
            val arrBody = httpGet(searchUrl.toString()) ?: return@run null
            val arr = JSONArray(arrBody)
            var bestLrc: String? = null
            var bestDiff = Double.MAX_VALUE
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lrc = obj.optString("syncedLyrics", "")
                if (lrc.isBlank()) continue
                val dur = obj.optDouble("duration", seconds.toDouble())
                val diff = abs(dur - seconds)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestLrc = lrc
                }
            }
            bestLrc
        } ?: return@runCatching null

        val lines = parseLrc(syncedLrc)
        if (lines.isEmpty()) null else LyricsFetchResult(lines, "LRCLIB", false)
    }.getOrNull()

    private fun extractTtmlFromJsonOrRaw(body: String): String? {
        if (TtmlParser.looksLikeTtml(body)) return body
        return runCatching {
            val obj = JSONObject(body)
            val ttml = obj.optString("ttml", "").ifBlank { obj.optString("lyrics", "") }
            ttml.takeIf { it.isNotBlank() && TtmlParser.looksLikeTtml(it) }
        }.getOrNull()
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val raw = mutableListOf<Pair<Long, String>>()
        for (line in lrc.lineSequence()) {
            val match = lrcStamp.find(line) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val fracStr = match.groupValues[3]
            val fracMs = when (fracStr.length) {
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val ms = (min * 60L + sec) * 1000L + fracMs
            val text = line.substring(match.range.last + 1).trim()
            if (text.isNotEmpty()) raw.add(ms to text)
        }
        raw.sortBy { it.first }
        return raw.mapIndexed { idx, (start, text) ->
            val end = raw.getOrNull(idx + 1)?.first?.takeIf { it > start } ?: (start + 4_500L)
            LyricLine(timeMs = start, endMs = end, text = text, words = emptyList())
        }
    }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\s*\((Official|Audio|Video|Lyrics|Remastered|From\s+[^)]*).*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[.*?]"""), "")
            .replace(Regex("""\s*-\s*Single$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun httpGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }
}
