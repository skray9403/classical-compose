package com.classical.clone.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Bundle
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
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.classical.clone.MainActivity
import com.classical.clone.R
import com.classical.clone.data.db.ClassicalDatabase
import com.classical.clone.data.db.FavoriteTrackEntity
import com.classical.clone.data.lyrics.LyricsRepository
import com.classical.clone.data.prefs.ClassicalPreferences
import com.classical.clone.data.remote.InnerTubeClient
import com.classical.clone.widget.ClassicalNowPlayingWidget
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Pure Android Media3 MediaLibraryService modeled on PixelMusic's MusicService (GPL-3.0)
 * + Laya's googlevideo c=/cver= header-matching interceptor & ChunkedDataSource (GPL-3.0)
 * + Android 14+ Bit-Perfect USB DAC mixer hook (LGPL-3.0)
 * + Wave 4: Home-Screen Widget transport/updates, Notification Favorite button, Room-backed Browse Tree.
 */
@OptIn(UnstableApi::class)
class ClassicalMediaService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private lateinit var bitPerfectMixer: BitPerfectMixerController
    private val audioDsp = AudioDspController()
    @Volatile private var latestDspConfig = DspConfig()
    @Volatile private var favoriteIds: Set<String> = emptySet()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var widgetArtJob: Job? = null
    private var lastWidgetArtUri: String? = null
    private var lastWidgetArtBitmap: Bitmap? = null

    private val db by lazy { ClassicalDatabase.getInstance(applicationContext) }
    private val dao by lazy { db.dao() }
    private val imageLoader by lazy { ImageLoader(applicationContext) }

    companion object {
        const val ROOT_ID = "classical_root"
        const val NODE_PLAYLISTS = "classical_playlists"
        const val NODE_FAVORITES = "classical_favorites"
        const val NODE_RECENT = "classical_recent"
        const val NODE_PLAYLIST_PREFIX = "classical_playlist:"

        const val ACTION_WIDGET_PLAY_PAUSE = "com.classical.clone.action.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.classical.clone.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.classical.clone.action.WIDGET_PREV"

        const val CUSTOM_CMD_TOGGLE_FAVORITE = "com.classical.clone.cmd.TOGGLE_FAVORITE"
        private val FAVORITE_SESSION_COMMAND = SessionCommand(CUSTOM_CMD_TOGGLE_FAVORITE, Bundle.EMPTY)
    }

    override fun onCreate() {
        super.onCreate()
        LosslessOutputMonitor.init(applicationContext)
        LyricsRepository.initDiskCache(applicationContext)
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

        // Re-apply optional DSP + refresh notification custom favorite button + home widget
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioDsp.apply(audioSessionId, latestDspConfig)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                pushWidgetUpdate()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                refreshCustomNotificationLayout()
                pushWidgetUpdate()
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                refreshCustomNotificationLayout()
                pushWidgetUpdate()
            }
        })

        // Observe favorites for Android 13+ notification heart button state
        serviceScope.launch {
            dao.observeFavoriteIds().collect { ids ->
                favoriteIds = ids.toSet()
                refreshCustomNotificationLayout()
            }
        }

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

        refreshCustomNotificationLayout()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                if (::player.isInitialized) {
                    if (player.isPlaying) {
                        player.pause()
                    } else if (player.mediaItemCount > 0) {
                        player.play()
                    } else {
                        launchMainActivity()
                    }
                    pushWidgetUpdate()
                }
                return START_NOT_STICKY
            }
            ACTION_WIDGET_NEXT -> {
                if (::player.isInitialized && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    pushWidgetUpdate()
                }
                return START_NOT_STICKY
            }
            ACTION_WIDGET_PREV -> {
                if (::player.isInitialized) {
                    if (player.currentPosition > 3_000L || !player.hasPreviousMediaItem()) {
                        player.seekTo(0L)
                    } else {
                        player.seekToPreviousMediaItem()
                    }
                    pushWidgetUpdate()
                }
                return START_NOT_STICKY
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun launchMainActivity() {
        val open = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(open) }
    }

    private fun buildFavoriteButton(): CommandButton {
        val curId = if (::player.isInitialized) player.currentMediaItem?.mediaId else null
        val isFav = curId != null && favoriteIds.contains(curId)
        return CommandButton.Builder()
            .setDisplayName(if (isFav) "Remove Favorite" else "Favorite")
            .setIconResId(if (isFav) R.drawable.ic_player_favorite_fill else R.drawable.ic_player_favorite_empty)
            .setSessionCommand(FAVORITE_SESSION_COMMAND)
            .setEnabled(curId != null)
            .build()
    }

    private fun refreshCustomNotificationLayout() {
        val session = mediaLibrarySession ?: return
        runCatching {
            session.setCustomLayout(ImmutableList.of(buildFavoriteButton()))
        }
    }

    private fun pushWidgetUpdate() {
        if (!::player.isInitialized) return
        val item = player.currentMediaItem
        val meta = item?.mediaMetadata
        val title = meta?.title?.toString().orEmpty().ifBlank { "Not Playing" }
        val artist = meta?.artist?.toString().orEmpty().ifBlank { "Tap to open Classical" }
        val isPlaying = player.isPlaying
        val artUri = meta?.artworkUri?.toString()

        if (artUri.isNullOrBlank()) {
            lastWidgetArtUri = null
            lastWidgetArtBitmap = null
            ClassicalNowPlayingWidget.updateWidgets(applicationContext, title, artist, isPlaying, null)
            return
        }

        if (artUri == lastWidgetArtUri && lastWidgetArtBitmap != null) {
            ClassicalNowPlayingWidget.updateWidgets(applicationContext, title, artist, isPlaying, lastWidgetArtBitmap)
            return
        }

        // Push text/play state immediately, then load artwork asynchronously
        ClassicalNowPlayingWidget.updateWidgets(applicationContext, title, artist, isPlaying, lastWidgetArtBitmap)
        widgetArtJob?.cancel()
        widgetArtJob = serviceScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(applicationContext)
                        .data(artUri)
                        .size(256)
                        .allowHardware(false)
                        .build()
                    val result = imageLoader.execute(req)
                    ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                }.getOrNull()
            }
            if (bmp != null) {
                lastWidgetArtUri = artUri
                lastWidgetArtBitmap = bmp
                ClassicalNowPlayingWidget.updateWidgets(applicationContext, title, artist, player.isPlaying, bmp)
            }
        }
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
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val base = super.onConnect(session, controller)
            val sessionCommands = base.availableSessionCommands.buildUpon()
                .add(FAVORITE_SESSION_COMMAND)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(base.availablePlayerCommands)
                .setCustomLayout(ImmutableList.of(buildFavoriteButton()))
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == CUSTOM_CMD_TOGGLE_FAVORITE) {
                val curItem = if (::player.isInitialized) player.currentMediaItem else null
                val trackId = curItem?.mediaId
                if (!trackId.isNullOrBlank()) {
                    val meta = curItem.mediaMetadata
                    val title = meta.title?.toString().orEmpty()
                    val artist = meta.artist?.toString().orEmpty()
                    val art = meta.artworkUri?.toString()
                    serviceScope.launch(Dispatchers.IO) {
                        if (dao.isFavoriteTrack(trackId)) {
                            dao.deleteFavorite(trackId)
                        } else {
                            dao.upsertFavorite(
                                FavoriteTrackEntity(
                                    trackId = trackId,
                                    title = title,
                                    artist = artist,
                                    artworkUri = art,
                                ),
                            )
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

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
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch(Dispatchers.IO) {
                val items: List<MediaItem> = runCatching {
                    when {
                        parentId == ROOT_ID -> listOf(
                            browsableNode(NODE_PLAYLISTS, "Your playlists"),
                            browsableNode(NODE_FAVORITES, "Favorites"),
                            browsableNode(NODE_RECENT, "Recently played"),
                        )
                        parentId == NODE_PLAYLISTS -> dao.getAllUserPlaylists().map { pl ->
                            MediaItem.Builder()
                                .setMediaId("$NODE_PLAYLIST_PREFIX${pl.playlistId}")
                                .setMediaMetadata(
                                    MediaMetadata.Builder()
                                        .setTitle(pl.name)
                                        .setArtworkUri(pl.artworkUri?.let(Uri::parse))
                                        .setIsBrowsable(true)
                                        .setIsPlayable(false)
                                        .build(),
                                )
                                .build()
                        }
                        parentId.startsWith(NODE_PLAYLIST_PREFIX) -> {
                            val pid = parentId.removePrefix(NODE_PLAYLIST_PREFIX)
                            dao.getTracksForPlaylist(pid).map { t ->
                                playableItem(t.trackId, t.title, t.artist, t.album, t.artworkUri)
                            }
                        }
                        parentId == NODE_FAVORITES -> dao.getAllFavoriteTracks().map { f ->
                            playableItem(f.trackId, f.title, f.artist, "", f.artworkUri)
                        }
                        parentId == NODE_RECENT -> dao.getAllRecentTracks().take(30).map { r ->
                            playableItem(r.trackId, r.title, r.artist, r.album, r.artworkUri)
                        }
                        else -> emptyList()
                    }
                }.getOrDefault(emptyList())
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
            }
            return future
        }

        private fun browsableNode(id: String, title: String): MediaItem =
            MediaItem.Builder()
                .setMediaId(id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build(),
                )
                .build()

        private fun playableItem(
            id: String,
            title: String,
            artist: String,
            album: String,
            artworkUri: String?,
        ): MediaItem = MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album.takeIf { it.isNotBlank() })
                    .setArtworkUri(artworkUri?.let(Uri::parse))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build(),
            )
            .build()
    }
}
