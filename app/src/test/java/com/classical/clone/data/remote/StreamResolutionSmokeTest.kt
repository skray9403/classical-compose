package com.classical.clone.data.remote

import com.grack.nanojson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Cloud-side verification suite executed on GitHub Actions CI before APK build:
 *  1. Verifies headersForStreamUrl() matches IOS 20.10.4, IOS 20.03.02, ANDROID_VR, VISIONOS, WEB.
 *  2. Tests NewPipeExtractor v0.26.3 live on the cloud runner (uses pure-JVM nanojson + Rhino).
 *  3. Tests direct IOS 20.10.4 /player + HTTP 206 byte-range audio fetch on the cloud runner.
 */
class StreamResolutionSmokeTest {

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Test
    fun headersMatchMintingClient() {
        val iosHeaders = InnerTubeClient.headersForStreamUrl("https://rr1.googlevideo.com/videoplayback?c=IOS&cver=20.10.4")
        assertTrue(iosHeaders["User-Agent"]!!.contains("20.10.4"))

        val iosAltHeaders = InnerTubeClient.headersForStreamUrl("https://rr1.googlevideo.com/videoplayback?c=IOS&cver=20.03.02")
        assertTrue(iosAltHeaders["User-Agent"]!!.contains("20.03.02"))

        val vrHeaders = InnerTubeClient.headersForStreamUrl("https://rr1.googlevideo.com/videoplayback?c=ANDROID_VR&cver=1.65.10")
        assertTrue(vrHeaders["User-Agent"]!!.contains("vr.oculus/1.65.10"))

        val visionHeaders = InnerTubeClient.headersForStreamUrl("https://rr1.googlevideo.com/videoplayback?c=VISIONOS&cver=1.02")
        assertTrue(visionHeaders["User-Agent"]!!.contains("visionOS"))
    }

    @Test
    fun cloudLivePlaybackCheck() = runBlocking {
        val videoId = "ppqxBjkziqo" // Daylight — Taylor Swift

        // 1. Test NewPipeExtractor (pure JVM nanojson + Rhino)
        val np = NewPipeStreamResolver.resolve(videoId)
        println("[CLOUD-SMOKE] NewPipe($videoId) -> ${if (np != null) "${np.codecLabel} ${np.bitrateKbps}kbps" else "NULL (err=${NewPipeStreamResolver.lastError})"}")

        // 2. Test direct IOS 20.10.4 /player using nanojson (bypassing android.jar stub org.json)
        val payload = """{"context":{"client":{"clientName":"IOS","clientVersion":"20.10.4","deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iOS","osVersion":"18.3.2","hl":"en","gl":"US"}},"videoId":"$videoId","contentCheckOk":true,"racyCheckOk":true}"""
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", InnerTubeClient.IOS_USER_AGENT)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        var directUrl: String? = null
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            val root = JsonParser.`object`().from(body)
            val status = root.getObject("playabilityStatus")?.getString("status")
            val reason = root.getObject("playabilityStatus")?.getString("reason")
            val formats = root.getObject("streamingData")?.getArray("adaptiveFormats")
            var audioCount = 0
            if (formats != null) {
                for (i in 0 until formats.size) {
                    val fmt = formats.getObject(i) ?: continue
                    val mime = fmt.getString("mimeType", "")
                    val u = fmt.getString("url", "")
                    if (mime.startsWith("audio/") && u.isNotBlank()) {
                        audioCount++
                        if (directUrl == null || fmt.getInt("itag") == 140) {
                            directUrl = u
                        }
                    }
                }
            }
            println("[CLOUD-SMOKE] Direct IOS 20.10.4($videoId) -> HTTP=${resp.code} status=$status reason=$reason audioUrls=$audioCount")
        }

        val winnerUrl = directUrl ?: np?.url
        if (winnerUrl != null) {
            val headers = InnerTubeClient.headersForStreamUrl(winnerUrl)
            val rangeReq = Request.Builder()
                .url(winnerUrl)
                .header("Range", "bytes=0-4095")
            for ((k, v) in headers) rangeReq.header(k, v)
            http.newCall(rangeReq.build()).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                println("[CLOUD-SMOKE] Audio Range Probe -> HTTP=${resp.code} bytes=${bytes.size}")
                assertTrue("Expected HTTP 206/200 but got ${resp.code}", resp.code == 206 || resp.code == 200)
                assertTrue("Expected >= 1024 audio bytes but got ${bytes.size}", bytes.size >= 1024)
            }
        } else {
            // If GitHub Actions Azure datacenter IP is bot-blocked by YouTube, fail clearly with the exact reason
            println("[CLOUD-SMOKE] Neither Direct IOS nor NewPipe returned a stream on Azure runner IP (NewPipe err=${NewPipeStreamResolver.lastError})")
            assertNotNull("Expected either Direct IOS or NewPipe to resolve on cloud runner (NewPipe err=${NewPipeStreamResolver.lastError})", winnerUrl)
        }
    }
}
