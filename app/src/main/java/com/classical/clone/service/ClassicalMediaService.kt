package com.classical.clone.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.classical.clone.MainActivity
import com.classical.clone.data.prefs.ClassicalPreferences
import com.classical.clone.data.remote.InnerTubeClient
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Pure Android Media3 MediaLibraryService modeled on PixelMusic's MusicService (GPL-3.0)
 * + Laya's googlevideo c=/cver= header-matching interceptor & ChunkedDataSource (GPL-3.0)
 * + Android 14+ Bit-Perfect USB DAC mixer hook (LGPL-3.0).
 */
@OptIn(UnstableApi::class)
class ClassicalMediaService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var bitPerfectMixer: BitPerfectMixerController
    private val audioDsp = AudioDspController()
    @Volatile private var latestDspConfig = DspConfig()
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val ROOT_ID = "classical_root"
        const val NODE_FEATURED = "classical_featured"
    }

    override fun onCreate() {
        super.onCreate()
        LosslessOutputMonitor.init(applicationContext)
        bitPerfectMixer = BitPerfectMixerController(applicationContext)

        // Match exact minting client headers (c=/cver=) on every googlevideo.com request & redirect
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .addInterceptor { chain ->
                val orig = chain.request()
                val host = orig.url.host
                if (host.contains("googlevideo.com", ignoreCase = true) || host.contains("youtube.com", ignoreCase = true)) {
                    val headers = InnerTubeClient.headersForStreamUrl(orig.url.toString())
                    val builder = orig.newBuilder()
                        .removeHeader("User-Agent")
                        .removeHeader("Origin")
                        .removeHeader("Referer")
                    for ((k, v) in headers) {
                        builder.header(k, v)
                    }
                    chain.proceed(builder.build())
                } else {
                    chain.proceed(orig)
                }
            }
            .build()

        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
        val chunkedHttpFactory = ChunkedDataSource.Factory(httpFactory, chunkBytes = 1024L * 1024L)
        val cachedHttpFactory = MediaCacheProvider.buildCacheDataSourceFactory(this, chunkedHttpFactory)
        val dataSourceFactory = DefaultDataSource.Factory(this, cachedHttpFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Custom RenderersFactory: integer PCM (enableFloatOutput = false) + pre-AudioTrack bit-perfect mixer hook
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                val baseSink = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(false)
                    .build()
                return BitPerfectHookAudioSink(baseSink) { inputFormat ->
                    val bits = pcmBitsFromFormat(inputFormat)
                    val pinnedUsb = bitPerfectMixer.prepareForFormat(
                        sampleRateHz = inputFormat.sampleRate,
                        sourceBits = bits,
                        channelCount = inputFormat.channelCount,
                    )
                    mainHandler.post {
                        if (::player.isInitialized) {
                            runCatching { player.setPreferredAudioDevice(pinnedUsb) }
                        }
                    }
                }
            }
        }

        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        // Re-apply optional DSP (10-band EQ / Sound Check) whenever audioSessionId changes; stays released when Off
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioDsp.apply(audioSessionId, latestDspConfig)
            }
        })

        // Observe Bit-Perfect USB DAC & optional DSP settings live from DataStore
        val prefs = ClassicalPreferences(applicationContext)
        serviceScope.launch {
            prefs.settingsFlow
                .map { it.bitPerfectUsbDacEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    bitPerfectMixer.enabled = enabled
                    if (!enabled) {
                        runCatching { player.setPreferredAudioDevice(null) }
                    }
                }
        }
        serviceScope.launch {
            prefs.settingsFlow
                .map { DspConfig(it.eqEnabled, it.eqBandsDb, it.soundCheckEnabled) }
                .distinctUntilChanged()
                .collect { dspCfg ->
                    latestDspConfig = dspCfg
                    mainHandler.post {
                        if (::player.isInitialized) {
                            audioDsp.apply(player.audioSessionId, dspCfg)
                        }
                    }
                }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(CoilBitmapLoader(applicationContext, serviceScope))
            .build()
    }

    private fun pcmBitsFromFormat(format: Format): Int = when (format.pcmEncoding) {
        C.ENCODING_PCM_16BIT -> 16
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN -> 32
        else -> 24
    }

    private class BitPerfectHookAudioSink(
        private val delegate: AudioSink,
        private val onBeforeConfigure: (Format) -> Unit,
    ) : AudioSink by delegate {
        override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
            onBeforeConfigure(inputFormat)
            delegate.configure(inputFormat, specifiedBufferSize, outputChannels)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaLibrarySession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        // Cancel scope FIRST so no in-flight settingsFlow emission re-engages bit-perfect during teardown
        serviceScope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
        audioDsp.release()
        if (::bitPerfectMixer.isInitialized) {
            bitPerfectMixer.release()
        }
        if (::player.isInitialized) {
            runCatching { player.setPreferredAudioDevice(null) }
        }
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Classical")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items = when (parentId) {
                ROOT_ID -> listOf(
                    MediaItem.Builder()
                        .setMediaId(NODE_FEATURED)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle("Featured Tracks")
                                .setIsBrowsable(true)
                                .setIsPlayable(false)
                                .build(),
                        )
                        .build(),
                )
                NODE_FEATURED -> emptyList()
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }
    }
}
