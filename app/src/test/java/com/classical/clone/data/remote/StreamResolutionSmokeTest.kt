package com.classical.clone.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * Cloud-side integration smoke test executed on GitHub Actions CI before APK build.
 * Resolves real tracks through InnerTubeClient (Tier 1 + Tier 2 NewPipe failsafe)
 * and verifies that googlevideo.com actually serves real audio bytes (HTTP 206/200).
 */
class StreamResolutionSmokeTest {

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun assertPlayableRange(label: String, stream: ResolvedStream) {
        val headers = InnerTubeClient.headersForStreamUrl(stream.url)
        val reqBuilder = Request.Builder()
            .url(stream.url)
            .header("Range", "bytes=0-4095")
        for ((k, v) in headers) {
            reqBuilder.header(k, v)
        }
        http.newCall(reqBuilder.build()).execute().use { resp ->
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            println("[CLOUD-SMOKE] $label -> client=${stream.clientName} codec=${stream.codecLabel} ${stream.bitrateKbps}kbps HTTP=${resp.code} bytes=${bytes.size}")
            assertTrue(
                "$label expected HTTP 206/200 but got ${resp.code}",
                resp.code == 206 || resp.code == 200,
            )
            assertTrue(
                "$label expected >= 1024 audio bytes but got ${bytes.size}",
                bytes.size >= 1024,
            )
        }
    }

    @Test
    fun resolvesAndStreamsRealTracksOnCloud() = runBlocking {
        val daylight = InnerTubeClient.resolveStream("ppqxBjkziqo")
        assertNotNull("InnerTubeClient (Tier 1 + NewPipe) failed to resolve Daylight (ppqxBjkziqo)", daylight)
        assertPlayableRange("Daylight (InnerTubeClient)", daylight!!)

        val jalPari = InnerTubeClient.resolveStream("dquOyC2O0J8")
        assertNotNull("InnerTubeClient (Tier 1 + NewPipe) failed to resolve Jal Pari (dquOyC2O0J8)", jalPari)
        assertPlayableRange("Jal Pari (InnerTubeClient)", jalPari!!)
    }

    @Test
    fun newPipeFailsafeResolvesAndStreamsOnCloud() = runBlocking {
        val np = NewPipeStreamResolver.resolve("ppqxBjkziqo")
        assertNotNull("NewPipeStreamResolver failsafe returned null for Daylight (ppqxBjkziqo)", np)
        assertPlayableRange("Daylight (NewPipe Failsafe)", np!!)
    }
}
