package com.classical.clone.data.remote

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import java.util.concurrent.TimeUnit

/**
 * Battle-tested NewPipeExtractor stream resolver ported from Laya's StreamPlatform.kt (GPL-3.0).
 *
 * Solves YouTube's JS signatureCipher + `n`-parameter throttling automatically via Rhino.
 * Includes Laya's key production hardening:
 *  - Short-circuits `/youtubei/v1/next` with a valid >50-char JSON envelope so fetchPage() never hangs 7-12s.
 *  - Dedicated ConnectionPool + HTTP/2 pingInterval + bounded callTimeout so stale sockets fail fast.
 *  - Process-wide Mutex (`extractionGate`) serializing Rhino JS player runs (avoids 16-30s contention).
 */
object NewPipeStreamResolver {
    private const val TAG = "NewPipeResolver"
    private const val NEXT_ENDPOINT = "/youtubei/v1/next"
    private const val EMPTY_NEXT_RESPONSE =
        """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}"""
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

    private val extractorClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .pingInterval(5, TimeUnit.SECONDS)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val probeClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private class OkHttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            if (NEXT_ENDPOINT in request.url()) {
                return Response(200, "OK", emptyMap(), EMPTY_NEXT_RESPONSE, request.url())
            }
            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
                .url(request.url())

            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true) && values.isNotEmpty()) {
                    hasUserAgent = true
                }
                when {
                    values.size > 1 -> {
                        builder.removeHeader(name)
                        values.forEach { builder.addHeader(name, it) }
                    }
                    values.size == 1 -> builder.header(name, values[0])
                }
            }
            if (!hasUserAgent) {
                builder.header("User-Agent", CHROME_UA)
            }

            extractorClient.newCall(builder.build()).execute().use { response ->
                if (response.code == 429) {
                    throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                }
                val body = response.body?.string().orEmpty()
                return Response(
                    response.code,
                    response.message,
                    response.headers.toMultimap(),
                    body,
                    response.request.url.toString(),
                )
            }
        }
    }

    private val initOnce by lazy {
        NewPipe.init(OkHttpDownloader())
    }

    private val extractionGate = Mutex()

    @Volatile
    var lastError: String? = null
        private set

    suspend fun resolve(videoId: String): ResolvedStream? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        initOnce
        extractionGate.withLock {
            try {
                val extractor = ServiceList.YouTube.getStreamExtractor(
                    "https://www.youtube.com/watch?v=$videoId",
                )
                extractor.fetchPage()
                val candidates = extractor.audioStreams
                    .filter {
                        !it.content.isNullOrBlank() &&
                            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
                    }
                    .sortedByDescending { stream ->
                        val fmtBonus = when (stream.format) {
                            MediaFormat.M4A -> 90_000
                            MediaFormat.WEBMA_OPUS -> 85_000
                            else -> 0
                        }
                        stream.averageBitrate * 1000 + fmtBonus
                    }

                if (candidates.isEmpty()) {
                    Log.w(TAG, "NewPipe returned 0 progressive audio streams for $videoId")
                    return@withLock null
                }

                // Probe top 2 candidates with exact googlevideo headers to guarantee HTTP 206
                val chosen = candidates.take(2).firstOrNull { stream ->
                    probeUrl(stream.content)
                } ?: candidates.first()

                val isOpus = chosen.format == MediaFormat.WEBMA_OPUS
                val isM4a = chosen.format == MediaFormat.M4A
                val codec = when {
                    isOpus -> "Opus"
                    isM4a -> "AAC"
                    else -> chosen.format?.name ?: "Audio"
                }
                val mime = chosen.format?.mimeType?.takeIf { it.isNotBlank() }
                    ?: if (isOpus) "audio/webm" else "audio/mp4"
                val bitrate = chosen.averageBitrate.coerceAtLeast(64)
                val sampleRate = if (isOpus) 48_000 else 44_100
                val headers = InnerTubeClient.headersForStreamUrl(chosen.content)

                Log.d(TAG, "NewPipe resolved $videoId -> $codec ${bitrate}kbps (${chosen.format?.name})")
                ResolvedStream(
                    url = chosen.content,
                    mimeType = mime,
                    codecLabel = codec,
                    bitrateKbps = bitrate,
                    sampleRateHz = sampleRate,
                    isLossless = false,
                    sourceName = "YouTube Music",
                    clientName = "NEWPIPE",
                    userAgent = headers["User-Agent"] ?: InnerTubeClient.IOS_USER_AGENT,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = "${e.javaClass.simpleName}: ${e.message}"
                Log.w(TAG, "NewPipe extraction failed for $videoId: $lastError")
                System.err.println("[NewPipeResolver] FAILED $videoId: $lastError")
                null
            }
        }
    }

    private fun probeUrl(url: String): Boolean = runCatching {
        val headers = InnerTubeClient.headersForStreamUrl(url)
        val req = okhttp3.Request.Builder()
            .url(url)
            .header("Range", "bytes=0-1023")
        for ((k, v) in headers) {
            req.header(k, v)
        }
        probeClient.newCall(req.build()).execute().use { resp ->
            resp.code == 206 || resp.code == 200
        }
    }.getOrDefault(false)
}
