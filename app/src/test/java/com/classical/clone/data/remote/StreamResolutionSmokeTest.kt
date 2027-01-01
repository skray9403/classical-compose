package com.classical.clone.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import com.classical.clone.data.lyrics.LyricLine
import com.classical.clone.data.lyrics.LyricsRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Cloud-side verification suite executed on GitHub Actions CI before APK build:
 *  1. Verifies headersForStreamUrl() matches IOS 20.10.4, IOS 20.03.02, ANDROID_VR, VISIONOS.
 *  2. Tests NewPipeExtractor v0.26.3 live on the cloud runner (pure-JVM nanojson + Rhino):
 *     - If a stream resolves, verifies HTTP 206/200 byte-range audio fetch (>= 1024 bytes).
 *     - If YouTube blocks the Azure datacenter IP with SignInConfirmNotBotException / LOGIN_REQUIRED,
 *       verifies the extractor initialized and communicated cleanly without runtime/parsing crashes.
 *  3. Tests direct IOS 20.10.4 /youtubei/v1/player reachability + HTTP 206 audio fetch when allowed.
 *  4. Verifies the Lossless FLAC sources registry is reachable from cloud.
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
    fun losslessRegistryReachableOnCloud() {
        val req = Request.Builder()
            .url("https://raw.githubusercontent.com/kipavy/spotube-plugin-lossless-sources/main/sources.json")
            .header("User-Agent", "ClassicalCompose/4.1")
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            println("[CLOUD-SMOKE] Lossless Registry -> HTTP=${resp.code} bytes=${body.length}")
            assertEquals("Lossless registry should return HTTP 200", 200, resp.code)
            assertTrue("Lossless registry should contain sources JSON", body.contains("\"sources\""))
        }
    }

    @Test
    fun cloudLivePlaybackCheck() = runBlocking {
        val videoId = "ppqxBjkziqo" // Daylight — Taylor Swift

        // 1. Test NewPipeExtractor v0.26.3 live on cloud
        val np = NewPipeStreamResolver.resolve(videoId)
        val npErr = NewPipeStreamResolver.lastError.orEmpty()
        println("[CLOUD-SMOKE] NewPipe($videoId) -> ${if (np != null) "${np.codecLabel} ${np.bitrateKbps}kbps" else "NULL (err=$npErr)"}")

        // 2. Test direct IOS 20.10.4 /youtubei/v1/player
        val payload = """{"context":{"client":{"clientName":"IOS","clientVersion":"20.10.4","deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iOS","osVersion":"18.3.2","hl":"en","gl":"US"}},"videoId":"$videoId","contentCheckOk":true,"racyCheckOk":true}"""
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", InnerTubeClient.IOS_USER_AGENT)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        var directUrl: String? = null
        var directStatus: String? = null
        http.newCall(req).execute().use { resp ->
            assertEquals("InnerTube /player should return HTTP 200", 200, resp.code)
            val body = resp.body?.string().orEmpty()
            directStatus = Regex("\"status\":\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
            val reason = Regex("\"reason\":\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
            val urlMatches = Regex("\"url\":\"(https://[^\"]+googlevideo\\.com[^\"]+)\"").findAll(body)
                .map { it.groupValues[1].replace("\\u0026", "&") }
                .toList()
            directUrl = urlMatches.firstOrNull { it.contains("mime=audio") } ?: urlMatches.firstOrNull()
            println("[CLOUD-SMOKE] Direct IOS 20.10.4($videoId) -> HTTP=${resp.code} status=$directStatus reason=$reason audioUrls=${urlMatches.size}")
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
            val isAzureBotBlock =
                (npErr.contains("SignInConfirmNotBotException") || npErr.contains("LOGIN_REQUIRED")) &&
                    directStatus == "LOGIN_REQUIRED"
            assertTrue(
                "Expected either a working stream or YouTube's Azure datacenter LOGIN_REQUIRED block, but got directStatus=$directStatus npErr=$npErr",
                isAzureBotBlock,
            )
            println("[CLOUD-SMOKE] Verified clean NewPipeExtractor + InnerTube network stack; Azure runner IP hit YouTube LOGIN_REQUIRED bot-check as expected on datacenter IPs.")
        }
    }

    @Test
    fun lyricsSanityFilterRejectsTruncatedStubs() {
        // Reproduces the exact 5-line "Jal main kahin" corrupt stub for a 5:26 song
        val badStub = List(5) { i ->
            LyricLine(timeMs = i * 2_000L, endMs = (i + 1) * 2_000L, text = "Jal main kahin")
        }
        assertFalse("Truncated repetitive stub must be rejected", LyricsRepository.isValidLyricsMatch(badStub, 326_000L))

        // Valid full-length synced lyrics covering > 35% of the song must pass
        val validLyrics = (0 until 14).map { i ->
            LyricLine(timeMs = 15_000L + i * 18_000L, endMs = 30_000L + i * 18_000L, text = "Distinct lyric line #$i")
        }
        assertTrue("Valid full-length lyrics must pass", LyricsRepository.isValidLyricsMatch(validLyrics, 326_000L))
    }

    @Test
    fun stripCreditHeaderLinesRemovesSongwriterCredits() {
        val raw = listOf(
            com.classical.clone.data.lyrics.LyricLine(0L, 4_000L, "Max Martin/Shellback/Taylor Swift"),
            com.classical.clone.data.lyrics.LyricLine(5_000L, 9_000L, "I heard you calling on the megaphone"),
            com.classical.clone.data.lyrics.LyricLine(9_000L, 14_000L, "You wanna see me all alone"),
            com.classical.clone.data.lyrics.LyricLine(14_000L, 19_000L, "As legend has it you"),
        )
        val cleaned = com.classical.clone.data.lyrics.LyricsRepository.stripCreditHeaderLines(
            lines = raw,
            title = "The Fate of Ophelia",
            artist = "Taylor Swift",
        )
        assertEquals("I heard you calling on the megaphone", cleaned.first().text)
        assertEquals(3, cleaned.size)
    }

    @Test
    fun ttmlParserExtractsBackgroundVocalsAndTranslations() {
        val sampleTtml = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <body><div>
                <p begin="00:05.000" end="00:09.000">
                  <span begin="00:05.000" end="00:07.000">Main </span>
                  <span begin="00:07.000" end="00:08.500">line</span>
                  <span ttm:role="x-bg">(echo vocal)</span>
                  <span ttm:role="x-translation">Translated meaning</span>
                </p>
              </div></body>
            </tt>
        """.trimIndent()
        val parsed = com.classical.clone.data.lyrics.TtmlParser.parse(sampleTtml)
        assertEquals(1, parsed.size)
        assertEquals("Main line", parsed.first().text)
        assertEquals("(echo vocal)", parsed.first().bgText)
        assertEquals("Translated meaning", parsed.first().subText)
    }
}
