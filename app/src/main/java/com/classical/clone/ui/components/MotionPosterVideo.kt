package com.classical.clone.ui.components

import android.graphics.Matrix
import android.util.Log
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.classical.clone.service.MediaCacheProvider
import com.classical.clone.ui.theme.AppleMusicTokens

/**
 * Lightweight, muted, seamlessly looping Apple Music motion poster video surface.
 * Uses TextureView (so Compose clipping, alpha masking, and BlendMode.DstIn feathering work
 * without SurfaceView punch-through). Lets ExoPlayer own TextureView.surfaceTextureListener
 * exclusively (never overwriting it!), applies center-crop before reveal, and notifies callers
 * once the first hardware frame is live so static cover art crossfades out smoothly.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MotionPosterVideo(
    videoUrl: String,
    isActive: Boolean,
    onFirstFrameRendered: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var firstFrameRendered by remember(videoUrl) { mutableStateOf(false) }
    var videoWidth by remember(videoUrl) { mutableStateOf(0) }
    var videoHeight by remember(videoUrl) { mutableStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(firstFrameRendered) {
        onFirstFrameRendered(firstFrameRendered)
    }

    val currentIsActive by rememberUpdatedState(isActive)

    val player = remember(context) {
        val cacheFactory = MediaCacheProvider.buildMotionPosterCacheFactory(context)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory))
            .build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    LaunchedEffect(videoUrl) {
        firstFrameRendered = false
        player.setMediaItem(MediaItem.Builder().setUri(videoUrl).setCustomCacheKey(MediaCacheProvider.canonicalCacheKey(videoUrl)).build())
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.playWhenReady = isActive
        player.prepare()
        if (isActive) {
            player.play()
        }
    }

    LaunchedEffect(isActive) {
        player.playWhenReady = isActive
        if (isActive) {
            textureViewRef?.let { tv ->
                player.setVideoTextureView(tv)
                if (videoWidth > 0 && videoHeight > 0) {
                    applyCenterCrop(tv, videoWidth, videoHeight)
                }
            }
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            } else if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        } else {
            player.pause()
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                textureViewRef?.let { tv ->
                    if (videoWidth > 0 && videoHeight > 0) {
                        applyCenterCrop(tv, videoWidth, videoHeight)
                    }
                }
                Log.d("MotionPosterVideo", "First frame rendered (${videoWidth}x${videoHeight}) active=$currentIsActive")
                firstFrameRendered = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    textureViewRef?.let { tv -> applyCenterCrop(tv, videoSize.width, videoSize.height) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w("MotionPosterVideo", "Motion poster playback failed: ${error.message}")
                firstFrameRendered = false
            }
        }
        player.addListener(listener)
        onDispose {
            onFirstFrameRendered(false)
            player.removeListener(listener)
            player.clearVideoTextureView(textureViewRef)
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                isOpaque = false
                textureViewRef = this
                player.setVideoTextureView(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    if (videoWidth > 0 && videoHeight > 0) {
                        applyCenterCrop(this, videoWidth, videoHeight)
                    }
                }
            }
        },
        update = { tv ->
            textureViewRef = tv
            if (videoWidth > 0 && videoHeight > 0) {
                applyCenterCrop(tv, videoWidth, videoHeight)
            }
        },
        modifier = modifier,
    )
}

private fun applyCenterCrop(view: TextureView, videoW: Int, videoH: Int) {
    val viewW = view.width.toFloat()
    val viewH = view.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return

    val videoRatio = videoW.toFloat() / videoH.toFloat()
    val viewRatio = viewW / viewH
    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    view.setTransform(matrix)
}
