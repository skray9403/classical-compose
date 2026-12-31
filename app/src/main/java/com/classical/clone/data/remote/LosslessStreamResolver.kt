package com.classical.clone.data.remote

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Duration-verified lossless FLAC stream resolver inspired by Laya & Spotube Lossless Sources (GPL-3.0).
 *
 * - Reads the live hourly-probed lossless registry (`sources.json`) and caches it for 15 minutes.
 * - When no lossless host is currently verified online, returns `null` immediately (0 ms playback stall)
 *   so `ClassicalPlaybackController` falls straight back to YouTube Music.
 * - When a host is online, enforces strict title + artist + duration (±5s/15s) matching and probes
 *   the stream with `Range: bytes=0-1023`, verifying HTTP 200/206 + `fLaC` magic header and parsing
 *   the FLAC STREAMINFO block for exact bit depth and sample rate.
 */
object LosslessStreamResolver {
    private const val TAG = "LosslessResolver"
    private const val REGISTRY_URL =
        "https://raw.githubusercontent.com/kipavy/spotube-plugin-lossless-sources/main/sources.json"
    private const val REGISTRY_TTL_MS = 15 * 60_000L
    private const val DEAD_HOST_TTL_MS = 10 * 60_000L
    private const val RESOLVE_BUDGET_MS = 4_500L

    private data class LosslessHost(val type: String, val baseUrl: String)

    private data class Candidate(
        val id: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
    )

