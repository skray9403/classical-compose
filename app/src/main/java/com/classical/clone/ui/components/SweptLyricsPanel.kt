package com.classical.clone.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.lyrics.LyricLine
import com.classical.clone.data.lyrics.LyricsFetchResult
import com.classical.clone.data.lyrics.LyricsRepository
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val WIPE_FEATHER = 28.dp
private const val UNSUNG_ALPHA = 0.46f
private const val PAST_ALPHA = 0.32f

/**
 * 120fps monotonic lyric playhead clock ported from Laya's LyricClock.kt (GPL-3.0).
 * Uses a -1L anchorNanos sentinel so all frame deltas stay strictly inside Choreographer's
 * frameTimeNanos domain (never mixing System.nanoTime() with Choreographer timestamps).
 */
@Composable
private fun rememberLyricClock(
    positionMs: Long,
    offlineLyricsResolver: (String) -> LyricsFetchResult? = { null },
    isPlaying: Boolean,
    trackKey: String,
): MutableLongState {
    val clock = remember(trackKey) { mutableLongStateOf(positionMs) }
    var anchorPosMs by remember(trackKey) { mutableLongStateOf(positionMs) }
    var anchorNanos by remember(trackKey) { mutableLongStateOf(-1L) }

    LaunchedEffect(positionMs, isPlaying, trackKey) {
        if (!isPlaying || abs(positionMs - clock.longValue) > 260L) {
            anchorPosMs = positionMs
            anchorNanos = -1L
            clock.longValue = positionMs
        }
    }

    LaunchedEffect(isPlaying, trackKey) {
        if (!isPlaying) return@LaunchedEffect
        anchorPosMs = clock.longValue
        anchorNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (anchorNanos < 0L) {
                    anchorNanos = frameNanos
                }
                val elapsedMs = ((frameNanos - anchorNanos) / 1_000_000L).coerceAtLeast(0L)
                clock.longValue = anchorPosMs + elapsedMs
            }
        }
    }

    return clock
}

/**
 * Apple Music-grade real-time sweeping lyrics panel:
 * - Per-syllable / per-word horizontal sweeping text with feathered leading edge (Laya sweepTo)
 * - Single-source elastic spring scroll anchored in upper third (~20% down)
 * - Staggered per-line cascading wave impulse (38ms ripple per trailing line)
 * - Left-anchored TransformOrigin scale (1.0f active vs 0.94f inactive) + -2dp active lift
 * - Quantized cached API 31+ soft blur on inactive lines (clears immediately on manual swipe)
 * - Pixel-derived top/bottom alpha fade mask (zero hard clipping into header or scrubber)
 */
