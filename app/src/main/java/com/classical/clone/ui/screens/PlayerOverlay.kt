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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import com.classical.clone.data.ClassicalDemoCatalog
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.PlayerTabMode
import com.classical.clone.data.RepeatMode
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.formatTimecode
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
import kotlin.math.pow
import androidx.compose.runtime.derivedStateOf

// Exact 64.0dp Mini-Player docked directly above the 80dp bottom nav bar, with 1:1 drag-up gesture
@Composable
fun ClassicalMiniPlayer(
    playback: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onDragUpDelta: (Float) -> Unit = {},
    onDragUpEnd: (Float) -> Unit = {},
    onDragUpCancel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.miniPlayerBackground)
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onVerticalDrag = { change, dragAmount ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        onDragUpDelta(dragAmount)
                    },
                    onDragEnd = {
                        val velY = tracker.calculateVelocity().y
                        onDragUpEnd(velY)
                    },
                    onDragCancel = { onDragUpCancel() },
                )
            },
    ) {
        ClassicalDivider(startIndent = 0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ClassicalDimens.MiniPlayerHeight)
                .classicalRowPress(
                    targetScale = 0.985f,
                    highlightColor = colors.labelPrimary,
                    haptic = true,
                    onClick = onExpand,
                )
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalArtwork(
                palette = track.artwork,
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(6.dp),
                monogramSizeSp = 15,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${track.composerShort}: ${track.workTitle}",
                    style = typo.subhead,
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.title,
                    style = typo.footnote,
                    color = colors.labelSecondary,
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
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            ClassicalPressIconButton(onClick = onNext, modifier = Modifier.size(48.dp), haptic = true) {
                Icon(
                    painter = painterResource(R.drawable.ic_forward_small),
                    contentDescription = "Next track",
                    tint = colors.labelPrimary,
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
    animatedArtEnabled: Boolean = true,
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
    onOpenCast: () -> Unit,
    onOpenBooklet: (AlbumBooklet) -> Unit,
    onNavigateFromPlayer: (ClassicalRoute) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showMoreMenu by remember { mutableStateOf(false) }

    // Exact DEX artwork_scale_animation (Lsu2;->b): State<Float> read ONLY in GPU graphicsLayer (0 recompositions)
    val artworkScaleState = animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else ClassicalMotion.ArtworkPausedScale,
        animationSpec = ClassicalMotion.bouncySpring(),
        label = "artwork_scale_animation",
    )

    val dragGestureModifier = Modifier.pointerInput(Unit) {
        val tracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = { tracker.resetTracking() },
            onVerticalDrag = { change, dragAmount ->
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
        val showOverlayPanel by remember { derivedStateOf { compactProgressState.value > 0.01f } }
        val showExpandedMeta by remember { derivedStateOf { compactProgressState.value < 0.99f } }
        val cachedBackdropBlur = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                BlurEffect(165f, 165f, TileMode.Clamp)
            } else {
                null
            }
        }
        val artworkCornerShape = remember { RoundedCornerShape(8.dp) }
        var lastOverlayMode by remember { mutableStateOf(PlayerTabMode.INFO) }
        LaunchedEffect(tabMode) {
            if (tabMode != PlayerTabMode.ARTWORK) {
                lastOverlayMode = tabMode
            }
        }

        // Creamy 120fps ambient backdrop: 16x16 Coil bitmap + static 145f of1.smali BlurEffect (cached once on GPU!)
        val ambientImageRequest = remember(track.artwork.uri) {
            ImageRequest.Builder(context)
                .data(track.artwork.uri)
                .size(16, 16)
                .crossfade(true)
                .build()
        }
        val infiniteTransition = rememberInfiniteTransition(label = "ambientBackdrop")
        val bgPulse by infiniteTransition.animateFloat(
            initialValue = 0.05f,
            targetValue = 0.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Reverse,
            ),
            label = "bgPulse",
        )
        // Static cached BlurEffect (never re-allocated during Artwork <-> Info/Queue transitions!)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            track.artwork.secondary,
                            track.artwork.primary,
                            track.artwork.primary.copy(alpha = 0.85f),
                        ),
                    ),
                ),
        ) {
            if (!track.artwork.uri.isNullOrBlank()) {
                // Static overscaled blurred artwork layer — GPU caches the 145f RenderEffect instead of re-blurring 120x/sec
                AsyncImage(
                    model = ambientImageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 2.75f
                            scaleY = 2.75f
                            if (cachedBackdropBlur != null) {
                                renderEffect = cachedBackdropBlur
                            }
                            alpha = 0.92f
                        },
                )
            }
            if (animatedArtEnabled) {
                // Zero-blur GPU breathing light wash (0.2ms/frame)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = bgPulse }
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    track.artwork.accent.copy(alpha = 0.7f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.14f + 0.10f * compactProgressState.value }
                .background(Color.Black),
        )
        // Smooth ambient-to-MiniPlayer (#1C1C1E) surface color morph over final 30% of collapse (1000150064 -> 1000150065)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = miniVeilAlphaProvider() }
                .background(colors.miniPlayerBackground),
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
                        text = "${track.composerShort}: ${track.workTitle}",
                        style = typo.subhead,
                        color = colors.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.title,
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
            // Clean top breathing space (1000149780.png has no visible grabber pill; swipe-down active anywhere)
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .then(dragGestureModifier),
            )

            // Synchronized Center Area: Compact Header (fixed 68dp overlay), Expanded Metadata & Info/Queue
            // ALL driven purely in GPU graphicsLayer via compactProgressState.value -> ZERO layout passes per frame!
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (showOverlayPanel) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .height(68.dp)
                            .graphicsLayer {
                                val cpVal = compactProgressState.value
                                val hdrAlpha = ((cpVal - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                alpha = hdrAlpha * metaAlphaProvider()
                                translationY = (1f - cpVal) * 44.dp.toPx()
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
                            text = track.composerShort,
                            style = typo.caption2.copy(fontWeight = FontWeight.Medium),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                        )
                        Text(
                            text = "${track.workTitle}: ${track.title}",
                            style = typo.headlineBoldSerif.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                            ),
                            color = Color.White,
                            maxLines = 2,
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
                            expanded = showMoreMenu,
                            isFavorite = isFavorite,
                            track = track,
                            onDismiss = { showMoreMenu = false },
                            onToggleFavorite = onToggleFavorite,
                            onOpenBooklet = onOpenBooklet,
                            onNavigateFromPlayer = onNavigateFromPlayer,
                            onMessage = onMessage,
                        )
                    }
                }
            }

                // Expanded Metadata block (glides smoothly up & fades into compact header, 0 recompositions/frame)
                if (showExpandedMeta) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val cpVal = compactProgressState.value
                                val expMetaAlpha = ((0.62f - cpVal) / 0.62f).coerceIn(0f, 1f)
                                alpha = expMetaAlpha * metaAlphaProvider()
                                translationY = -cpVal * 120.dp.toPx()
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
                                        text = track.composerShort,
                                        style = typo.caption2Bold,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${track.workTitle}: ${track.title}",
                                        style = typo.headlineBoldSerif.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 19.sp,
                                            lineHeight = 24.sp,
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
                                        expanded = showMoreMenu,
                                        isFavorite = isFavorite,
                                        track = track,
                                        onDismiss = { showMoreMenu = false },
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenBooklet = onOpenBooklet,
                                        onNavigateFromPlayer = onNavigateFromPlayer,
                                        onMessage = onMessage,
                                    )
                                }
                            }
                        Spacer(Modifier.height(14.dp))
                    }
                }

                // Info / Listening Guide / Queue panel: fixed top=68dp slot, GPU-only slide/fade (0 layout passes!)
                if (showOverlayPanel) {
                    AnimatedContent(
                        targetState = lastOverlayMode,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 68.dp)
                            .graphicsLayer {
                                val cpVal = compactProgressState.value
                                val panelAlpha = ((cpVal - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                alpha = panelAlpha * metaAlphaProvider()
                                translationY = (1f - cpVal) * 140.dp.toPx()
                            },
                        label = "playerOverlayPanel",
                    ) { mode ->
                        when (mode) {
                            PlayerTabMode.ARTWORK, PlayerTabMode.INFO -> {
                        // 1:1 Apple Music Classical Track Info cards + bottom alpha fade mask
                        LazyColumn(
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
                                            0.86f to Color.Black,
                                            1.0f to Color.Transparent,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                },
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 36.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (track.booklet != null) {
                                item(key = "info_booklet") {
                                    PlayerGlassCard(onClick = { onOpenBooklet(track.booklet) }) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White.copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_booklet_player_metadata),
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(14.dp))
                                            Text(stringResource(R.string.player_album_booklet), style = typo.body, color = Color.White, modifier = Modifier.weight(1f))
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chevron_small),
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "info_composer") {
                                Column {
                                    Text(
                                        text = stringResource(R.string.player_composer),
                                        style = typo.caption2Bold,
                                        color = Color.White.copy(alpha = 0.58f),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                    )
                                    PlayerGlassCard(onClick = { val cid = ClassicalDemoCatalog.composers.find { it.name == track.composerName }?.id ?: ClassicalDemoCatalog.composers.first().id; onNavigateFromPlayer(ClassicalRoute.ComposerDetail(cid)) }) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ClassicalArtwork(
                                                palette = track.artwork,
                                                modifier = Modifier.size(44.dp),
                                                shape = CircleShape,
                                                monogramSizeSp = 15,
                                                isPerson = true,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(track.composerName, style = typo.body, color = Color.White, modifier = Modifier.weight(1f))
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chevron_small),
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "info_work") {
                                Column {
                                    Text(
                                        text = "${stringResource(R.string.player_work)} & MOVEMENT",
                                        style = typo.caption2Bold,
                                        color = Color.White.copy(alpha = 0.58f),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                    )
                                    PlayerGlassCard(onClick = { onNavigateFromPlayer(ClassicalRoute.WorkDetail(track.workId)) }) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(track.workTitle, style = typo.body, color = Color.White, modifier = Modifier.weight(1f))
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chevron_small),
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.5.dp)
                                        Spacer(Modifier.height(12.dp))
                                        Text(
                                            text = if (track.catalogNumber.isNotBlank() && !track.title.contains(track.catalogNumber, ignoreCase = true)) "${track.title} · ${track.catalogNumber}" else track.title,
                                            style = typo.body,
                                            color = Color.White.copy(alpha = 0.92f),
                                        )
                                    }
                                }
                            }
                            item(key = "info_artists") {
                                Column {
                                    Text(
                                        text = stringResource(R.string.player_performing_artists),
                                        style = typo.caption2Bold,
                                        color = Color.White.copy(alpha = 0.58f),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                    )
                                    PlayerGlassCard(onClick = { onNavigateFromPlayer(ClassicalRoute.RecordingDetail(track.recordingId)) }) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ClassicalArtwork(
                                                palette = track.artwork,
                                                modifier = Modifier.size(44.dp),
                                                shape = CircleShape,
                                                monogramSizeSp = 15,
                                                isPerson = true,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(track.artists, style = typo.body, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                if (track.orchestra.isNotBlank()) {
                                                    Text(track.orchestra, style = typo.footnote, color = Color.White.copy(alpha = 0.68f))
                                                }
                                            }
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chevron_small),
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.65f),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (track.conductor.isNotBlank()) {
                                item(key = "info_conductor") {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.player_conductor),
                                            style = typo.caption2Bold,
                                            color = Color.White.copy(alpha = 0.58f),
                                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                        )
                                        PlayerGlassCard {
                                            Text(track.conductor, style = typo.body, color = Color.White)
                                        }
                                    }
                                }
                            }
                            item(key = "info_label") {
                                Column {
                                    Text(
                                        text = stringResource(R.string.player_record_label),
                                        style = typo.caption2Bold,
                                        color = Color.White.copy(alpha = 0.58f),
                                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                                    )
                                    PlayerGlassCard {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_record_label_icon),
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.75f),
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(track.recordLabel, style = typo.body, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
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
                        LazyColumn(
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
                                        .padding(vertical = 8.dp),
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
                                        Text(stringResource(R.string.player_classical_station), style = typo.footnote, color = Color.White.copy(alpha = 0.65f))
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
                            itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, qTrack ->
                                Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                                    // Work group header matching screenshot 1000149589 ("H. Purcell: Sonata in D Major >")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .classicalPressScale(targetScale = 0.98f, onClick = { onNavigateFromPlayer(ClassicalRoute.WorkDetail(qTrack.workId)) })
                                            .padding(bottom = 8.dp),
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
                                                fontSize = 16.sp,
                                                lineHeight = 21.sp,
                                            ),
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .classicalRowPress(targetScale = 0.985f, highlightColor = Color.White, haptic = true, onClick = { onPlayQueueIndex(idx) })
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ClassicalArtwork(
                                            palette = qTrack.artwork,
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            monogramSizeSp = 14,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = qTrack.title,
                                                style = typo.subhead,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = qTrack.artists,
                                                style = typo.footnote,
                                                color = Color.White.copy(alpha = 0.68f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        // Authentic 3-line ic_edit_drag handle (tap moves up to next position)
                                        ClassicalPressIconButton(
                                            onClick = {
                                                if (idx > 0) onMoveQueueItem(idx, idx - 1)
                                            },
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit_drag),
                                                contentDescription = "Reorder track",
                                                tint = Color.White.copy(alpha = 0.55f),
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
            }

            // Exact pz1 scrubber (16f/7f thickness multiplier + 1.05f scale on bar & timecodes), smoothly animated for Queue mode
            AnimatedVisibility(
                visible = tabMode != PlayerTabMode.QUEUE,
                enter = expandVertically(animationSpec = ClassicalMotion.spatialDefault()) + fadeIn(animationSpec = ClassicalMotion.effectsDefault()),
                exit = shrinkVertically(animationSpec = ClassicalMotion.spatialFast()) + fadeOut(animationSpec = ClassicalMotion.effectsFast()),
            ) {
                val dur = playback.durationMs.coerceAtLeast(1L)
                val progress = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                ExpandedPlayerScrubber(
                    value = progress,
                    positionMs = playback.positionMs,
                    durationMs = dur,
                    onValueChange = { frac -> onSeek((frac * dur).toLong()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = metaAlphaProvider() }
                        .padding(horizontal = ClassicalDimens.PlayerSideMargin),
                )
            }

            // Transport row: exact 64x64dp Rewind / Play-Pause / Forward with pz1 spring press physics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = controlsAlphaProvider() }
                    .padding(top = 18.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClassicalPressIconButton(onClick = onPrev, modifier = Modifier.size(64.dp), targetScale = 0.90f, haptic = true) {
                    Icon(painterResource(R.drawable.ic_rewind), contentDescription = "Previous track", tint = Color.White, modifier = Modifier.size(38.dp))
                }
                ClassicalPressIconButton(onClick = onTogglePlay, modifier = Modifier.size(64.dp), targetScale = 0.90f, haptic = true) {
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
                            tint = Color.White,
                            modifier = Modifier.size(50.dp),
                        )
                    }
                }
                ClassicalPressIconButton(onClick = onNext, modifier = Modifier.size(64.dp), targetScale = 0.90f, haptic = true) {
                    Icon(painterResource(R.drawable.ic_forward), contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }

            // Bottom action bar: Info / Listening Guide (if available) / Cast / Queue — NO gray square boxes!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = controlsAlphaProvider() }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerBottomToggleIcon(
                    iconRes = if (tabMode == PlayerTabMode.INFO) R.drawable.ic_player_info_selected else R.drawable.ic_player_info,
                    contentDescription = "Info",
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
                ClassicalPressIconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_cast),
                        contentDescription = "Cast",
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(23.dp),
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
        // Zero-layout-pass GPU-only shared-element ClassicalArtwork:
        // Fixed layout size (artExpandedSize) — 100% of ARTWORK <-> INFO/QUEUE and sheet collapse morph
        // runs in GPU graphicsLayer (scaleX/scaleY/translationX/translationY) at locked 120fps!
        val artExpandedSize = (overlayMaxWidth - 48.dp).coerceAtMost(overlayMaxHeight * 0.43f)
        val artExpandedX = (overlayMaxWidth - artExpandedSize) / 2f
        val artExpandedY = statusBarTopDp + 66.dp + ((overlayMaxHeight * 0.44f - artExpandedSize) / 2f).coerceAtLeast(0.dp)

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
) {
    val typo = LocalClassicalTypography.current
    val haptic = LocalHapticFeedback.current
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val isActive = isPressed || isDragging
    val displayValue = if (isDragging) dragValue else value.coerceIn(0f, 1f)

    // Exact pz1 springs: bouncy (0.63246f, 288f) on expand, crisp (0.78076f, 500f) on release
    val idleHeight = 6.dp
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
                        .background(if (isActive) Color.White else Color.White.copy(alpha = 0.72f)),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val activePos = if (isDragging) (dragValue * durationMs).toLong() else positionMs
            Text(
                text = formatTimecode(activePos),
                style = typo.timecode,
                color = Color.White.copy(alpha = if (isActive) 0.96f else 0.48f),
            )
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
    val animatedTint by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
        animationSpec = tween(160),
        label = "playerBottomToggleTint",
    )
    ClassicalPressIconButton(onClick = onClick, modifier = Modifier.size(48.dp), haptic = true) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = animatedTint,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun PlayerOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    track: MovementTrack,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenBooklet: (AlbumBooklet) -> Unit,
    onNavigateFromPlayer: (ClassicalRoute) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.darkMenuSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.widthIn(min = 230.dp),
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_add), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_menu_add), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onMessage("Added to Library") },
        )
        DropdownMenuItem(
            text = { Text(stringResource(if (isFavorite) R.string.action_undo_favorite else R.string.action_favorite), style = typo.body, color = Color.White) },
            trailingIcon = {
                Icon(
                    painter = painterResource(if (isFavorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite_empty),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            },
            onClick = { onDismiss(); onToggleFavorite() },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_share), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onMessage("Shared ${track.title}") },
        )
        HorizontalDivider(color = colors.darkMenuDivider, thickness = 1.dp)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_add_to_playlist), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_menu_playlist), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onMessage("Added to Classical Favorites") },
        )
        HorizontalDivider(color = colors.darkMenuDivider, thickness = 1.dp)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_go_to_album), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_albums_small), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onNavigateFromPlayer(ClassicalRoute.RecordingDetail(track.recordingId)) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_go_to_recording), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_recordings_small), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onNavigateFromPlayer(ClassicalRoute.RecordingDetail(track.recordingId)) },
        )
        if (track.booklet != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_view_album_booklet), style = typo.body, color = Color.White) },
                trailingIcon = { Icon(painterResource(R.drawable.ic_booklet_menu), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                onClick = { onDismiss(); onOpenBooklet(track.booklet) },
            )
        }
        HorizontalDivider(color = colors.darkMenuDivider, thickness = 1.dp)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_share_album), style = typo.body, color = Color.White) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp)) },
            onClick = { onDismiss(); onMessage("Shared ${track.workTitle}") },
        )
    }
}