    private data class FlacProbeInfo(
        val sampleRateHz: Int,
        val bitDepth: Int,
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cachedHosts: List<LosslessHost> = emptyList()

    @Volatile
    private var registryFetchedAtMs: Long = 0L

    private val deadHostsUntilMs = ConcurrentHashMap<String, Long>()

    suspend fun resolve(
        title: String,
        artist: String,
        targetDurationMs: Long = 0L,
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        withTimeoutOrNull(RESOLVE_BUDGET_MS) {
            val hosts = getActiveHosts()
            if (hosts.isEmpty()) return@withTimeoutOrNull null

            val now = System.currentTimeMillis()
            for (host in hosts) {
                val blockedUntil = deadHostsUntilMs[host.baseUrl] ?: 0L
                if (now < blockedUntil) continue

                val resolved = runCatching {
                    when (host.type.lowercase(Locale.ROOT)) {
                        "monochrome" -> resolveFromMonochrome(host.baseUrl, title, artist, targetDurationMs)
                        "hifi-api" -> resolveFromHifiApi(host.baseUrl, title, artist, targetDurationMs)
                        else -> null
                    }
                }.getOrNull()

                if (resolved != null) {
                    Log.d(
                        TAG,
                        "Resolved lossless FLAC for '$title' via ${host.baseUrl} -> ${resolved.codecLabel} ${resolved.sampleRateHz}Hz",
                    )
                    return@withTimeoutOrNull resolved
                }
            }
            null
        }
    }

    private fun getActiveHosts(): List<LosslessHost> {
        val now = System.currentTimeMillis()
        if (now - registryFetchedAtMs < REGISTRY_TTL_MS && registryFetchedAtMs > 0L) {
            return cachedHosts
        }
        val fetched = runCatching {
            val req = Request.Builder()
                .url(REGISTRY_URL)
                .header("User-Agent", "ClassicalCompose/4.1")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val arr = root.optJSONArray("sources") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val type = obj.optString("type", "").trim()
                        val base = obj.optString("base", "").trim().trimEnd('/')
                        if (type.isNotBlank() && base.startsWith("https://")) {
                            add(LosslessHost(type, base))
                        }
                    }
                }
            }
        }.getOrElse { emptyList() }
        cachedHosts = fetched
        registryFetchedAtMs = now
        Log.d(TAG, "Lossless registry refreshed: ${fetched.size} verified host(s)")
        return fetched
    }

    private fun resolveFromMonochrome(
        baseUrl: String,
        title: String,
        artist: String,
        targetDurationMs: Long,
    ): ResolvedStream? {
        val url = "$baseUrl/search/tracks".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", "$title $artist".trim())
            ?.build() ?: return null
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        val candidates = client.newCall(req).execute().use { resp ->
            if (resp.code in setOf(401, 403, 429, 503, 521)) {
                markHostDead(baseUrl, resp.code)
                return null
            }
            if (!resp.isSuccessful) return null
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("tracks") ?: return null
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val t = obj.optString("title", "")
                    if (id.isBlank() || t.isBlank()) continue
                    val artistsArr = obj.optJSONArray("artistNames")
                    val a = if (artistsArr != null && artistsArr.length() > 0) {
                        (0 until artistsArr.length()).mapNotNull { artistsArr.optString(it).takeIf(String::isNotBlank) }
                            .joinToString(", ")
                    } else {
                        ""
                    }
                    val rawDur = obj.optLong("duration", 0L)
                    val durMs = if (rawDur in 1..3600) rawDur * 1000L else rawDur
                    add(Candidate(id = id, title = t, artist = a, durationMs = durMs))
                }
            }
        }
        val best = pickBestMatch(candidates, title, artist, targetDurationMs) ?: return null
        val streamUrl = "$baseUrl/track/${best.id}"
        val probe = probeFlacStream(streamUrl, baseUrl) ?: return null
        return buildFlacResolvedStream(streamUrl, probe, "Monochrome Lossless")
    }

    private fun resolveFromHifiApi(
        baseUrl: String,
        title: String,
        artist: String,
        targetDurationMs: Long,
    ): ResolvedStream? {
        val searchUrl = "$baseUrl/search/".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("s", "$title $artist".trim())
            ?.build() ?: return null
        val req = Request.Builder().url(searchUrl).header("User-Agent", "Mozilla/5.0").build()
        val candidates = client.newCall(req).execute().use { resp ->
            if (resp.code in setOf(401, 403, 429, 503, 521)) {
                markHostDead(baseUrl, resp.code)
                return null
            }
            if (!resp.isSuccessful) return null
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONObject("data")?.optJSONArray("items")
                ?: root.optJSONArray("items")
                ?: return null
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val t = obj.optString("title", "")
                    if (id.isBlank() || t.isBlank()) continue
                    val a = obj.optJSONObject("artist")?.optString("name", "").orEmpty()
                        .ifBlank {
                            obj.optJSONArray("artists")?.optJSONObject(0)?.optString("name", "").orEmpty()
                        }
                    val durSec = obj.optLong("duration", 0L)
                    val durMs = if (durSec in 1..3600) durSec * 1000L else durSec
                    add(Candidate(id = id, title = t, artist = a, durationMs = durMs))
                }
            }
        }
        val best = pickBestMatch(candidates, title, artist, targetDurationMs) ?: return null
        val trackUrl = "$baseUrl/track/".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("id", best.id)
            ?.addQueryParameter("quality", "LOSSLESS")
            ?.build() ?: return null
        val trackReq = Request.Builder().url(trackUrl).header("User-Agent", "Mozilla/5.0").build()
        val streamUrl = client.newCall(trackReq).execute().use { resp ->
            if (resp.code in setOf(401, 403, 429, 503, 521)) {
                markHostDead(baseUrl, resp.code)
                return null
            }
            if (!resp.isSuccessful) return null
            val root = JSONObject(resp.body?.string().orEmpty())
            val data = root.optJSONObject("data") ?: root
            if (data.optString("assetPresentation", "").equals("PREVIEW", ignoreCase = true)) return null
            val manB64 = data.optString("manifest", "").ifBlank { return null }
            val decoded = runCatching {
                String(Base64.decode(manB64, Base64.DEFAULT), Charsets.UTF_8)
            }.getOrNull()?.trim() ?: return null
            if (!decoded.startsWith("{")) return null
            val mj = JSONObject(decoded)
            mj.optJSONArray("urls")?.optString(0)?.takeIf { it.startsWith("https://") }
        } ?: return null

        val probe = probeFlacStream(streamUrl, baseUrl) ?: return null
        return buildFlacResolvedStream(streamUrl, probe, "Hi-Fi Lossless")
    }

    private fun buildFlacResolvedStream(
        streamUrl: String,
        probe: FlacProbeInfo,
        sourceName: String,
    ): ResolvedStream {
        val approxBitrateKbps = ((probe.sampleRateHz * probe.bitDepth * 2) / 1600).coerceIn(700, 4600)
        return ResolvedStream(
            url = streamUrl,
            mimeType = "audio/flac",
            codecLabel = "FLAC ${probe.bitDepth}-bit",
            bitrateKbps = approxBitrateKbps,
            sampleRateHz = probe.sampleRateHz,
            isLossless = true,
            sourceName = sourceName,
            clientName = "LOSSLESS",
            userAgent = "Mozilla/5.0",
        )
    }

    /**
     * Probes the first 1 KB of the stream and verifies HTTP 200/206 + `fLaC` magic bytes,
     * decoding exact bit depth and sample rate from the FLAC STREAMINFO metadata block.
     */
    private fun probeFlacStream(streamUrl: String, hostBase: String): FlacProbeInfo? = runCatching {
        val req = Request.Builder()
            .url(streamUrl)
            .header("User-Agent", "Mozilla/5.0")
            .header("Range", "bytes=0-1023")
            .header("Accept-Encoding", "identity")
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code in setOf(401, 403, 429, 503, 521)) {
                markHostDead(hostBase, resp.code)
                return@use null
            }
            if (resp.code != 200 && resp.code != 206) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            if (bytes.size < 26) return@use null
            // Verify 'fLaC' magic header
            if (bytes[0] != 0x66.toByte() || bytes[1] != 0x4C.toByte() ||
                bytes[2] != 0x61.toByte() || bytes[3] != 0x43.toByte()
            ) {
                return@use null
            }
            // Verify first metadata block is STREAMINFO (type 0) with length >= 34
            if ((bytes[4].toInt() and 0x7F) != 0) return@use null
            // FLAC STREAMINFO starts at offset 8; bytes 18..21 contain sampleRate(20b), ch-1(3b), bps-1(5b)
            val packed = ((bytes[18].toInt() and 0xFF) shl 24) or
                ((bytes[19].toInt() and 0xFF) shl 16) or
                ((bytes[20].toInt() and 0xFF) shl 8) or
                (bytes[21].toInt() and 0xFF)
            val sampleRate = (packed ushr 12) and 0xFFFFF
            val bitDepth = ((packed ushr 4) and 0x1F) + 1
            if (sampleRate < 8_000 || bitDepth !in 8..32) return@use null
            FlacProbeInfo(sampleRateHz = sampleRate, bitDepth = bitDepth)
        }
    }.getOrNull()

    private fun pickBestMatch(
        candidates: List<Candidate>,
        title: String,
        artist: String,
        targetDurationMs: Long,
    ): Candidate? {
        val qt = normalize(title)
        val qa = normalize(artist)
        if (qt.isBlank()) return null
        val tTokens = qt.split(" ").filter { it.length >= 2 }
        val aTokens = qa.split(" ", "&").filter { it.length >= 2 }
        val unwanted = listOf("karaoke", "instrumental", "cover", "sped up", "slowed", "8d", "remix", "live", "tribute")

        var best: Candidate? = null
        var bestScore = Int.MIN_VALUE
        for (cand in candidates) {
            // Hard duration gate when target duration is known
            if (targetDurationMs > 20_000L && cand.durationMs > 20_000L) {
                if (abs(cand.durationMs - targetDurationMs) > 15_000L) continue
            }
            val ct = normalize(cand.title)
            val ca = normalize(cand.artist)
            var score = 0
            if (ct == qt) {
                score += 75
            } else if (ct.contains(qt) || qt.contains(ct)) {
                score += 45
            } else if (tTokens.isNotEmpty()) {
                score += (tTokens.count { ct.contains(it) } * 40) / tTokens.size
            }
            if (qa.isNotBlank()) {
                if (ca == qa || ca.contains(qa) || qa.contains(ca)) {
                    score += 45
                } else if (aTokens.isNotEmpty()) {
                    score += (aTokens.count { ca.contains(it) } * 35) / aTokens.size
                }
            }
            if (targetDurationMs > 20_000L && cand.durationMs > 20_000L) {
                val diff = abs(cand.durationMs - targetDurationMs)
                score += when {
                    diff <= 3_000L -> 30
                    diff <= 7_000L -> 16
                    else -> 4
                }
            }
            for (tag in unwanted) {
                if (ct.contains(tag) && !qt.contains(tag)) score -= 60
            }
            if (score > bestScore) {
                bestScore = score
                best = cand
            }
        }
        return best?.takeIf { bestScore >= 65 }
    }

    private fun markHostDead(baseUrl: String, code: Int) {
        deadHostsUntilMs[baseUrl] = System.currentTimeMillis() + DEAD_HOST_TTL_MS
        Log.w(TAG, "Marking lossless host $baseUrl unavailable for 10m (HTTP $code)")
    }

    private fun normalize(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