@Composable
fun SweptLyricsPanel(
    track: MovementTrack,
    positionMs: Long,
    isPlaying: Boolean,
    controlsVisible: Boolean,
    onRevealControls: () -> Unit = {},
    onHideControls: () -> Unit = {},
    onToggleControls: () -> Unit,
    onSeek: (Long) -> Unit,
    offlineLyricsResolver: (String) -> LyricsFetchResult? = { null },
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var loading by remember(track.id) { mutableStateOf(true) }
    var result by remember(track.id) { mutableStateOf<LyricsFetchResult?>(null) }

    var showTranslations by remember(track.id) { mutableStateOf(true) }
    LaunchedEffect(track.id) {
        loading = true
        result = null
        val offline = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            offlineLyricsResolver(track.id)
        }
        if (offline != null) {
            result = offline
            loading = false
            return@LaunchedEffect
        }
        val fetched = LyricsRepository.fetchLyrics(
            title = track.title,
            artist = track.artists.ifBlank { track.composerName },
            album = track.workTitle,
            durationMs = track.durationMs,
        )
        result = fetched
        loading = false
    }

    val lines = result?.lines.orEmpty()
    val clock = rememberLyricClock(positionMs = positionMs, isPlaying = isPlaying, trackKey = track.id)
    val listState = rememberLazyListState()

    val activeIndex by remember(lines, clock) {
        derivedStateOf {
            if (lines.isEmpty()) return@derivedStateOf -1
            val now = clock.longValue
            var idx = -1
            for (i in lines.indices) {
                if (now >= lines[i].timeMs) idx = i else break
            }
            idx
        }
    }

    // Track previous active index to distinguish smooth line-by-line advance from large scrub/seek jumps
    var prevActiveIndex by remember(track.id) { mutableIntStateOf(-1) }
    var waveDirection by remember(track.id) { mutableIntStateOf(0) }
    var waveSerial by remember(track.id) { mutableIntStateOf(0) }

    // Detect ONLY real human finger drags (never programmatic animateScrollBy/animateScrollToItem!)
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var userScrolling by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            userScrolling = true
            onHideControls()
        }
    }

    // Wait for both finger lift AND fling inertia settle before starting the 3.5s auto-recenter countdown
    LaunchedEffect(userScrolling, isUserDragging, listState.isScrollInProgress) {
        if (userScrolling && !isUserDragging && !listState.isScrollInProgress) {
            delay(3_500L)
            userScrolling = false
        }
    }

    val topPaddingPx = with(density) { 56.dp.roundToPx() }
    val topFadePx = with(density) { 48.dp.toPx() }
    val bottomFadePx = with(density) { 56.dp.toPx() }

    // Pre-cached discrete API 31+ blur buckets (never allocated per frame)
    val nearBlurEffect = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = with(density) { 0.9.dp.toPx() }
            BlurEffect(r, r, TileMode.Decal)
        } else {
            null
        }
    }
    val farBlurEffect = remember(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = with(density) { 1.5.dp.toPx() }
            BlurEffect(r, r, TileMode.Decal)
        } else {
            null
        }
    }

    // Single-source-of-truth elastic spring scroll keeping active line in the upper third (~20% down)
    LaunchedEffect(activeIndex, userScrolling, lines.size) {
        if (activeIndex < 0 || activeIndex >= lines.size) return@LaunchedEffect
        val deltaIdx = if (prevActiveIndex >= 0) activeIndex - prevActiveIndex else 0
        val isLargeJump = prevActiveIndex < 0 || abs(deltaIdx) > 3
        prevActiveIndex = activeIndex

        if (userScrolling) return@LaunchedEffect

        if (!isLargeJump && deltaIdx != 0) {
            waveDirection = if (deltaIdx > 0) 1 else -1
            waveSerial += 1
        } else {
            waveDirection = 0
        }

        val layoutInfo = listState.layoutInfo
        val viewportHeight = layoutInfo.viewportSize.height
        val targetAnchorPx = if (viewportHeight > 0) {
            ((viewportHeight * 0.20f).roundToInt() - topPaddingPx).coerceAtLeast(0)
        } else {
            0
        }

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
        if (visibleItem != null && !isLargeJump) {
            val deltaScrollPx = (visibleItem.offset - targetAnchorPx).toFloat()
            if (abs(deltaScrollPx) > 1.5f) {
                runCatching {
                    listState.animateScrollBy(
                        value = deltaScrollPx,
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = 200f,
                        ),
                    )
                }
            }
        } else {
            runCatching {
                listState.animateScrollToItem(
                    index = activeIndex,
                    scrollOffset = if (activeIndex == 0) 0 else -targetAnchorPx,
                )
            }
        }
    }

    val lyricStyle = remember {
        TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 31.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.4).sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(controlsVisible) {
                detectTapGestures(onTap = { if (!controlsVisible) onRevealControls() else onToggleControls() })
            },
    ) {
        when {
            loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.78f),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Loading synced lyrics…",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            lines.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No Synced Lyrics",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${track.title} · ${track.artists}",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithCache {
                            val h = size.height.coerceAtLeast(1f)
                            val topStop = (topFadePx / h).coerceIn(0.02f, 0.25f)
                            val bottomStop = ((h - bottomFadePx) / h).coerceIn(0.75f, 0.98f)
                            val maskBrush = Brush.verticalGradient(
                                0.00f to Color.Transparent,
                                topStop to Color.Black,
                                bottomStop to Color.Black,
                                1.00f to Color.Transparent,
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                            }
                        },
                    contentPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 56.dp,
                        bottom = if (controlsVisible) 130.dp else 210.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                ) {
                    itemsIndexed(lines, key = { idx, line -> "${line.timeMs}_$idx" }) { idx, line ->
                        val isActive = idx == activeIndex
                        val isPast = activeIndex >= 0 && idx < activeIndex
                        val distance = if (activeIndex >= 0) abs(idx - activeIndex) else 0
                        val rowBlur = when {
                            userScrolling || isActive || activeIndex < 0 -> null
                            distance <= 2 -> nearBlurEffect
                            else -> farBlurEffect
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SweptLyricLineRow(
                                line = line,
                                lineIndex = idx,
                                activeIndex = activeIndex,
                                waveSerial = waveSerial,
                                waveDirection = waveDirection,
                                userScrolling = userScrolling,
                                clock = clock,
                                isActive = isActive,
                                isPast = isPast,
                                blurEffect = rowBlur,
                                style = lyricStyle,
                                onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                userScrolling = false
                                onSeek(line.timeMs)
                            },
                            )
                            if (!line.bgText.isNullOrBlank()) {
                                Text(
                                    text = line.bgText,
                                    color = Color.White.copy(alpha = if (isActive) 0.72f else 0.36f),
                                    fontSize = 16.sp,
                                    lineHeight = 21.sp,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = if (line.alignEnd) TextAlign.End else TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                )
                            }
                            if (showTranslations && !line.subText.isNullOrBlank()) {
                                Text(
                                    text = line.subText,
                                    color = Color.White.copy(alpha = if (isActive) 0.80f else 0.40f),
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = if (line.alignEnd) TextAlign.End else TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 3.dp),
                                )
                            }
                        }
                    }
                    item(key = "lyrics_credit") {
                        Text(
                            text = "Lyrics via ${result?.source ?: "Apple Music"}",
                            color = Color.White.copy(alpha = 0.36f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 14.dp),
                        )
                    }
                }
            }
        }
        val hasTranslations = remember(lines) { lines.any { !it.subText.isNullOrBlank() } }
        if (hasTranslations) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = if (showTranslations) 0.24f else 0.12f))
                    .clickable { showTranslations = !showTranslations }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (showTranslations) "Aa · On" else "Aa · Off",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        AnimatedVisibility(
            visible = userScrolling && activeIndex >= 0 && lines.isNotEmpty(),
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (controlsVisible) 18.dp else 44.dp),
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button) {
                        userScrolling = false
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Back to current",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        if (!controlsVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(140.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onRevealControls() })
                    },
            )
        }
    }
}

