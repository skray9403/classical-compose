package com.classical.clone.data.lyrics

import android.content.Context
import com.classical.clone.data.remote.AppleMotionPosterClient
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Apple Music-first lyrics engine (ported from Laya's PaxSenix + LyricsPlus + LRCLIB):
 *  1. Priority #1: Genuine Apple Music TTML syllable-synced lyrics via PaxSenix Apple Music endpoint.
 *  2. Priority #2: LyricsPlus v2 mirrors explicitly requesting Apple Music source first.
 *  3. Priority #3: LRCLIB synced LRC fallback.
 * All sources are sanitized to strip leading songwriter/producer credit lines (e.g. QQ/NetEase
 * "Max Martin/Shellback/Taylor Swift") and validated against truncated stubs.
 */
object LyricsRepository {
    private const val PAXSENIX_APPLE_LYRICS = "https://lyrics.paxsenix.org/apple-music/lyrics"
    private val LYRICS_PLUS_MIRRORS = listOf(
        "https://lyricsplus.atomix.one",
        "https://lyricsplus.binimum.org",
        "https://lyricsplus.prjktla.my.id",
        "https://lyricsplus.prjktla.workers.dev",
        "https://lyricsplus-seven.vercel.app",
        "https://lyrics-plus-backend.vercel.app",
    )
    private const val LRCLIB_BASE = "https://lrclib.net/api"
    private const val USER_AGENT = "ClassicalCompose/1.0 (Android; Apple Music Lyrics Engine)"

    private val lrcStamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{2,3}))?]""")
    private val creditPrefixRegex = Regex(
        """^\s*(written\s+by|composed\s+by|produced\s+by|lyrics\s+by|music\s+by|songwriters?|composers?|lyricists?|producers?|arrangers?|vocals?|mixed\s+by|mastered\s+by|作词|作曲|编曲|制作人|词|曲)\s*[:：/\-]""",
        RegexOption.IGNORE_CASE,
    )
    private const val DISK_CACHE_TTL_MS = 14L * 24L * 60L * 60L * 1000L
    private val cache = ConcurrentHashMap<String, LyricsFetchResult>()
    @Volatile
    private var diskCacheDir: File? = null

    fun initDiskCache(context: Context) {
        val dir = File(context.applicationContext.cacheDir, "lyrics_cache")
        if (!dir.exists()) runCatching { dir.mkdirs() }
        diskCacheDir = dir
    }

    fun clearDiskCache() {
        cache.clear()
        val dir = diskCacheDir ?: return
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    @Volatile
    private var lastGoodMirror: String? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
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
        val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}"
        cache[key]?.let { return@withContext it }
        readDiskCache(key)?.let { cached ->
            cache[key] = cached
            return@withContext cached
        }

        coroutineScope {
            val appleDeferred = async { fetchAppleMusicTtml(cleanTitle, cleanArtist, album, durationMs) }
            val plusDeferred = async { fetchLyricsPlusRace(cleanTitle, cleanArtist, album, durationMs) }
            val lrcDeferred = async { fetchLrcLib(cleanTitle, cleanArtist, durationMs) }

            // Priority 1: Give genuine Apple Music TTML up to 2.8s to win!
            val appleResult = withTimeoutOrNull(2_800L) { appleDeferred.await() }
            if (appleResult != null) {
                plusDeferred.cancel()
                lrcDeferred.cancel()
                cache[key] = appleResult
                writeDiskCache(key, appleResult)
                return@coroutineScope appleResult
            }

            // Priority 2: LyricsPlus (preferring Apple Music source) up to 2.0s
            val plusResult = withTimeoutOrNull(2_000L) { plusDeferred.await() }
            if (plusResult != null) {
                appleDeferred.cancel()
                lrcDeferred.cancel()
                cache[key] = plusResult
                writeDiskCache(key, plusResult)
                return@coroutineScope plusResult
            }

            // Priority 3: LRCLIB synced fallback
            val lrcResult = lrcDeferred.await()
            if (lrcResult != null) {
                appleDeferred.cancel()
                plusDeferred.cancel()
                cache[key] = lrcResult
                writeDiskCache(key, lrcResult)
                return@coroutineScope lrcResult
            }

            // Last chance: allow slow Apple Music / LyricsPlus response
            val lateApple = withTimeoutOrNull(2_200L) { appleDeferred.await() }
            if (lateApple != null) {
                plusDeferred.cancel()
                cache[key] = lateApple
                writeDiskCache(key, lateApple)
                return@coroutineScope lateApple
            }
            val latePlus = withTimeoutOrNull(2_000L) { plusDeferred.await() }
            if (latePlus != null) {
                cache[key] = latePlus
                writeDiskCache(key, latePlus)
                return@coroutineScope latePlus
            }
            appleDeferred.cancel()
            plusDeferred.cancel()
            null
        }
    }

    private suspend fun fetchAppleMusicTtml(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? {
        val appleId = AppleMotionPosterClient.findAppleSongId(title, artist, album) ?: return null
        val url = PAXSENIX_APPLE_LYRICS.toHttpUrl().newBuilder()
            .addQueryParameter("id", appleId)
            .addQueryParameter("ttml", "true")
            .build()
            .toString()
        val body = httpGetCancellable(url) ?: return null
        val rawLines = parsePaxSenixApplePayload(body)
        val cleaned = stripCreditHeaderLines(rawLines, title, artist)
        if (!isValidLyricsMatch(cleaned, durationMs)) return null
        val isWord = cleaned.any { it.isWordSynced }
        return LyricsFetchResult(cleaned, "Apple Music", isWord)
    }

    private fun parsePaxSenixApplePayload(body: String): List<LyricLine> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (TtmlParser.looksLikeTtml(trimmed)) {
            return TtmlParser.parse(trimmed)
        }
        return runCatching {
            val root = JSONObject(trimmed)
            val ttmlField = listOf("ttmlContent", "ttml", "elrc")
                .firstNotNullOfOrNull { key ->
                    root.optString(key, "").takeIf { it.isNotBlank() && TtmlParser.looksLikeTtml(it) }
                }
            if (ttmlField != null) {
                return@runCatching TtmlParser.parse(ttmlField)
            }
            val content = root.optJSONArray("content") ?: return@runCatching emptyList()
            val parsed = mutableListOf<LyricLine>()
            for (i in 0 until content.length()) {
                val item = content.optJSONObject(i) ?: continue
                val start = item.optLong("timestamp", item.optLong("time", -1L))
                if (start < 0L) continue
                val endTime = item.optLong("endtime", -1L)
                val alignEnd = item.optBoolean("oppositeTurn", false)
                val textArr = item.optJSONArray("text")
                if (textArr != null && textArr.length() > 0) {
                    val words = mutableListOf<LyricWord>()
                    for (j in 0 until textArr.length()) {
                        val wObj = textArr.optJSONObject(j) ?: continue
                        val wText = wObj.optString("text", "").trim()
                        val wStart = wObj.optLong("timestamp", start)
                        val wEnd = wObj.optLong("endtime", wStart + 250L).coerceAtLeast(wStart)
                        if (wText.isNotEmpty()) {
                            words.add(
                                LyricWord(
                                    startMs = wStart,
                                    endMs = wEnd,
                                    text = wText,
                                    syllables = listOf(LyricSyllable(wStart, wEnd, 0, wText.length)),
                                ),
                            )
                        }
                    }
                    if (words.isNotEmpty()) {
                        val lStart = minOf(start, words.first().startMs)
                        val lEnd = maxOf(endTime, words.last().endMs)
                        parsed.add(
                            LyricLine(
                                timeMs = lStart,
                                endMs = lEnd,
                                text = words.joinToString(" ") { it.text },
                                words = words,
                                alignEnd = alignEnd,
                            ),
                        )
                    }
                } else {
                    val plain = item.optString("text", "").trim()
                    if (plain.isNotEmpty()) {
                        parsed.add(
                            LyricLine(
                                timeMs = start,
                                endMs = if (endTime > start) endTime else start + 4_000L,
                                text = plain,
                                words = emptyList(),
                                alignEnd = alignEnd,
                            ),
                        )
                    }
                }
            }
            parsed.sortBy { it.timeMs }
            parsed.mapIndexed { idx, line ->
                val nextStart = parsed.getOrNull(idx + 1)?.timeMs
                val resolvedEnd = when {
                    line.endMs > line.timeMs -> line.endMs
                    nextStart != null && nextStart > line.timeMs -> nextStart
                    else -> line.timeMs + 4_500L
                }
                line.copy(endMs = resolvedEnd)
            }
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchLyricsPlusRace(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? = coroutineScope {
        val preferred = lastGoodMirror
        val hosts = if (preferred != null) {
            listOf(preferred) + LYRICS_PLUS_MIRRORS.filterNot { it == preferred }
        } else {
            LYRICS_PLUS_MIRRORS
        }

        val results = Channel<Pair<String, LyricsFetchResult?>>(capacity = hosts.size)
        val jobs = hosts.map { host ->
            launch {
                val res = try {
                    fetchLyricsPlusHost(host, title, artist, album, durationMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                results.trySend(host to res)
            }
        }

        var winner: LyricsFetchResult? = null
        try {
            repeat(hosts.size) {
                val (host, res) = results.receive()
                if (res != null) {
                    lastGoodMirror = host
                    winner = res
                    return@repeat
                }
            }
        } finally {
            jobs.forEach { it.cancel() }
            results.close()
        }
        winner
    }

    private suspend fun fetchLyricsPlusHost(
        host: String,
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
    ): LyricsFetchResult? {
        val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
            .addQueryParameter("title", title)
            .addQueryParameter("artist", artist)
            .addQueryParameter("source", "apple,lyricsplus,musixmatch,spotify")
            .apply {
                val sec = durationMs / 1000L
                if (sec > 0) addQueryParameter("duration", sec.toString())
                if (!album.isNullOrBlank()) addQueryParameter("album", cleanQuery(album))
            }
            .build()
        val body = httpGetCancellable(url.toString()) ?: return null
        val rawLines = parseLyricsPlusV2(body)
        val lines = stripCreditHeaderLines(rawLines, title, artist)
        if (!isValidLyricsMatch(lines, durationMs)) return null
        val isWord = lines.any { it.isWordSynced }
        val sourceLabel = runCatching {
            val src = JSONObject(body).optJSONObject("metadata")?.optString("source", "").orEmpty()
            when {
                src.contains("apple", ignoreCase = true) -> "Apple Music"
                isWord -> "Apple Music"
                else -> "LyricsPlus"
            }
        }.getOrElse { if (isWord) "Apple Music" else "LyricsPlus" }
        return LyricsFetchResult(lines, sourceLabel, isWord)
    }

    private fun parseLyricsPlusV2(body: String): List<LyricLine> = runCatching {
        val root = JSONObject(body)
        val arr = root.optJSONArray("lyrics") ?: return@runCatching emptyList()
        val parsed = mutableListOf<LyricLine>()

        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val start = item.optLong("time", -1L)
            if (start < 0L) continue
            val duration = item.optLong("duration", 0L).coerceAtLeast(0L)
            val syllabus = item.optJSONArray("syllabus")
            val words = if (syllabus != null && syllabus.length() > 0) {
                mergeLyricsPlusSyllables(syllabus)
            } else {
                emptyList()
            }
            val alignEnd = item.optJSONObject("element")?.optString("singer", "")?.let {
                it.equals("v2", ignoreCase = true) || it.equals("v2000", ignoreCase = true)
            } == true

            if (words.isNotEmpty()) {
                val lineStart = minOf(start, words.first().startMs)
                val lineEnd = maxOf(start + duration, words.last().endMs)
                parsed.add(
                    LyricLine(
                        timeMs = lineStart,
                        endMs = lineEnd,
                        text = words.joinToString(" ") { it.text },
                        words = words,
                        alignEnd = alignEnd,
                    ),
                )
            } else {
                val text = item.optString("text", "").trim()
                if (text.isNotEmpty()) {
                    parsed.add(
                        LyricLine(
                            timeMs = start,
                            endMs = if (duration > 0L) start + duration else start + 4_000L,
                            text = text,
                            words = emptyList(),
                            alignEnd = alignEnd,
                        ),
                    )
                }
            }
        }

        parsed.sortBy { it.timeMs }
        parsed.mapIndexed { idx, line ->
            val nextStart = parsed.getOrNull(idx + 1)?.timeMs
            val end = when {
                line.endMs > line.timeMs -> line.endMs
                nextStart != null && nextStart > line.timeMs -> nextStart
                else -> line.timeMs + 4_500L
            }
            line.copy(endMs = end)
        }
    }.getOrDefault(emptyList())

    private fun mergeLyricsPlusSyllables(arr: JSONArray): List<LyricWord> {
        val words = mutableListOf<LyricWord>()
        val group = mutableListOf<Triple<Long, Long, String>>()

        fun flush() {
            if (group.isEmpty()) return
            val sb = StringBuilder()
            val syllables = mutableListOf<LyricSyllable>()
            for ((s, e, t) in group) {
                val startChar = sb.length
                sb.append(t)
                syllables.add(LyricSyllable(s, maxOf(s, e), startChar, sb.length))
            }
            val wordText = sb.toString()
            if (wordText.isNotEmpty()) {
                words.add(
                    LyricWord(
                        startMs = group.first().first,
                        endMs = group.maxOf { it.second },
                        text = wordText,
                        syllables = LyricSyllable.normalized(syllables, wordText.length),
                    ),
                )
            }
            group.clear()
        }

        for (i in 0 until arr.length()) {
            val sObj = arr.optJSONObject(i) ?: continue
            val raw = sObj.optString("text", "")
            val t = sObj.optLong("time", -1L)
            val d = sObj.optLong("duration", 0L).coerceAtLeast(0L)
            if (raw.isEmpty() || t < 0L) continue
            val leadingSpace = raw.first().isWhitespace()
            val trailingSpace = raw.last().isWhitespace()
            val trimmed = raw.trim()
            if (leadingSpace) flush()
            if (trimmed.isNotEmpty()) {
                group.add(Triple(t, t + d, trimmed))
            }
            if (trailingSpace) flush()
        }
        flush()
        return words
    }

    private suspend fun fetchLrcLib(
        title: String,
        artist: String,
        durationMs: Long,
    ): LyricsFetchResult? {
        val seconds = (durationMs / 1000L).toInt()
        val exactUrl = "$LRCLIB_BASE/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply { if (seconds > 0) addQueryParameter("duration", seconds.toString()) }
            .build()
        val exactSynced = httpGetCancellable(exactUrl.toString())?.let { body ->
            runCatching { JSONObject(body).optString("syncedLyrics", "").takeIf { it.isNotBlank() } }.getOrNull()
        }
        val syncedLrc = exactSynced ?: run {
            val searchUrl = "$LRCLIB_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
                .build()
            val arrBody = httpGetCancellable(searchUrl.toString()) ?: return null
            val arr = runCatching { JSONArray(arrBody) }.getOrNull() ?: return null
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
        } ?: return null

        val lines = stripCreditHeaderLines(parseLrc(syncedLrc), title, artist)
        return if (lines.isEmpty()) null else LyricsFetchResult(lines, "LRCLIB", false)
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

    /**
     * Strips QQ Music / NetEase songwriter credit headers that sometimes appear as line 1-3
     * (e.g. "Max Martin/Shellback/Taylor Swift", "Written by ...", "The Fate of Ophelia - Taylor Swift").
     */
    internal fun stripCreditHeaderLines(
        lines: List<LyricLine>,
        title: String,
        artist: String,
    ): List<LyricLine> {
        if (lines.size <= 2) return lines
        val normTitle = title.trim().lowercase(Locale.ROOT)
        val normArtist = artist.trim().lowercase(Locale.ROOT)
        var dropCount = 0
        for (i in 0 until minOf(4, lines.size - 1)) {
            val line = lines[i]
            if (line.timeMs > 18_000L) break
            val txt = line.text.trim()
            val lower = txt.lowercase(Locale.ROOT)
            val isExplicitCredit = creditPrefixRegex.containsMatchIn(txt)
            val isSlashCredits = txt.contains("/") &&
                txt.split("/").map { it.trim() }.filter { it.isNotEmpty() }.let { parts ->
                    parts.size >= 2 && parts.all { p -> p.split(" ").size <= 4 }
                } &&
                (normArtist.isNotBlank() && lower.contains(normArtist.substringBefore(",").trim()) ||
                    txt.split("/").count { it.trim().firstOrNull()?.isUpperCase() == true } >= 2)
            val isTitleArtistEcho = line.timeMs <= 5_000L &&
                normTitle.length >= 3 && normArtist.length >= 3 &&
                lower.contains(normTitle) && lower.contains(normArtist) &&
                txt.length <= normTitle.length + normArtist.length + 12

            if (isExplicitCredit || isSlashCredits || isTitleArtistEcho) {
                dropCount = i + 1
            } else {
                break
            }
        }
        return if (dropCount > 0) lines.drop(dropCount) else lines
    }

    /**
     * Rejects truncated, stub, or corrupted lyric matches (e.g. a 5-line repetitive stub
     * covering only 10 seconds of a 5-minute song) so we cleanly fall back to LRCLIB.
     */
    internal fun isValidLyricsMatch(lines: List<LyricLine>, durationMs: Long): Boolean {
        if (lines.isEmpty()) return false
        val normalizedTexts = lines.map { it.text.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        if (normalizedTexts.isEmpty()) return false

        // Reject corrupt repetitive stubs where >= 60% of all lines are the exact same phrase
        if (normalizedTexts.size >= 4) {
            val mostCommonCount = normalizedTexts.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
            if (mostCommonCount.toFloat() / normalizedTexts.size.toFloat() >= 0.60f && normalizedTexts.size < 16) {
                return false
            }
        }

        // For full-length songs (>= 90s), require reasonable line count & >= 35% timestamp coverage
        if (durationMs >= 90_000L) {
            if (lines.size < 6) return false
            val lastEnd = maxOf(lines.last().timeMs, lines.last().endMs)
            if (lastEnd < (durationMs * 0.35).toLong()) return false
        }
        return true
    }

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\s*\((Official|Audio|Video|Lyrics|Remastered|From\s+[^)]*).*?\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\[.*?]"""), "")
            .replace(Regex("""\s*-\s*Single$""", RegexOption.IGNORE_CASE), "")
            .trim()

    private suspend fun httpGetCancellable(url: String): String? = suspendCancellableCoroutine { cont ->
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resume(null)
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
                if (cont.isActive) cont.resume(result)
            }
        })
    }

    private fun cacheFileFor(key: String): File? {
        val dir = diskCacheDir ?: return null
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return File(dir, "$hash.json")
    }

    private fun readDiskCache(key: String): LyricsFetchResult? {
        val file = cacheFileFor(key) ?: return null
        if (!file.exists()) return null
        val ageMs = System.currentTimeMillis() - file.lastModified()
        if (ageMs > DISK_CACHE_TTL_MS) {
            runCatching { file.delete() }
            return null
        }
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val source = root.optString("source", "Cached")
            val isWordSynced = root.optBoolean("isWordSynced", false)
            val linesArr = root.optJSONArray("lines") ?: return null
            val lines = ArrayList<LyricLine>(linesArr.length())
            for (i in 0 until linesArr.length()) {
                val lo = linesArr.optJSONObject(i) ?: continue
                val wordsArr = lo.optJSONArray("words")
                val words = if (wordsArr != null && wordsArr.length() > 0) {
                    val wList = ArrayList<LyricWord>(wordsArr.length())
                    for (j in 0 until wordsArr.length()) {
                        val wo = wordsArr.optJSONObject(j) ?: continue
                        val sylArr = wo.optJSONArray("syllables")
                        val syls = if (sylArr != null && sylArr.length() > 0) {
                            val sList = ArrayList<LyricSyllable>(sylArr.length())
                            for (k in 0 until sylArr.length()) {
                                val so = sylArr.optJSONObject(k) ?: continue
                                sList.add(
                                    LyricSyllable(
                                        startMs = so.optLong("s"),
                                        endMs = so.optLong("e"),
                                        startChar = so.optInt("sc"),
                                        endChar = so.optInt("ec"),
                                    ),
                                )
                            }
                            sList
                        } else emptyList()
                        wList.add(
                            LyricWord(
                                startMs = wo.optLong("s"),
                                endMs = wo.optLong("e"),
                                text = wo.optString("t"),
                                syllables = syls,
                            ),
                        )
                    }
                    wList
                } else emptyList()
                lines.add(
                    LyricLine(
                        timeMs = lo.optLong("s"),
                        endMs = lo.optLong("e"),
                        text = lo.optString("t"),
                        words = words,
                        alignEnd = lo.optBoolean("ae", false),
                        bgText = if (lo.isNull("bg")) null else lo.optString("bg").takeIf { it.isNotBlank() },
                        subText = if (lo.isNull("sub")) null else lo.optString("sub").takeIf { it.isNotBlank() },
                    ),
                )
            }
            if (lines.isEmpty()) null else LyricsFetchResult(lines = lines, source = source, isWordSynced = isWordSynced)
        }.getOrNull()
    }

    private fun writeDiskCache(key: String, result: LyricsFetchResult) {
        val file = cacheFileFor(key) ?: return
        runCatching {
            val linesArr = JSONArray()
            for (line in result.lines) {
                val lo = JSONObject().apply {
                    put("s", line.timeMs)
                    put("e", line.endMs)
                    put("t", line.text)
                    if (line.alignEnd) put("ae", true)
                    if (!line.bgText.isNullOrBlank()) put("bg", line.bgText)
                    if (!line.subText.isNullOrBlank()) put("sub", line.subText)
                    if (line.words.isNotEmpty()) {
                        val wArr = JSONArray()
                        for (w in line.words) {
                            val wo = JSONObject().apply {
                                put("s", w.startMs)
                                put("e", w.endMs)
                                put("t", w.text)
                                if (w.syllables.isNotEmpty()) {
                                    val sArr = JSONArray()
                                    for (sy in w.syllables) {
                                        sArr.put(JSONObject().apply {
                                            put("s", sy.startMs)
                                            put("e", sy.endMs)
                                            put("sc", sy.startChar)
                                            put("ec", sy.endChar)
                                        })
                                    }
                                    put("syllables", sArr)
                                }
                            }
                            wArr.put(wo)
                        }
                        put("words", wArr)
                    }
                }
                linesArr.put(lo)
            }
            val root = JSONObject().apply {
                put("source", result.source)
                put("isWordSynced", result.isWordSynced)
                put("lines", linesArr)
            }
            file.parentFile?.mkdirs()
            file.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
