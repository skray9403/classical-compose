package com.classical.clone.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import coil.request.ImageRequest
import coil.size.Precision
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.stateDescription
import com.classical.clone.RadioUiState
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.PlayerArtworkStyle
import com.classical.clone.data.PlayerTabMode
import com.classical.clone.data.RepeatMode
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalContextMenu
import com.classical.clone.ui.components.ClassicalContextMenuDivider
import com.classical.clone.ui.components.ClassicalContextMenuItem
import com.classical.clone.ui.components.ClassicalQuickAction
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.SweptLyricsPanel
import com.classical.clone.data.remote.AppleMotionPosterClient
import com.classical.clone.data.remote.MotionPosterResult
import com.classical.clone.ui.components.MotionPosterVideo
import com.classical.clone.ui.components.rememberExtractedBackdropPalette
import com.classical.clone.ui.components.formatTimecode
import com.classical.clone.ui.theme.AppleMusicTokens
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleOut
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.classical.clone.ui.components.classicalPressScale
import com.classical.clone.ui.components.classicalRowPress
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlin.math.pow
import androidx.compose.runtime.derivedStateOf
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.theme.LocalClassicalStyleTokens

// Exact 64.0dp Mini-Player docked directly above the 80dp bottom nav bar, with 1:1 drag-up gesture
@Composable
fun ClassicalMiniPlayer(
    playback: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit = {},
    overrideContainerColor: Color? = null,
    overrideOnDark: Boolean = false,
    onDragUpDelta: (Float) -> Unit = {},
    onDragUpEnd: (Float) -> Unit = {},
    onDragUpCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 56.dp.toPx() }
    var horizontalDragPx by remember { mutableFloatStateOf(0f) }
    val animatedHorizontalOffset by animateFloatAsState(
        targetValue = horizontalDragPx,
        animationSpec = ClassicalMotion.crispSpring(),
        label = "miniHorizontalSwipe",
    )
    val animatedBg by animateColorAsState(
        targetValue = overrideContainerColor ?: styleTokens.miniPlayerContainerColor,
        animationSpec = tween(260),
        label = "miniPlayerBg",
    )
    val useLightTextOnTint = overrideContainerColor != null && overrideOnDark
    val primaryTint by animateColorAsState(
        targetValue = if (useLightTextOnTint) Color.White else colors.labelPrimary,
        animationSpec = tween(220),
        label = "miniPrimaryTint",
    )
    val secondaryTint by animateColorAsState(
        targetValue = if (useLightTextOnTint) Color.White.copy(alpha = 0.72f) else colors.labelSecondary,
        animationSpec = tween(220),
        label = "miniSecondaryTint",
    )
    val miniShape = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_CLASSICAL) {
        RoundedCornerShape(0.dp)
    } else {
        RoundedCornerShape(topStart = styleTokens.miniPlayerCornerRadius, topEnd = styleTokens.miniPlayerCornerRadius)
    }
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrev by rememberUpdatedState(onPrev)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(miniShape)
            .background(animatedBg)
            .pointerInput(swipeThresholdPx) {
                val tracker = VelocityTracker()
                var lockAxis = 0 // 0=undecided, 1=horizontal, 2=vertical
                val axisLockSlop = viewConfiguration.touchSlop.coerceAtLeast(10f)
                var accumX = 0f
                var accumY = 0f
                detectDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        lockAxis = 0
                        accumX = 0f
                        accumY = 0f
                        horizontalDragPx = 0f
                    },
                    onDrag = { change, dragAmount ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        if (lockAxis == 0 && (abs(accumX) > axisLockSlop || abs(accumY) > axisLockSlop)) {
                            lockAxis = if (abs(accumX) > abs(accumY) * 1.15f) 1 else 2
                        }
                        if (lockAxis == 1) {
                            change.consume()
                            horizontalDragPx = (horizontalDragPx + dragAmount.x * 0.55f).coerceIn(-swipeThresholdPx * 1.4f, swipeThresholdPx * 1.4f)
                        } else if (lockAxis == 2) {
                            onDragUpDelta(dragAmount.y)
                        }
                    },
                    onDragEnd = {
                        if (lockAxis == 1) {
                            if (horizontalDragPx <= -swipeThresholdPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnNext()
                            } else if (horizontalDragPx >= swipeThresholdPx) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnPrev()
                            }
                            horizontalDragPx = 0f
                        } else if (lockAxis == 2) {
                            val velY = tracker.calculateVelocity().y
                            onDragUpEnd(velY)
                        }
                        lockAxis = 0
                    },
                    onDragCancel = {
                        if (lockAxis == 2) onDragUpCancel()
                        horizontalDragPx = 0f
                        lockAxis = 0
                    },
                )
            },
    ) {
        if (!useLightTextOnTint) {
            ClassicalDivider(startIndent = 0.dp)
        } else {
            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.14f))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(styleTokens.miniPlayerHeight)
                .classicalRowPress(
                    targetScale = 0.985f,
                    highlightColor = primaryTint,
                    haptic = true,
                    onClick = onExpand,
                )
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val miniCanonicalArt = remember(track.id, track.artwork) {
                val hasAppleCover = track.artwork.uri?.contains("mzstatic.com", ignoreCase = true) == true
                val cached = if (hasAppleCover) null else AppleMotionPosterClient.peekCached(
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    albumId = track.recordingId,
                )?.canonicalArtworkUrl
                if (!cached.isNullOrBlank() && cached != track.artwork.uri) {
                    track.artwork.copy(uri = cached)
                } else {
                    track.artwork
                }
            }
            val artSize = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_CLASSICAL) 48.dp else 44.dp
            ClassicalArtwork(
                palette = miniCanonicalArt,
                modifier = Modifier
                    .size(artSize)
                    .graphicsLayer { translationX = animatedHorizontalOffset * 0.35f },
                shape = RoundedCornerShape(6.dp),
                monogramSizeSp = 15,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = animatedHorizontalOffset },
            ) {
                Text(
                    text = track.title,
                    style = typo.subhead,
                    color = primaryTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artists.ifBlank { track.composerName },
                    style = typo.footnote,
                    color = secondaryTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ClassicalPressIconButton(onClick = onTogglePlay, modifier = Modifier.size(48.dp), haptic = true) {
                AnimatedContent(
                    targetState = playback.isPlaying,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.82f, animationSpec = tween(140)) + fadeIn(tween(140))) togetherWith
                            (scaleOut(targetScale = 0.82f, animationSpec = tween(110)) + fadeOut(tween(110)))
                    },
                    label = "miniPlayPauseIcon",
                ) { playing ->
                    Icon(
                        painter = painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = primaryTint,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            ClassicalPressIconButton(onClick = onNext, modifier = Modifier.size(48.dp), haptic = true) {
                Icon(
                    painter = painterResource(R.drawable.ic_forward_small),
                    contentDescription = "Next track",
                    tint = primaryTint,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

// Full-screen Now Playing overlay matching Apple Music Classical v4.1 (no volume slider, exact DEX springs & tokens)
@Composable
fun ExpandedNowPlayingOverlay(
    playback: PlaybackUiState,
    tabMode: PlayerTabMode,
    isFavorite: Boolean,
    canOpenAlbum: Boolean = false,
    animatedArtEnabled: Boolean = true,
    playerArtworkStyle: PlayerArtworkStyle = PlayerArtworkStyle.FULL_BLEED,
    expandFractionProvider: () -> Float = { 1f },
    onCollapse: () -> Unit,
    onSheetDragDelta: (Float) -> Unit,
    onSheetDragEnd: (Float) -> Unit,
    onSheetDragCancel: () -> Unit,
    onToggleMode: (PlayerTabMode) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onAddToPlaylist: (MovementTrack) -> Unit = {},
    onSaveQueueAsPlaylist: (String, List<MovementTrack>) -> Unit = { _, _ -> },
    radioState: RadioUiState = RadioUiState(),
    onStartTrackRadio: (MovementTrack) -> Unit = {},
    onToggleRadioInfinity: () -> Unit = {},
    onRetryRadioRefill: () -> Unit = {},
    onStopRadio: () -> Unit = {},
    isTrackDownloaded: Boolean = false,
    isTrackDownloading: Boolean = false,
    offlineLyricsResolver: (String) -> com.classical.clone.data.lyrics.LyricsFetchResult? = { null },
    onOpenArtist: (MovementTrack) -> Unit = {},
    onOpenAlbum: (MovementTrack) -> Unit = {},
    onToggleDownload: (MovementTrack) -> Unit = {},
    onNavigateFromPlayer: (ClassicalRoute) -> Unit,
    onCanonicalArtworkResolved: (String, String) -> Unit = { _, _ -> },
    overrideMiniContainerColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    if (showSaveQueueDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Save queue as playlist",
            confirmLabel = "Save",
            onDismiss = { showSaveQueueDialog = false },
            onConfirm = { name ->
                showSaveQueueDialog = false
                if (playback.queue.isNotEmpty()) {
                    onSaveQueueAsPlaylist(name, playback.queue)
                }
            },
        )
    }

    // Exact DEX artwork_scale_animation (Lsu2;->b): State<Float> read ONLY in GPU graphicsLayer (0 recompositions)
    val artworkScaleState = animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "artwork_scale_animation",
    )

    val dragGestureModifier = Modifier.pointerInput(Unit) {
        val tracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = { tracker.resetTracking() },
            onVerticalDrag = { change, dragAmount ->
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                onSheetDragDelta(dragAmount)
            },
            onDragEnd = {
                val velY = tracker.calculateVelocity().y
                onSheetDragEnd(velY)
            },
            onDragCancel = { onSheetDragCancel() },
        )
    }

    // Exact Apple Music Classical video fade curves (1000150148.mp4 1.25s-1.50s & 4.50s-4.75s)
    // Metadata & transport stay visible down into the bottom third, fading cleanly right before landing
    val metaAlphaProvider = { ((expandFractionProvider() - 0.14f) / 0.28f).coerceIn(0f, 1f) }
    val controlsAlphaProvider = { ((expandFractionProvider() - 0.10f) / 0.26f).coerceIn(0f, 1f) }
    val miniVeilAlphaProvider = { ((0.24f - expandFractionProvider()) / 0.22f).coerceIn(0f, 1f) }
    val miniContentAlphaProvider = { ((0.14f - expandFractionProvider()) / 0.14f).coerceIn(0f, 1f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(0xFF101014)),
    ) {
        val overlayMaxWidth = maxWidth
        val overlayMaxHeight = maxHeight
        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val context = LocalContext.current

        // Single synchronized GPU progress clock (State<Float> read ONLY inside graphicsLayer -> 0 recompositions/frame!)
        val compactProgressState = animateFloatAsState(
            targetValue = if (tabMode == PlayerTabMode.ARTWORK) 0f else 1f,
            animationSpec = ClassicalMotion.spatialDefault(),
            label = "sharedArtCompactProgress",
        )
        val artworkCornerShape = remember { RoundedCornerShape(AppleMusicTokens.PlayerArtworkCornerRadius) }
        var lastOverlayMode by remember { mutableStateOf(PlayerTabMode.INFO) }
        var lyricsControlsVisible by remember { mutableStateOf(true) }
        var lyricsInteractionNonce by remember { mutableStateOf(0) }
        LaunchedEffect(tabMode) {
            if (tabMode != PlayerTabMode.ARTWORK) {
                lastOverlayMode = tabMode
            }
            if (tabMode != PlayerTabMode.INFO) {
                lyricsControlsVisible = true
            }
        }
        LaunchedEffect(tabMode, playback.isPlaying, lyricsControlsVisible, lyricsInteractionNonce) {
            if (tabMode == PlayerTabMode.INFO && playback.isPlaying && lyricsControlsVisible) {
                delay(3_500L)
                lyricsControlsVisible = false
            } else if (tabMode == PlayerTabMode.INFO && !playback.isPlaying) {
                lyricsControlsVisible = true
            }
        }

        var motionPoster by remember(track.id, animatedArtEnabled) {
            mutableStateOf(
                if (animatedArtEnabled && !track.isLocal) {
                    AppleMotionPosterClient.peekCached(
                        title = track.title,
                        artist = track.artists.ifBlank { track.composerName },
                        album = track.workTitle,
                        albumId = track.recordingId,
                    )
                } else {
                    null
                },
            )
        }
        LaunchedEffect(track.id, animatedArtEnabled) {
            val resolved = if (animatedArtEnabled && !track.isLocal) {
                AppleMotionPosterClient.resolve(
                    title = track.title,
                    artist = track.artists.ifBlank { track.composerName },
                    album = track.workTitle,
                    albumId = track.recordingId,
                )
            } else {
                null
            }
            motionPoster = resolved
            val canonicalArt = resolved?.canonicalArtworkUrl
            val hasAppleCover = track.artwork.uri?.contains("mzstatic.com", ignoreCase = true) == true
            if (!canonicalArt.isNullOrBlank() && !hasAppleCover && canonicalArt != track.artwork.uri) {
                onCanonicalArtworkResolved(track.id, canonicalArt)
            }
        }
        val activeHeroVideoUrl = motionPoster?.tallMp4Url ?: motionPoster?.squareMp4Url

        // Extract backdrop colors from the LIVE motion poster's preview frame when available,
        // so the background always matches the currently visible artwork (never stuck on an old cover).
        val effectiveBackdropArtwork = remember(track.artwork, motionPoster?.previewFrameUrl) {
            val preview = motionPoster?.previewFrameUrl
            if (!preview.isNullOrBlank()) track.artwork.copy(uri = preview) else track.artwork
        }
        val extractedPalette = rememberExtractedBackdropPalette(effectiveBackdropArtwork)
        val dominantBgColor by animateColorAsState(
            targetValue = extractedPalette.dominantDeep,
            animationSpec = tween(durationMillis = 550),
            label = "dominantBgColor",
        )
        val vibrantTopColor by animateColorAsState(
            targetValue = extractedPalette.vibrantTop,
            animationSpec = tween(durationMillis = 550),
            label = "vibrantTopColor",
        )
        val secondaryGlowColor by animateColorAsState(
            targetValue = extractedPalette.secondaryGlow,
            animationSpec = tween(durationMillis = 550),
            label = "secondaryGlowColor",
        )
        val scrimBottomColor by animateColorAsState(
            targetValue = extractedPalette.scrimBottom,
            animationSpec = tween(durationMillis = 550),
            label = "scrimBottomColor",
        )

        // Exact Apple Music presentation: full-bleed top hero ONLY when a live motion poster exists;
        // tracks without a motion poster stay in the crisp 1:1 rounded-square artwork card so there is
        // NEVER a static-cropped-to-motion framing jump!
        val isSheetExpanded by remember {
            derivedStateOf { expandFractionProvider() > 0.05f }
        }
        var motionVideoReady by remember(activeHeroVideoUrl) { mutableStateOf(false) }
        // Single-thumbnail invariant: streamed tracks with Animated Art ON stay in the single full-bleed
        // hero from Frame 0 (NEVER mounting the square card first and swapping mid-view!).
        val useFullBleedArt = playerArtworkStyle == PlayerArtworkStyle.FULL_BLEED &&
            animatedArtEnabled &&
            !track.isLocal &&
            activeHeroVideoUrl != null
        val fullBleedAlphaState = animateFloatAsState(
            targetValue = if (useFullBleedArt) 1f else 0f,
            animationSpec = tween(durationMillis = AppleMusicTokens.HeroCrossfadeMs),
            label = "fullBleedHeroAlpha",
        )
        val heroPosterVeilAlpha by animateFloatAsState(
            targetValue = if (activeHeroVideoUrl != null && motionVideoReady) 0f else 1f,
            animationSpec = tween(durationMillis = AppleMusicTokens.MotionVideoFadeInMs),
            label = "heroPosterVeilAlpha",
        )

        val infiniteTransition = rememberInfiniteTransition(label = "ambientBackdrop")
        val meshPhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Restart,
            ),
            label = "meshPhase",
        )
        val meshIntensityState = animateFloatAsState(
            targetValue = if (tabMode == PlayerTabMode.INFO || tabMode == PlayerTabMode.QUEUE) 0.48f else 0.32f,
            animationSpec = tween(durationMillis = 600),
            label = "meshIntensity",
        )
        val meshScrimAlphaState = animateFloatAsState(
            targetValue = if (tabMode == PlayerTabMode.INFO || tabMode == PlayerTabMode.QUEUE) 0.28f else 0.10f,
            animationSpec = tween(durationMillis = 400),
            label = "meshScrimAlpha",
        )

        // Apple Music extracted 3-lobe drifting ambient color-mesh backdrop (cached brushes, 0 per-frame allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(
                    Brush.verticalGradient(
                        0.0f to vibrantTopColor,
                        0.48f to dominantBgColor,
                        1.0f to scrimBottomColor,
                    ),
                )
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val r1 = maxOf(w, h) * 0.72f
                    val r2 = maxOf(w, h) * 0.68f
                    val r3 = maxOf(w, h) * 0.58f
                    val b1 = Brush.radialGradient(
                        colors = listOf(vibrantTopColor, Color.Transparent),
                        center = Offset.Zero,
                        radius = r1,
                    )
                    val b2 = Brush.radialGradient(
                        colors = listOf(secondaryGlowColor, Color.Transparent),
                        center = Offset.Zero,
                        radius = r2,
                    )
                    val b3 = Brush.radialGradient(
                        colors = listOf(dominantBgColor, Color.Transparent),
                        center = Offset.Zero,
                        radius = r3,
                    )
                    onDrawBehind {
                        if (animatedArtEnabled) {
                            val phase = meshPhaseState.value
                            val intensity = meshIntensityState.value
                            translate(
                                left = w * (0.28f + 0.24f * cos(phase)),
                                top = h * (0.24f + 0.16f * sin(phase)),
                            ) {
                                drawCircle(brush = b1, radius = r1, center = Offset.Zero, alpha = intensity)
                            }
                            translate(
                                left = w * (0.76f + 0.20f * sin(phase + 2.1f)),
                                top = h * (0.62f + 0.20f * cos(phase + 1.3f)),
                            ) {
                                drawCircle(brush = b2, radius = r2, center = Offset.Zero, alpha = intensity * 0.92f)
                            }
                            translate(
                                left = w * (0.35f + 0.28f * cos(phase * 0.5f + 4.0f)),
                                top = h * (0.86f + 0.10f * sin(phase + 3.2f)),
                            ) {
                                drawCircle(brush = b3, radius = r3, center = Offset.Zero, alpha = intensity * 0.85f)
                            }
                        }
                        drawRect(Color.Black.copy(alpha = meshScrimAlphaState.value))
                    }
                },
        ) {

            // Full-bleed edge-to-edge top hero (Apple Music Motion Poster + static fallback)
            // Uses BlendMode.DstIn alpha feathering so the bottom dissolves to 0% alpha with ZERO seam!
            if (useFullBleedArt) {
                val heroHeight = overlayMaxHeight * AppleMusicTokens.PlayerFullBleedHeightFraction
                val heroStaticUrl = motionPoster?.previewFrameUrl ?: track.artwork.uri
                val fullBleedRequest = remember(heroStaticUrl) {
                    ImageRequest.Builder(context)
                        .data(heroStaticUrl)
                        .crossfade(220)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(heroHeight)
                        .graphicsLayer {
                            val cpVal = compactProgressState.value
                            val cpRaw = (1f - expandFractionProvider()).coerceIn(0f, 1f)
                            val tabFade = ((0.35f - cpVal) / 0.35f).coerceIn(0f, 1f)
                            val dragFade = ((0.28f - cpRaw) / 0.28f).coerceIn(0f, 1f)
                            alpha = tabFade * dragFade * fullBleedAlphaState.value
                        },
                ) {
                    // MotionPosterVideo renders at alpha=1f underneath (zero HWUI TextureView deadlock, zero FBO!)
                    if (activeHeroVideoUrl != null) {
                        MotionPosterVideo(
                            videoUrl = activeHeroVideoUrl,
                            isActive = tabMode == PlayerTabMode.ARTWORK && isSheetExpanded,
                            onFirstFrameRendered = { motionVideoReady = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Static poster veil sits ON TOP and fades out smoothly only after frame 1 is live
                    if (!heroStaticUrl.isNullOrBlank() && heroPosterVeilAlpha > 0.005f) {
                        AsyncImage(
                            model = fullBleedRequest,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = heroPosterVeilAlpha },
                        )
                    }
                    // 6-stop chroma-preserving ease-out scrim (eliminates muddy brown band on light pastel covers)
                    val playerMidHue = lerp(vibrantTopColor, dominantBgColor, 0.55f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(0.58f)
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.22f to playerMidHue.copy(alpha = 0.14f),
                                    0.44f to playerMidHue.copy(alpha = 0.42f),
                                    0.66f to dominantBgColor.copy(alpha = 0.74f),
                                    0.86f to dominantBgColor.copy(alpha = 0.94f),
                                    1.00f to dominantBgColor,
                                ),
                            ),
                    )
                    // Subtle top status-bar legibility veil
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(statusBarTopDp + 44.dp)
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.34f),
                                    1.0f to Color.Transparent,
                                ),
                            ),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val cpRaw = (1f - expandFractionProvider()).coerceIn(0f, 1f)
                    alpha = (0.18f + 0.34f * compactProgressState.value + 0.48f * cpRaw).coerceIn(0f, 0.92f)
                }
                .background(Color.Black),
        )
        // Smooth ambient-to-MiniPlayer surface color morph over final 30% of collapse
        val overlayStyleTokens = LocalClassicalStyleTokens.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = miniVeilAlphaProvider() }
                .background(overrideMiniContainerColor ?: overlayStyleTokens.miniPlayerContainerColor),
        )
        // Seamless Mini-Player top 64dp strip fading in as artwork lands at (16dp, 8dp, 48dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = miniContentAlphaProvider() },
        ) {
            ClassicalDivider(startIndent = 0.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ClassicalDimens.MiniPlayerHeight)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = typo.subhead,
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artists.ifBlank { track.composerName },
                        style = typo.footnote,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = null,
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_forward_small),
                        contentDescription = null,
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .then(dragGestureModifier),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                )
            }

            // Synchronized Center Area: Compact Header (fixed 68dp overlay), Expanded Metadata & Info/Queue
            // ALL driven purely in GPU graphicsLayer via compactProgressState.value -> ZERO layout passes per frame!
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Pre-composed Compact Header (zero cold-start stall; parked offscreen in GPU when ARTWORK mode)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .height(68.dp)
                        .graphicsLayer {
                            val cpVal = compactProgressState.value
                            val hdrAlpha = ((cpVal - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            alpha = hdrAlpha * metaAlphaProvider()
                            translationY = if (cpVal <= 0.005f) -10000f else (1f - cpVal) * 44.dp.toPx()
                        }
                            .then(dragGestureModifier)
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    // Transparent 56dp hit target where the single persistent ClassicalArtwork glides & docks
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onToggleMode(tabMode) },
                            ),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = typo.subhead.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artists.ifBlank { track.composerName },
                            style = typo.footnote.copy(fontSize = 14.sp),
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TranslucentCircleAction(
                        onClick = onToggleFavorite,
                        contentDescription = "Favorite",
                    ) {
                        AnimatedFavoriteStarIcon(isFavorite = isFavorite)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box {
                        TranslucentCircleAction(
                            onClick = { showMoreMenu = true },
                            contentDescription = "More options",
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more),
                                contentDescription = "More options",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        PlayerOverflowMenu(
                            expanded = showMoreMenu && tabMode != PlayerTabMode.ARTWORK,
                            isFavorite = isFavorite,
                            canOpenAlbum = canOpenAlbum,
                            track = track,
                            isTrackDownloaded = isTrackDownloaded,
                            isTrackDownloading = isTrackDownloading,
                            canSaveQueue = playback.queue.isNotEmpty(),
                            isRadioActive = radioState.active,
                            onDismiss = { showMoreMenu = false },
                            onToggleFavorite = onToggleFavorite,
                            onAddToPlaylist = onAddToPlaylist,
                            onRequestSaveQueue = { showSaveQueueDialog = true },
                            onStartRadio = onStartTrackRadio,
                            onStopRadio = onStopRadio,
                            onOpenArtist = onOpenArtist,
                            onOpenAlbum = onOpenAlbum,
                            onToggleDownload = onToggleDownload,
                            onNavigateFromPlayer = onNavigateFromPlayer,
                        )
                    }
                }

                // Pre-composed Expanded Metadata block (glides smoothly up & fades into compact header, 0 recompositions/frame)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val cpVal = compactProgressState.value
                            val expMetaAlpha = ((0.62f - cpVal) / 0.62f).coerceIn(0f, 1f)
                            alpha = expMetaAlpha * metaAlphaProvider()
                            translationY = if (cpVal >= 0.995f) -10000f else -cpVal * 120.dp.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = ClassicalDimens.PlayerMetaSideMargin),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = typo.headlineBoldSerif.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 21.sp,
                                            lineHeight = 26.sp,
                                        ),
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = track.artists,
                                        style = typo.subhead,
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    brush = Brush.horizontalGradient(
                                                        0.0f to Color.Transparent,
                                                        0.03f to Color.Black,
                                                        0.86f to Color.Black,
                                                        1.0f to Color.Transparent,
                                                    ),
                                                    blendMode = BlendMode.DstIn,
                                                )
                                            }
                                            .basicMarquee(iterations = Int.MAX_VALUE),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                TranslucentCircleAction(
                                    onClick = onToggleFavorite,
                                    contentDescription = "Favorite",
                                ) {
                                    AnimatedFavoriteStarIcon(isFavorite = isFavorite)
                                }
                                Spacer(Modifier.width(8.dp))
                                Box {
                                    TranslucentCircleAction(
                                        onClick = { showMoreMenu = true },
                                        contentDescription = "More options",
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_more),
                                            contentDescription = "More options",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    PlayerOverflowMenu(
                                        expanded = showMoreMenu && tabMode == PlayerTabMode.ARTWORK,
                                        isFavorite = isFavorite,
                                        canOpenAlbum = canOpenAlbum,
                                        track = track,
                                        onDismiss = { showMoreMenu = false },
                                        onToggleFavorite = onToggleFavorite,
                                        isTrackDownloaded = isTrackDownloaded,
                                        isTrackDownloading = isTrackDownloading,
                                        canSaveQueue = playback.queue.isNotEmpty(),
                                        isRadioActive = radioState.active,
                                        onAddToPlaylist = onAddToPlaylist,
                                        onRequestSaveQueue = { showSaveQueueDialog = true },
                                        onStartRadio = onStartTrackRadio,
                                        onStopRadio = onStopRadio,
                                        onOpenArtist = onOpenArtist,
                                        onOpenAlbum = onOpenAlbum,
                                        onToggleDownload = onToggleDownload,
                                        onNavigateFromPlayer = onNavigateFromPlayer,
                                    )
                                }
                            }
                        Spacer(Modifier.height(26.dp))
                }

                // Fluid nested-scroll pull-down bridge: when Lyrics/Queue is at top, pulling down drags the player sheet 1:1
                val sheetPullDownNestedScroll = remember(onSheetDragDelta, onSheetDragEnd) {
                    var draggingSheet = false
                    object : NestedScrollConnection {
                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (draggingSheet && source == NestedScrollSource.UserInput && available.y < 0f) {
                                onSheetDragDelta(available.y)
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }

                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (source == NestedScrollSource.UserInput && available.y > 0f) {
                                draggingSheet = true
                                onSheetDragDelta(available.y)
                                return Offset(0f, available.y)
                            }
                            return Offset.Zero
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            if (draggingSheet) {
                                draggingSheet = false
                                onSheetDragEnd(available.y)
                                return available
                            }
                            return Velocity.Zero
                        }

                        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                            if (draggingSheet) {
                                draggingSheet = false
                                onSheetDragEnd(available.y)
                            }
                            return Velocity.Zero
                        }
                    }
                }

                // Pre-composed Info / Listening Guide / Queue panel: mounted once, zero 58ms cold-start stall on toggle!
                AnimatedContent(
                    targetState = lastOverlayMode,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(140)) togetherWith fadeOut(animationSpec = tween(100))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 68.dp)
                        .nestedScroll(sheetPullDownNestedScroll)
                        .graphicsLayer {
                            val cpVal = compactProgressState.value
                            val panelAlpha = ((cpVal - 0.30f) / 0.70f).coerceIn(0f, 1f)
                            alpha = panelAlpha * metaAlphaProvider()
                            translationY = if (cpVal <= 0.005f) 10000f else (1f - cpVal) * 120.dp.toPx()
                        },
                    label = "playerOverlayPanel",
                ) { mode ->
                        when (mode) {
                            PlayerTabMode.ARTWORK, PlayerTabMode.INFO -> {
                                SweptLyricsPanel(
                                    track = track,
                                    positionMs = playback.positionMs,
                                    offlineLyricsResolver = offlineLyricsResolver,
                                    isPlaying = playback.isPlaying,
                                    controlsVisible = lyricsControlsVisible,
                                    onRevealControls = {
                                        lyricsControlsVisible = true
                                        lyricsInteractionNonce++
                                    },
                                    onHideControls = {
                                        if (playback.isPlaying) lyricsControlsVisible = false
                                    },
                                    onToggleControls = {
                                        lyricsControlsVisible = !lyricsControlsVisible
                                        if (lyricsControlsVisible) lyricsInteractionNonce++
                                    },
                                    onSeek = onSeek,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                    PlayerTabMode.LISTENING_GUIDE -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(ClassicalDimens.ListeningGuideSegmentSpacing),
                        ) {
                            itemsIndexed(track.listeningGuide, key = { _, s -> s.id }) { _, seg ->
                                val isActive = playback.positionMs in seg.startTimeMs until seg.endTimeMs
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isActive) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                                        .classicalRowPress(targetScale = 0.985f, highlightColor = Color.White, haptic = true, onClick = { onSeek(seg.startTimeMs) })
                                        .padding(ClassicalDimens.ListeningGuidePlatterPadding),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_listening_guide_playable_item_badge),
                                            contentDescription = null,
                                            tint = if (isActive) colors.accentPink else Color.White.copy(alpha = 0.55f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${seg.eyebrow} · ${formatTimecode(seg.startTimeMs)}",
                                            style = typo.caption2Bold,
                                            color = if (isActive) colors.accentPink else Color.White.copy(alpha = 0.55f),
                                        )
                                    }
                                    Spacer(Modifier.height(ClassicalDimens.ListeningGuideEyebrowSpacing))
                                    Text(
                                        text = seg.caption,
                                        style = typo.title3,
                                        color = if (isActive) Color.White else Color.White.copy(alpha = 0.45f),
                                    )
                                }
                            }
                        }
                    }

                    PlayerTabMode.QUEUE -> {
                        val upcomingItems = remember(playback.queue, playback.currentIndex) {
                            playback.queue.mapIndexedNotNull { idx, t ->
                                if (idx > playback.currentIndex) idx to t else null
                            }
                        }
                        val upcomingKeyed = remember(upcomingItems) {
                            val counts = HashMap<String, Int>(upcomingItems.size)
                            upcomingItems.map { (idx, t) ->
                                val occ = (counts[t.id] ?: 0) + 1
                                counts[t.id] = occ
                                Triple(idx, t, "${t.id}#$occ")
                            }
                        }
                        val queueListState = rememberLazyListState()
                        var showClearQueueDialog by remember { mutableStateOf(false) }
                        var draggedItemKey by remember { mutableStateOf<String?>(null) }
                        var draggedOffsetY by remember { mutableFloatStateOf(0f) }
                        if (showClearQueueDialog) {
                            AlertDialog(
                                onDismissRequest = { showClearQueueDialog = false },
                                title = { Text("Clear Up Next?") },
                                text = { Text("Remove ${upcomingItems.size} upcoming track${if (upcomingItems.size == 1) "" else "s"} from your queue?") },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            showClearQueueDialog = false
                                            onClearUpcomingQueue()
                                        },
                                    ) {
                                        Text("Clear")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showClearQueueDialog = false }) {
                                        Text("Cancel")
                                    }
                                },
                            )
                        }
                        val queueSubtitle = when (upcomingItems.size) {
                            0 -> "End of queue"
                            1 -> "1 song up next"
                            else -> "${upcomingItems.size} songs up next"
                        }
                        LazyColumn(
                            state = queueListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    alpha = metaAlphaProvider()
                                }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0.0f to Color.Black,
                                            0.88f to Color.Black,
                                            1.0f to Color.Transparent,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                },
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 36.dp),
                        ) {
                            item(key = "q_hdr") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(stringResource(R.string.player_continue_playing), style = typo.headlineBold, color = Color.White)
                                            if (playback.repeatMode != RepeatMode.OFF) {
                                                Spacer(Modifier.width(8.dp))
                                                Icon(
                                                    painter = painterResource(
                                                        if (playback.repeatMode == RepeatMode.ONE) {
                                                            R.drawable.ic_player_queue_repeat1_badge
                                                        } else {
                                                            R.drawable.ic_player_queue_repeat_badge
                                                        },
                                                    ),
                                                    contentDescription = "Repeat active",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        Text(queueSubtitle, style = typo.footnote, color = Color.White.copy(alpha = 0.62f))
                                    }
                                    if (upcomingItems.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .heightIn(min = 48.dp)
                                                .clickable(role = Role.Button) { showClearQueueDialog = true },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color.White.copy(alpha = 0.16f))
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    text = "Clear",
                                                    style = typo.caption1.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White.copy(alpha = 0.92f),
                                                )
                                            }
                                        }
                                    }
                                    ClassicalPressIconButton(onClick = onCycleRepeat, modifier = Modifier.size(44.dp)) {
                                        val tint = if (playback.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.65f) else Color.White
                                        Icon(
                                            painter = painterResource(
                                                when (playback.repeatMode) {
                                                    RepeatMode.ONE -> R.drawable.ic_player_repeat_one_selected
                                                    RepeatMode.ALL -> R.drawable.ic_player_repeat_all_selected
                                                    RepeatMode.OFF -> R.drawable.ic_player_repeat
                                                },
                                            ),
                                            contentDescription = "Repeat",
                                            tint = tint,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            item(key = "q_radio_banner") {
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = radioState.active,
                                    enter = fadeIn() + expandVertically(
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    ),
                                    exit = fadeOut() + shrinkVertically(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.11f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .semantics(mergeDescendants = true) {
                                                        contentDescription = "Radio Station, based on ${radioState.seedLabel}"
                                                    },
                                            ) {
                                                Text(
                                                    text = if (radioState.isRefilling) "RADIO STATION · LOADING MORE…" else "RADIO STATION",
                                                    style = typo.caption2.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.accentPink,
                                                    maxLines = 1,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = "Based on ${radioState.seedLabel}",
                                                    style = typo.subhead.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            val autoOn = radioState.autoPlayInfinity
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(
                                                        if (autoOn) colors.accentPink else Color.White.copy(alpha = 0.16f),
                                                    )
                                                    .clickable(role = Role.Switch) { onToggleRadioInfinity() }
                                                    .semantics {
                                                        stateDescription = if (autoOn) "Autoplay on" else "Autoplay off"
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = if (autoOn) "∞ Auto" else "∞ Off",
                                                    style = typo.caption1.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                        val err = radioState.refillError
                                        if (!err.isNullOrBlank()) {
                                            Spacer(Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = err,
                                                    style = typo.caption1,
                                                    color = Color.White.copy(alpha = 0.78f),
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Retry",
                                                    style = typo.caption1.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.accentPink,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable(role = Role.Button) { onRetryRadioRefill() }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (upcomingItems.isEmpty()) {
                                item(key = "q_empty") {
                                    Text(
                                        text = "No more tracks in Up Next",
                                        style = typo.subhead,
                                        color = Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier.padding(top = 24.dp),
                                    )
                                }
                            }
                            itemsIndexed(upcomingKeyed, key = { _, entry -> entry.third }) { pos, (queueIdx, qTrack, itemKey) ->
                                val prevTrack = upcomingItems.getOrNull(pos - 1)?.second
                                val nextTrack = upcomingItems.getOrNull(pos + 1)?.second
                                // Show work group header ONLY when 2+ consecutive upcoming tracks share the same multi-track work
                                val sharesWorkWithNext = nextTrack != null &&
                                    qTrack.workId.isNotBlank() &&
                                    qTrack.workId == nextTrack.workId &&
                                    qTrack.workTitle.isNotBlank() &&
                                    !qTrack.workTitle.equals(qTrack.title, ignoreCase = true)
                                val sameWorkAsPrev = prevTrack != null &&
                                    qTrack.workId.isNotBlank() &&
                                    qTrack.workId == prevTrack.workId
                                val showWorkHeader = sharesWorkWithNext && !sameWorkAsPrev

                                Column(modifier = Modifier.fillMaxWidth().animateItem()) {
                                    if (showWorkHeader) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .classicalPressScale(targetScale = 0.98f, onClick = { onNavigateFromPlayer(ClassicalRoute.WorkDetail(qTrack.workId)) })
                                                .padding(top = 14.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val composerDisplay = qTrack.composerName.ifBlank { qTrack.composerShort }
                                            val inlineChevron = remember {
                                                mapOf(
                                                    "chev" to InlineTextContent(
                                                        Placeholder(
                                                            width = 16.sp,
                                                            height = 16.sp,
                                                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                                                        ),
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_chevron_small),
                                                            contentDescription = null,
                                                            tint = Color.White.copy(alpha = 0.55f),
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    },
                                                )
                                            }
                                            Text(
                                                text = buildAnnotatedString {
                                                    append("$composerDisplay: ${qTrack.workTitle} ")
                                                    appendInlineContent("chev", ">")
                                                },
                                                inlineContent = inlineChevron,
                                                style = typo.subhead.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp,
                                                    lineHeight = 20.sp,
                                                ),
                                                color = Color.White.copy(alpha = 0.90f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    val rowHaptic = LocalHapticFeedback.current
                                    val rowDensity = LocalDensity.current
                                    val touchSlopPx = LocalViewConfiguration.current.touchSlop
                                    val defaultRowStepPx = with(rowDensity) { 64.dp.toPx() }
                                    val swipeRemoveThresholdPx = with(rowDensity) { 96.dp.toPx() }
                                    val minTargetIdx = (playback.currentIndex + 1).coerceAtLeast(0)
                                    val maxTargetIdx = playback.queue.lastIndex.coerceAtLeast(minTargetIdx)
                                    val latestQueueIdx by rememberUpdatedState(queueIdx)
                                    val latestMinTarget by rememberUpdatedState(minTargetIdx)
                                    val latestMaxTarget by rememberUpdatedState(maxTargetIdx)
                                    val latestCurrentIdx by rememberUpdatedState(playback.currentIndex)
                                    val isDraggingRow = draggedItemKey == itemKey
                                    val activeDragY = if (isDraggingRow) draggedOffsetY else 0f
                                    var isSwipingRow by remember(itemKey) { mutableStateOf(false) }
                                    var swipeOffsetX by remember(itemKey) { mutableFloatStateOf(0f) }
                                    val animatedSwipeX by animateFloatAsState(
                                        targetValue = swipeOffsetX,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "queueSwipeSnap",
                                    )
                                    val visualSwipeX = if (isSwipingRow) swipeOffsetX else animatedSwipeX
                                    val rowScale by animateFloatAsState(
                                        targetValue = if (isDraggingRow) 1.03f else 1.0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "queueRowScale",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDraggingRow) 2f else 0f),
                                    ) {
                                        if (visualSwipeX < -6f) {
                                            val revealAlpha = (-visualSwipeX / swipeRemoveThresholdPx).coerceIn(0f, 1f)
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xFFD93025).copy(alpha = 0.25f + 0.65f * revealAlpha)),
                                                contentAlignment = Alignment.CenterEnd,
                                            ) {
                                                Text(
                                                    text = "Remove",
                                                    style = typo.caption1.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White.copy(alpha = revealAlpha),
                                                    modifier = Modifier.padding(end = 18.dp),
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    translationY = activeDragY
                                                    translationX = visualSwipeX
                                                    scaleX = rowScale
                                                    scaleY = rowScale
                                                }
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isDraggingRow) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                                                )
                                                .semantics {
                                                    customActions = buildList {
                                                        if (latestQueueIdx > latestMinTarget) {
                                                            add(
                                                                CustomAccessibilityAction("Move up") {
                                                                    val idx = latestQueueIdx
                                                                    if (idx > latestMinTarget) onMoveQueueItem(idx, idx - 1)
                                                                    true
                                                                },
                                                            )
                                                        }
                                                        if (latestQueueIdx < latestMaxTarget) {
                                                            add(
                                                                CustomAccessibilityAction("Move down") {
                                                                    val idx = latestQueueIdx
                                                                    if (idx < latestMaxTarget) onMoveQueueItem(idx, idx + 1)
                                                                    true
                                                                },
                                                            )
                                                        }
                                                        if (latestQueueIdx > latestCurrentIdx) {
                                                            add(
                                                                CustomAccessibilityAction("Remove from queue") {
                                                                    val idx = latestQueueIdx
                                                                    if (idx > latestCurrentIdx) onRemoveQueueItem(idx)
                                                                    true
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                                .pointerInput(itemKey) {
                                                    detectHorizontalDragGestures(
                                                        onDragStart = { isSwipingRow = true },
                                                        onHorizontalDrag = { change, dragAmount ->
                                                            val next = (swipeOffsetX + dragAmount).coerceIn(-swipeRemoveThresholdPx * 1.4f, 0f)
                                                            if (next < 0f || swipeOffsetX < 0f) {
                                                                change.consume()
                                                                swipeOffsetX = next
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            isSwipingRow = false
                                                            if (swipeOffsetX <= -swipeRemoveThresholdPx) {
                                                                val idxToRemove = latestQueueIdx
                                                                if (idxToRemove > latestCurrentIdx) {
                                                                    rowHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    onRemoveQueueItem(idxToRemove)
                                                                }
                                                            }
                                                            swipeOffsetX = 0f
                                                        },
                                                        onDragCancel = {
                                                            isSwipingRow = false
                                                            swipeOffsetX = 0f
                                                        },
                                                    )
                                                }
                                                .classicalRowPress(
                                                    targetScale = 0.985f,
                                                    highlightColor = Color.White,
                                                    haptic = true,
                                                    onClick = {
                                                        if (!isDraggingRow && abs(swipeOffsetX) <= touchSlopPx) {
                                                            onPlayQueueIndex(latestQueueIdx)
                                                        }
                                                    },
                                                )
                                                .padding(vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ClassicalArtwork(
                                                palette = qTrack.artwork,
                                                modifier = Modifier.size(48.dp),
                                                shape = RoundedCornerShape(7.dp),
                                                monogramSizeSp = 14,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = qTrack.title,
                                                    style = typo.subhead.copy(fontWeight = FontWeight.Medium),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = qTrack.artists.ifBlank { qTrack.composerName },
                                                    style = typo.footnote,
                                                    color = Color.White.copy(alpha = 0.64f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clearAndSetSemantics {}
                                                    .pointerInput(itemKey) {
                                                        var currentIdx = latestQueueIdx
                                                        detectVerticalDragGestures(
                                                            onDragStart = {
                                                                currentIdx = latestQueueIdx
                                                                draggedItemKey = itemKey
                                                                draggedOffsetY = 0f
                                                                rowHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            },
                                                            onVerticalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                val stepPx = queueListState.layoutInfo.visibleItemsInfo
                                                                    .firstOrNull { it.key == itemKey }
                                                                    ?.size
                                                                    ?.toFloat()
                                                                    ?.takeIf { it > 0f }
                                                                    ?: defaultRowStepPx
                                                                draggedOffsetY += dragAmount
                                                                val steps = (draggedOffsetY / stepPx).roundToInt()
                                                                if (steps != 0) {
                                                                    val target = (currentIdx + steps).coerceIn(latestMinTarget, latestMaxTarget)
                                                                    if (target != currentIdx) {
                                                                        onMoveQueueItem(currentIdx, target)
                                                                        draggedOffsetY -= (target - currentIdx) * stepPx
                                                                        currentIdx = target
                                                                        rowHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    }
                                                                }
                                                            },
                                                            onDragEnd = {
                                                                draggedItemKey = null
                                                                draggedOffsetY = 0f
                                                            },
                                                            onDragCancel = {
                                                                draggedItemKey = null
                                                                draggedOffsetY = 0f
                                                            },
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_edit_drag),
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = if (isDraggingRow) 0.92f else 0.50f),
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (pos < upcomingItems.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 60.dp),
                                            thickness = 0.5.dp,
                                            color = Color.White.copy(alpha = 0.08f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            val showBottomControls = tabMode != PlayerTabMode.INFO || lyricsControlsVisible
            val codecBadgeLabel = remember(
                playback.isLosslessStream,
                playback.codecLabel,
                playback.sampleRateHz,
            ) {
                when {
                    playback.isLosslessStream -> "Lossless"
                    playback.codecLabel.isNotBlank() && playback.sampleRateHz > 0 -> {
                        val khz = if (playback.sampleRateHz % 1000 == 0) {
                            "${playback.sampleRateHz / 1000} kHz"
                        } else {
                            String.format(java.util.Locale.US, "%.1f kHz", playback.sampleRateHz / 1000.0)
                        }
                        "${playback.codecLabel} · $khz"
                    }
                    playback.codecLabel.isNotBlank() -> playback.codecLabel
                    else -> "Lossless"
                }
            }

            // Exact pz1 scrubber (16f/7f thickness multiplier + 1.05f scale on bar & timecodes), smoothly animated for Queue & immersive Lyrics
            AnimatedVisibility(
                visible = tabMode != PlayerTabMode.QUEUE && showBottomControls,
                enter = expandVertically(animationSpec = ClassicalMotion.spatialDefault()) + fadeIn(animationSpec = ClassicalMotion.effectsDefault()),
                exit = shrinkVertically(animationSpec = ClassicalMotion.spatialFast()) + fadeOut(animationSpec = ClassicalMotion.effectsFast()),
            ) {
                val dur = playback.durationMs.coerceAtLeast(1L)
                val progress = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                ExpandedPlayerScrubber(
                    value = progress,
                    positionMs = playback.positionMs,
                    durationMs = dur,
                    codecBadgeLabel = codecBadgeLabel,
                    onValueChange = { frac -> onSeek((frac * dur).toLong()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = metaAlphaProvider() }
                        .padding(horizontal = ClassicalDimens.PlayerSideMargin),
                )
            }

            // Transport + Bottom bar smoothly collapse when tapping lyrics for full-height immersive mode (1000150444.png)
            AnimatedVisibility(
                visible = showBottomControls,
                enter = expandVertically(animationSpec = ClassicalMotion.spatialDefault()) + fadeIn(animationSpec = ClassicalMotion.effectsDefault()),
                exit = shrinkVertically(animationSpec = ClassicalMotion.spatialFast()) + fadeOut(animationSpec = ClassicalMotion.effectsFast()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Transport row: pixel-matched to 1000150236.png (y=725dp, 39dp tall bold glyphs, 64dp outer margins)
                    Spacer(Modifier.height(42.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = controlsAlphaProvider() }
                            .padding(horizontal = 52.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClassicalPressIconButton(onClick = onPrev, modifier = Modifier.size(68.dp), targetScale = 0.90f, haptic = true) {
                            Icon(painterResource(R.drawable.ic_rewind), contentDescription = "Previous track", tint = Color.White, modifier = Modifier.size(46.dp))
                        }
                        val playCtaShape = RoundedCornerShape(overlayStyleTokens.playerPlayButtonCornerRadius)
                        val isExpressivePlayCta = overlayStyleTokens.playerPlayButtonContainerColor != Color.Transparent
                        ClassicalPressIconButton(
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .size(72.dp)
                                .then(
                                    if (isExpressivePlayCta) {
                                        Modifier
                                            .clip(playCtaShape)
                                            .background(overlayStyleTokens.playerPlayButtonContainerColor)
                                    } else {
                                        Modifier
                                    },
                                ),
                            targetScale = 0.90f,
                            haptic = true,
                        ) {
                            AnimatedContent(
                                targetState = playback.isPlaying,
                                transitionSpec = {
                                    (scaleIn(initialScale = 0.82f, animationSpec = tween(150)) + fadeIn(tween(150))) togetherWith
                                        (scaleOut(targetScale = 0.82f, animationSpec = tween(110)) + fadeOut(tween(110)))
                                },
                                label = "expandedPlayPauseIcon",
                            ) { playing ->
                                Icon(
                                    painter = painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = overlayStyleTokens.playerPlayButtonContentColor,
                                    modifier = Modifier.size(if (isExpressivePlayCta) 38.dp else 56.dp),
                                )
                            }
                        }
                        ClassicalPressIconButton(onClick = onNext, modifier = Modifier.size(68.dp), targetScale = 0.90f, haptic = true) {
                            Icon(painterResource(R.drawable.ic_forward), contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(46.dp))
                        }
                    }

                    // Bottom action bar: evenly balanced backend-connected controls (Lyrics & Queue)
                    Spacer(Modifier.height(34.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = controlsAlphaProvider() }
                            .padding(horizontal = 48.dp)
                            .padding(bottom = 26.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerBottomToggleIcon(
                            iconRes = if (tabMode == PlayerTabMode.INFO) R.drawable.ic_player_lyrics_selected else R.drawable.ic_player_lyrics,
                            contentDescription = "Lyrics",
                            selected = tabMode == PlayerTabMode.INFO,
                            onClick = { onToggleMode(PlayerTabMode.INFO) },
                        )
                        if (track.listeningGuide.isNotEmpty()) {
                            PlayerBottomToggleIcon(
                                iconRes = if (tabMode == PlayerTabMode.LISTENING_GUIDE) R.drawable.ic_player_listening_guide_selected else R.drawable.ic_player_listening_guide,
                                contentDescription = "Listening Guide",
                                selected = tabMode == PlayerTabMode.LISTENING_GUIDE,
                                onClick = { onToggleMode(PlayerTabMode.LISTENING_GUIDE) },
                            )
                        }
                        PlayerBottomToggleIcon(
                            iconRes = if (tabMode == PlayerTabMode.QUEUE) R.drawable.ic_player_queue_selected else R.drawable.ic_player_queue,
                            contentDescription = "Queue",
                            selected = tabMode == PlayerTabMode.QUEUE,
                            onClick = { onToggleMode(PlayerTabMode.QUEUE) },
                        )
                    }
                }
            }
        }
        // Zero-layout-pass GPU-only shared-element ClassicalArtwork:
        // Fixed layout size (artExpandedSize) — 100% of ARTWORK <-> INFO/QUEUE and sheet collapse morph
        // runs in GPU graphicsLayer (scaleX/scaleY/translationX/translationY) at locked 120fps!
        val artExpandedSize = (overlayMaxWidth - 48.dp).coerceAtMost(overlayMaxHeight * 0.43f)
        val artExpandedX = (overlayMaxWidth - artExpandedSize) / 2f
        val artExpandedY = statusBarTopDp + 61.dp

        ClassicalArtwork(
            palette = track.artwork,
            modifier = Modifier
                .size(artExpandedSize)
                .graphicsLayer {
                    val baseSizePx = artExpandedSize.toPx().coerceAtLeast(1f)
                    val halfBase = baseSizePx / 2f
                    val cpCompact = compactProgressState.value

                    // State A: Expanded ARTWORK center + scale
                    val expCx = artExpandedX.toPx() + halfBase
                    val expCy = artExpandedY.toPx() + halfBase
                    val expScale = artworkScaleState.value

                    // State B: Compact 56dp INFO/QUEUE header center + scale
                    val hdrSizePx = 56.dp.toPx()
                    val hdrCx = 24.dp.toPx() + hdrSizePx / 2f
                    val hdrCy = (statusBarTopDp + 20.dp).toPx() + hdrSizePx / 2f
                    val hdrScale = (hdrSizePx / baseSizePx).coerceIn(0.12f, 1f)

                    // Interpolate A -> B via compactProgressState (draw-phase ONLY!)
                    val activeCx = expCx + (hdrCx - expCx) * cpCompact
                    val activeCy = expCy + (hdrCy - expCy) * cpCompact
                    val activeScale = expScale + (hdrScale - expScale) * cpCompact

                    // State C: Collapsed 48dp Mini-Player top-left slot (eased-out diagonal flight matching 1000150148.mp4)
                    val cpRaw = (1f - expandFractionProvider()).coerceIn(0f, 1f)
                    val cp = 1f - (1f - cpRaw).pow(1.45f)
                    val miniSizePx = 48.dp.toPx()
                    val miniCx = 16.dp.toPx() + miniSizePx / 2f
                    val miniCy = 8.dp.toPx() + miniSizePx / 2f
                    val miniScale = (miniSizePx / baseSizePx).coerceIn(0.12f, 1f)

                    val finalCx = activeCx + (miniCx - activeCx) * cp
                    val finalCy = activeCy + (miniCy - activeCy) * cp
                    val finalScale = activeScale + (miniScale - activeScale) * cp

                    // GPU-only transform + GPU-only elevation (0 recompositions, 0 layout passes, 0 shape allocs!)
                    translationX = finalCx - halfBase
                    translationY = finalCy - halfBase
                    scaleX = finalScale
                    scaleY = finalScale
                    val fbAlpha = fullBleedAlphaState.value
                    if (fbAlpha > 0.001f) {
                        // Smooth handoff between full-bleed motion hero and compact/mini square thumbnail:
                        // full-bleed hero fades out by 0.28f/0.35f; square art fades in after 0.42f so 2 thumbnails NEVER coexist.
                        val compactVis = ((cpCompact - 0.40f) / 0.45f).coerceIn(0f, 1f)
                        val miniVis = ((cpRaw - 0.42f) / 0.38f).coerceIn(0f, 1f)
                        val fbHiddenAlpha = maxOf(compactVis, miniVis)
                        alpha = (1f - fbAlpha) + fbAlpha * fbHiddenAlpha
                    }
                    val expElevPx = ClassicalDimens.SquareHeaderArtworkElevation.toPx()
                    val hdrElevPx = 4.dp.toPx()
                    shadowElevation = (expElevPx + (hdrElevPx - expElevPx) * cpCompact) * (1f - cp)
                    shape = artworkCornerShape
                    clip = true
                }
                .then(
                    if (tabMode != PlayerTabMode.ARTWORK) {
                        Modifier.classicalPressScale(
                            targetScale = 0.94f,
                            haptic = true,
                            onClick = { onToggleMode(tabMode) },
                        )
                    } else {
                        Modifier
                    },
                ),
            shape = artworkCornerShape,
            monogramSizeSp = 72,
        )
    }
}

@Composable
private fun TranslucentCircleAction(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val colors = LocalClassicalColors.current
    ClassicalPressIconButton(onClick = onClick, modifier = Modifier.size(36.dp), targetScale = 0.88f, haptic = true) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.whiteOverlay10),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun PlayerGlassCard(
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalClassicalColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.14f))
            .background(Color.White.copy(alpha = 0.11f))
            .then(if (onClick != null) Modifier.classicalRowPress(targetScale = 0.975f, highlightColor = Color.White, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        content()
    }
}

@Composable
private fun ExpandedPlayerScrubber(
    value: Float,
    positionMs: Long,
    durationMs: Long,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    codecBadgeLabel: String = "",
) {
    val typo = LocalClassicalTypography.current
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val isActive = isPressed || isDragging
    val displayValue = if (isDragging) dragValue else value.coerceIn(0f, 1f)

    val styleTokens = LocalClassicalStyleTokens.current
    val isM3E = styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE
    val m3Scheme = MaterialTheme.colorScheme
    // Exact pz1 springs: bouncy (0.63246f, 288f) on expand, crisp (0.78076f, 500f) on release
    val idleHeight = if (isM3E) 8.dp else 6.dp
    val dragHeight = idleHeight * ClassicalMotion.ScrubberHeightRatio // expands immediately on pointer-down
    val trackHeight by animateDpAsState(
        targetValue = if (isActive) dragHeight else idleHeight,
        animationSpec = if (isActive) ClassicalMotion.bouncySpring() else ClassicalMotion.crispSpring(),
        label = "scrubber_progress_height",
    )
    val scale by animateFloatAsState(
        targetValue = if (isActive) ClassicalMotion.ScrubberDragScale else 1.0f,
        animationSpec = if (isActive) ClassicalMotion.bouncySpring() else ClassicalMotion.crispSpring(),
        label = "scrubber_info_scale_animation",
    )

    Column(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isPressed = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            tryAwaitRelease()
                            isPressed = false
                        },
                        onTap = { offset ->
                            val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                            onValueChange(frac)
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragValue = (offset.x / barWidthPx).coerceIn(0f, 1f)
                            onValueChange(dragValue)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragValue = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                            onValueChange(dragValue)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayValue.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            when {
                                isM3E && isActive -> m3Scheme.primaryContainer
                                isM3E -> m3Scheme.primaryContainer.copy(alpha = 0.88f)
                                isActive -> Color.White
                                else -> Color.White.copy(alpha = 0.72f)
                            },
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val activePos = if (isDragging) (dragValue * durationMs).toLong() else positionMs
            Text(
                text = formatTimecode(activePos),
                style = typo.timecode,
                color = Color.White.copy(alpha = if (isActive) 0.96f else 0.48f),
            )
            if (codecBadgeLabel.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(if (isM3E) 999.dp else 6.dp))
                        .background(if (isM3E) m3Scheme.secondaryContainer.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = if (isM3E) 10.dp else 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_audio_trait_lossless),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = codecBadgeLabel,
                        style = typo.caption2.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        ),
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "-${formatTimecode((durationMs - activePos).coerceAtLeast(0L))}",
                style = typo.timecode,
                color = Color.White.copy(alpha = if (isActive) 0.96f else 0.48f),
            )
        }
    }
}

@Composable
private fun AnimatedFavoriteStarIcon(isFavorite: Boolean) {
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(isFavorite) {
        if (isFavorite) {
            popScale.snapTo(1.24f)
            popScale.animateTo(1f, animationSpec = ClassicalMotion.bouncySpring())
        } else {
            popScale.snapTo(0.88f)
            popScale.animateTo(1f, animationSpec = ClassicalMotion.crispSpring())
        }
    }
    AnimatedContent(
        targetState = isFavorite,
        transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(110)) },
        label = "favoriteStarIcon",
    ) { fav ->
        Icon(
            painter = painterResource(
                if (fav) R.drawable.ic_player_favorite_fill else R.drawable.ic_player_favorite_empty,
            ),
            contentDescription = "Favorite",
            tint = Color.White,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                },
        )
    }
}

@Composable
private fun PlayerBottomToggleIcon(
    iconRes: Int,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val styleTokens = LocalClassicalStyleTokens.current
    val animatedBg by animateColorAsState(
        targetValue = if (selected) styleTokens.playerToggleActiveBg else Color.Transparent,
        animationSpec = tween(160),
        label = "playerBottomToggleBg",
    )
    val animatedTint by animateColorAsState(
        targetValue = if (selected) styleTokens.playerToggleActiveTint else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(160),
        label = "playerBottomToggleTint",
    )
    val toggleShape = if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE) {
        RoundedCornerShape(16.dp)
    } else {
        RoundedCornerShape(12.dp)
    }
    ClassicalPressIconButton(
        onClick = onClick,
        modifier = Modifier
            .size(width = 52.dp, height = 42.dp)
            .clip(toggleShape)
            .background(animatedBg),
        haptic = true,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = animatedTint,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun PlayerOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    canOpenAlbum: Boolean,
    track: MovementTrack,
    isTrackDownloaded: Boolean = false,
    isTrackDownloading: Boolean = false,
    canSaveQueue: Boolean = false,
    isRadioActive: Boolean = false,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: (MovementTrack) -> Unit = {},
    onRequestSaveQueue: () -> Unit = {},
    onStartRadio: (MovementTrack) -> Unit = {},
    onStopRadio: () -> Unit = {},
    onOpenArtist: (MovementTrack) -> Unit = {},
    onOpenAlbum: (MovementTrack) -> Unit = {},
    onToggleDownload: (MovementTrack) -> Unit = {},
    onNavigateFromPlayer: (ClassicalRoute) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val snapshot = track
    val dlLabel = when {
        isTrackDownloading -> "Downloading…"
        isTrackDownloaded -> "Remove Download"
        else -> "Download"
    }
    ClassicalContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        forceDark = true,
        quickActions = listOf(
            ClassicalQuickAction(
                contentDescription = if (isFavorite) "Undo Favorite" else "Favorite",
                iconRes = if (isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
                tint = if (isFavorite) colors.accentPink else Color.White,
                onClick = { onDismiss(); onToggleFavorite() },
            ),
            ClassicalQuickAction(
                contentDescription = "Add to playlist",
                iconRes = R.drawable.ic_playlists_small,
                onClick = { onDismiss(); onAddToPlaylist(snapshot) },
            ),
            ClassicalQuickAction(
                contentDescription = dlLabel,
                iconRes = if (isTrackDownloaded) R.drawable.ic_added_to_library else R.drawable.ic_add,
                onClick = { onDismiss(); if (!isTrackDownloading) onToggleDownload(snapshot) },
            ),
            ClassicalQuickAction(
                contentDescription = if (isRadioActive) "Stop Radio" else "Start Radio",
                iconRes = R.drawable.ic_tab_search,
                tint = if (isRadioActive) colors.accentPink else Color.White,
                onClick = { onDismiss(); if (isRadioActive) onStopRadio() else onStartRadio(snapshot) },
            ),
        ),
    ) {
        ClassicalContextMenuItem(
            label = stringResource(if (isFavorite) R.string.action_undo_favorite else R.string.action_favorite),
            iconRes = if (isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty,
            forceDark = true,
            accentTint = if (isFavorite) colors.accentPink else null,
            onClick = { onDismiss(); onToggleFavorite() },
        )
        ClassicalContextMenuItem(
            label = dlLabel,
            iconRes = if (isTrackDownloaded) R.drawable.ic_added_to_library else R.drawable.ic_add,
            forceDark = true,
            onClick = { onDismiss(); if (!isTrackDownloading) onToggleDownload(snapshot) },
        )
        ClassicalContextMenuDivider(forceDark = true)
        ClassicalContextMenuItem(
            label = "Add to playlist",
            iconRes = R.drawable.ic_playlists_small,
            forceDark = true,
            onClick = { onDismiss(); onAddToPlaylist(snapshot) },
        )
        if (canSaveQueue) {
            ClassicalContextMenuItem(
                label = "Save queue as playlist",
                iconRes = R.drawable.ic_add,
                forceDark = true,
                onClick = { onDismiss(); onRequestSaveQueue() },
            )
        }
        ClassicalContextMenuItem(
            label = if (isRadioActive) "Stop Radio" else "Start Radio",
            iconRes = R.drawable.ic_tab_search,
            forceDark = true,
            accentTint = if (isRadioActive) colors.accentPink else null,
            onClick = {
                onDismiss()
                if (isRadioActive) onStopRadio() else onStartRadio(snapshot)
            },
        )
        ClassicalContextMenuDivider(forceDark = true)
        if (canOpenAlbum || snapshot.workTitle.isNotBlank()) {
            ClassicalContextMenuItem(
                label = stringResource(R.string.action_go_to_album),
                iconRes = R.drawable.ic_albums_small,
                forceDark = true,
                isNav = true,
                onClick = { onDismiss(); onOpenAlbum(snapshot) },
            )
        }
        ClassicalContextMenuItem(
            label = "Go to Artist",
            iconRes = R.drawable.ic_artists_small,
            forceDark = true,
            isNav = true,
            onClick = { onDismiss(); onOpenArtist(snapshot) },
        )
    }
}