@Composable
private fun SweptLyricLineRow(
    line: LyricLine,
    lineIndex: Int,
    activeIndex: Int,
    waveSerial: Int,
    waveDirection: Int,
    userScrolling: Boolean,
    clock: MutableLongState,
    isActive: Boolean,
    isPast: Boolean,
    blurEffect: BlurEffect?,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    var layoutResult by remember(line) { mutableStateOf<TextLayoutResult?>(null) }

    // Left-anchored (or right-anchored for duet) Apple Music scale: 1.0f active vs 0.94f inactive
    val scaleState = animateFloatAsState(
        targetValue = if (isActive) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 240f,
        ),
        label = "lyricLineScale",
    )

    // Subtle -2dp vertical lift when line becomes active
    val activeLiftPx = with(density) { (-2).dp.toPx() }
    val liftState = animateFloatAsState(
        targetValue = if (isActive) activeLiftPx else 0f,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = 260f,
        ),
        label = "lyricActiveLift",
    )

    // Staggered Apple Music cascading wave impulse (lines below active ripple upward with 38ms stagger)
    val maxImpulsePx = with(density) { 16.dp.toPx() }
    val waveOffset = remember(line) { Animatable(0f) }

    LaunchedEffect(userScrolling) {
        if (userScrolling && waveOffset.value != 0f) {
            waveOffset.snapTo(0f)
        }
    }

    LaunchedEffect(waveSerial) {
        if (waveSerial == 0 || waveDirection == 0 || userScrolling || activeIndex < 0) return@LaunchedEffect
        val rel = lineIndex - activeIndex
        if (rel in 1..5) {
            val impulse = waveDirection * maxImpulsePx * (1f - (rel - 1) * 0.12f)
            waveOffset.snapTo(impulse)
            delay(rel * 38L)
            waveOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 220f,
                ),
            )
        } else if (waveOffset.value != 0f) {
            waveOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val lineStyle = remember(style, line.alignEnd) {
        style.copy(textAlign = if (line.alignEnd) TextAlign.End else TextAlign.Start)
    }

    val origin = remember(line.alignEnd) {
        TransformOrigin(if (line.alignEnd) 1f else 0f, 0.5f)
    }

    val dimColor = Color.White.copy(alpha = if (isPast) PAST_ALPHA else UNSUNG_ALPHA)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .graphicsLayer {
                transformOrigin = origin
                scaleX = scaleState.value
                scaleY = scaleState.value
                translationY = liftState.value + waveOffset.value
                renderEffect = blurEffect
                clip = false
            },
    ) {
        // 1. Base dim copy (always visible, zero per-frame redraw)
        Text(
            text = line.text,
            style = lineStyle,
            color = dimColor,
            onTextLayout = { layoutResult = it },
            modifier = Modifier.fillMaxWidth(),
        )

        // 2. Real-time horizontal sweeping pure white overlay (Laya sweepTo algorithm)
        if (isActive) {
            Text(
                text = line.text,
                style = lineStyle,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        val now = clock.longValue
                        val layout = layoutResult
                        when {
                            now >= line.endMs -> drawContent()
                            now <= line.timeMs -> Unit
                            layout != null -> sweepTo(
                                layout = layout,
                                revealedChars = line.revealedChars(now),
                                featherPxMax = WIPE_FEATHER.toPx(),
                            )
                            else -> drawContent()
                        }
                    },
            )
        }
    }
}

