package com.classical.clone.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer

/**
 * Lightweight, muted, seamlessly looping Apple Music motion poster video surface.
 * Uses TextureView (so Compose clipping, alpha masking, and graphicsLayer transforms work cleanly
 * without SurfaceView punch-through artifacts), applies center-crop BEFORE first-frame reveal so
 * there is zero aspect-ratio jump, and notifies callers when the first hardware frame is live so
 * the static cover underneath can crossfade out smoothly.
 */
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

    val videoAlpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "motionPosterAlpha",
    )

    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    LaunchedEffect(videoUrl) {
        firstFrameRendered = false
        player.setMediaItem(MediaItem.fromUri(videoUrl))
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
            if (player.playbackState == Player.STATE_ENDED) {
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
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        if (videoWidth > 0 && videoHeight > 0) {
                            applyCenterCrop(this@apply, videoWidth, videoHeight)
                        }
                        if (isActive) {
                            player.playWhenReady = true
                            player.play()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        if (videoWidth > 0 && videoHeight > 0) {
                            applyCenterCrop(this@apply, videoWidth, videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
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
        modifier = modifier.graphicsLayer { alpha = videoAlpha },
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
