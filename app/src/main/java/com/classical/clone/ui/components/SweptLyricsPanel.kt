package com.classical.clone.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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

private val WIPE_FEATHER = 28.dp
private const val UNSUNG_ALPHA = 0.34f
private const val PAST_ALPHA = 0.30f

/**
 * 120fps monotonic lyric playhead clock ported from Laya's LyricClock.kt (GPL-3.0).
 * Extrapolates smoothly between Media3's 200ms position ticks so horizontal sweeps glide at display refresh rate.
 */
@Composable
private fun rememberLyricClock(
    positionMs: Long,
    isPlaying: Boolean,
    trackKey: String,
): MutableLongState {
    val clock = remember(trackKey) { mutableLongStateOf(positionMs) }
    var anchorPosMs by remember(trackKey) { mutableLongStateOf(positionMs) }
    var anchorNanos by remember(trackKey) { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(positionMs, isPlaying, trackKey) {
        val nowNanos = System.nanoTime()
        val predicted = if (isPlaying) {
            anchorPosMs + ((nowNanos - anchorNanos) / 1_000_000L)
        } else {
            anchorPosMs
        }
        // Re-anchor immediately on seek, pause, or drift > 260ms
        if (!isPlaying || abs(positionMs - predicted) > 260L) {
            anchorPosMs = positionMs
            anchorNanos = nowNanos
            clock.longValue = positionMs
        }
    }

    LaunchedEffect(isPlaying, trackKey) {
        if (!isPlaying) return@LaunchedEffect
        anchorPosMs = clock.longValue
        anchorNanos = System.nanoTime()
        while (true) {
            withFrameNanos { frameNanos ->
                val elapsedMs = ((frameNanos - anchorNanos) / 1_000_000L).coerceAtLeast(0L)
                clock.longValue = anchorPosMs + elapsedMs
            }
        }
    }

    return clock
}

/**
 * Laya-style Apple Music real-time sweeping lyrics panel (GPL-3.0).
 * Replaces the Info panel inside ExpandedNowPlayingOverlay with:
 * - Per-syllable / per-word horizontal sweeping text with feathered leading edge
 * - Top & bottom vertical fade mask
 * - Tap-to-seek on any line
 * - Tap empty area to toggle immersive full-height lyrics vs controls-visible mode
 */
@Composable
fun SweptLyricsPanel(
    track: MovementTrack,
    positionMs: Long,
    isPlaying: Boolean,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var loading by remember(track.id) { mutableStateOf(true) }
    var result by remember(track.id) { mutableStateOf<LyricsFetchResult?>(null) }

    LaunchedEffect(track.id, track.title, track.artists) {
        loading = true
        result = LyricsRepository.fetchLyrics(
            title = track.title,
            artist = track.artists,
            album = track.workTitle,
            durationMs = track.durationMs,
        )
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

    // Track user manual scrolling so auto-scroll pauses cleanly for 3.5s
    var userScrolling by remember(track.id) { mutableStateOf(false) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userScrolling = true
        } else if (userScrolling) {
            delay(3_500L)
            userScrolling = false
        }
    }

    // Smooth auto-scroll keeping active line near the top-quarter (matching 1000150445 / 1000150444)
    LaunchedEffect(activeIndex, userScrolling) {
        if (!userScrolling && activeIndex >= 0 && activeIndex < lines.size) {
            val topOffsetPx = with(density) { -64.dp.roundToPx() }
            runCatching {
                listState.animateScrollToItem(index = activeIndex, scrollOffset = topOffsetPx)
            }
        }
    }

    val lyricStyle = remember {
        TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 37.sp,
            letterSpacing = (-0.45).sp,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onToggleControls() })
            },
    ) {
        when {
            loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.72f),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Loading synced lyrics…",
                        color = Color.White.copy(alpha = 0.58f),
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
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${track.title} · ${track.artists}",
                        color = Color.White.copy(alpha = 0.52f),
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
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.09f to Color.Black,
                                    0.83f to Color.Black,
                                    1.00f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    contentPadding = PaddingValues(
                        start = 26.dp,
                        end = 26.dp,
                        top = 24.dp,
                        bottom = if (controlsVisible) 88.dp else 180.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    itemsIndexed(lines, key = { idx, line -> "${line.timeMs}_$idx" }) { idx, line ->
                        val isActive = idx == activeIndex
                        val isPast = activeIndex >= 0 && idx < activeIndex
                        SweptLyricLineRow(
                            line = line,
                            clock = clock,
                            isActive = isActive,
                            isPast = isPast,
                            style = lyricStyle,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSeek(line.timeMs)
                            },
                        )
                    }
                    item(key = "lyrics_credit") {
                        Text(
                            text = "Lyrics via ${result?.source ?: "Apple Music"}",
                            color = Color.White.copy(alpha = 0.35f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SweptLyricLineRow(
    line: LyricLine,
    clock: MutableLongState,
    isActive: Boolean,
    isPast: Boolean,
    style: TextStyle,
    onClick: () -> Unit,
) {
    var layoutResult by remember(line) { mutableStateOf<TextLayoutResult?>(null) }

    // Subtle lift when line becomes active (matching Apple Music / Laya focus feel)
    val liftScale by animateFloatAsState(
        targetValue = if (isActive) 1.0f else 0.985f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "lyricLineScale",
    )

    val lineStyle = remember(style, line.alignEnd) {
        style.copy(textAlign = if (line.alignEnd) TextAlign.End else TextAlign.Start)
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
                scaleX = liftScale
                scaleY = liftScale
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

        // 2. Real-time horizontal sweeping bright white overlay (Laya sweepTo algorithm)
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
                                colors = if (rtl) listOf(Color.Transparent, Color.Black) else listOf(Color.Black, Color.Transparent),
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