/**
 * Ported directly from Laya PlayerLyrics.kt `ContentDrawScope.sweepTo(...)`:
 * Clips each visual line from its start to the exact interpolated character X coordinate
 * with a soft feathered gradient leading edge ahead of the current syllable.
 */
private fun ContentDrawScope.sweepTo(
    layout: TextLayoutResult,
    revealedChars: Float,
    featherPxMax: Float,
) {
    if (revealedChars <= 0f) return
    val textLen = layout.layoutInput.text.length
    if (textLen == 0 || revealedChars >= textLen) {
        drawContent()
        return
    }
    val rtl = layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl

    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEndAll = layout.getLineEnd(visualLine, visibleEnd = false)
        if (revealedChars <= lineStart) return

        val lineLeft = layout.getLineLeft(visualLine)
        val lineRight = layout.getLineRight(visualLine)
        val lineTop = layout.getLineTop(visualLine)
        val lineBottom = layout.getLineBottom(visualLine)
        val cut = revealedChars < lineEndAll

        val charX = if (cut) {
            val baseIdx = floor(revealedChars).toInt().coerceIn(lineStart, (lineEndAll - 1).coerceAtLeast(lineStart))
            val frac = (revealedChars - baseIdx).coerceIn(0f, 1f)
            val box = runCatching { layout.getBoundingBox(baseIdx) }.getOrNull()
            if (box != null) {
                if (rtl) box.right - frac * (box.right - box.left)
                else box.left + frac * (box.right - box.left)
            } else {
                layout.getHorizontalPosition(baseIdx, usePrimaryDirection = true)
            }
        } else {
            if (rtl) lineLeft else lineRight
        }.coerceIn(lineLeft, lineRight)

        val featherPx = if (cut) {
            minOf(
                featherPxMax,
                if (rtl) (lineRight - charX) else (charX - lineLeft),
            ).coerceAtLeast(0f)
        } else {
            0f
        }

        val lead = if (rtl) {
            (charX - featherPx).coerceAtLeast(lineLeft)
        } else {
            (charX + featherPx).coerceAtMost(lineRight)
        }

        val clipLeft = if (rtl) lead else lineLeft
        val clipRight = if (rtl) lineRight else lead

        if (clipRight > clipLeft) {
            clipRect(left = clipLeft, top = lineTop, right = clipRight, bottom = lineBottom) {
                this@sweepTo.drawContent()
                if (cut && featherPx > 1f) {
                    val gradStartX = if (rtl) lead else (lead - featherPx).coerceAtLeast(lineLeft)
                    val gradEndX = if (rtl) (lead + featherPx).coerceAtMost(lineRight) else lead
                    if (gradEndX > gradStartX) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = if (rtl) {
                                    listOf(Color.Transparent, Color.Black)
                                } else {
                                    listOf(Color.Black, Color.Transparent)
                                },
                                startX = gradStartX,
                                endX = gradEndX,
                            ),
                            topLeft = Offset(gradStartX, lineTop),
                            size = Size(gradEndX - gradStartX, lineBottom - lineTop),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
            }
        }
    }
}
