package com.classical.clone.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.classical.clone.ui.theme.ClassicalMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ParallaxTransitionMode {
    IDLE,
    DRAGGING,
    ANIMATING_POP,
    ANIMATING_PUSH,
}

/**
 * Apple-style 30% parallax navigation host with 1:1 side-aware Predictive Back.
 *
 * - EDGE_LEFT swipe: top pane tracks +progress * width, previous pane glides from -30% -> 0.
 * - EDGE_RIGHT swipe: mirrored — top pane tracks -progress * width, previous pane glides from +30% -> 0.
 * - Forward push & programmatic pop share the same critically damped Apple spring and 30% parallax.
 * - Preserves scroll/UI state across slot promotions via SaveableStateHolder and keeps all transforms
 *   strictly in draw-phase graphicsLayer with hardware-safe sibling edge shadows (TextureView-safe).
 */
@Composable
fun <T : Any> AppleParallaxNavHost(
    stack: List<T>,
    tabKey: Any,
    predictiveBackEnabled: Boolean,
    suppressTransitions: Boolean,
    onPopCommit: () -> Unit,
    modifier: Modifier = Modifier,
    routeKey: (T) -> String = { it.toString() },
    content: @Composable (route: T, isTop: Boolean, onRequestPop: () -> Unit) -> Unit,
) {
    if (stack.isEmpty()) return

    val saveableStateHolder = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val transitionProgress = remember { Animatable(0f) }
    var mode by remember { mutableStateOf(ParallaxTransitionMode.IDLE) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    var trackedTab by remember { mutableStateOf(tabKey) }
    var lastStackSize by remember { mutableIntStateOf(stack.size) }
    var lastTopKey by remember { mutableStateOf(routeKey(stack.last())) }

    val topRoute = stack.last()
    val topKey = routeKey(topRoute)
    val prevRoute = if (stack.size > 1) stack[stack.size - 2] else null
    val prevKey = prevRoute?.let(routeKey)

    LaunchedEffect(tabKey, stack.size, topKey) {
        if (tabKey != trackedTab) {
            trackedTab = tabKey
            lastStackSize = stack.size
            lastTopKey = topKey
            mode = ParallaxTransitionMode.IDLE
            transitionProgress.snapTo(0f)
            return@LaunchedEffect
        }

        val prevSize = lastStackSize
        val prevTop = lastTopKey
        lastStackSize = stack.size
        lastTopKey = topKey

        when {
            stack.size > prevSize -> {
                if (suppressTransitions) {
                    mode = ParallaxTransitionMode.IDLE
                    transitionProgress.snapTo(0f)
                } else {
                    swipeEdge = BackEventCompat.EDGE_LEFT
                    mode = ParallaxTransitionMode.ANIMATING_PUSH
                    transitionProgress.snapTo(1f)
                    try {
                        transitionProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = ClassicalMotion.appleParallaxSpring(),
                        )
                    } finally {
                        if (mode == ParallaxTransitionMode.ANIMATING_PUSH) {
                            mode = ParallaxTransitionMode.IDLE
                        }
                    }
                }
            }

            stack.size < prevSize -> {
                if (prevTop != topKey) {
                    saveableStateHolder.removeState(prevTop)
                }
                if (mode != ParallaxTransitionMode.IDLE) {
                    mode = ParallaxTransitionMode.IDLE
                }
                transitionProgress.snapTo(0f)
            }
        }
    }

    val requestAnimatedPop: () -> Unit = remember(stack.size, suppressTransitions) {
        {
            if (stack.size > 1 &&
                mode != ParallaxTransitionMode.ANIMATING_POP &&
                mode != ParallaxTransitionMode.DRAGGING
            ) {
                if (suppressTransitions) {
                    onPopCommit()
                } else {
                    scope.launch {
                        swipeEdge = BackEventCompat.EDGE_LEFT
                        mode = ParallaxTransitionMode.ANIMATING_POP
                        try {
                            transitionProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = ClassicalMotion.appleParallaxSpring(),
                            )
                        } finally {
                            Snapshot.withMutableSnapshot {
                                mode = ParallaxTransitionMode.IDLE
                                onPopCommit()
                            }
                            transitionProgress.snapTo(0f)
                        }
                    }
                }
            }
        }
    }

    PredictiveBackHandler(enabled = predictiveBackEnabled && stack.size > 1) { progressFlow: Flow<BackEventCompat> ->
        if (mode == ParallaxTransitionMode.ANIMATING_POP) return@PredictiveBackHandler
        var sawGestureEvent = false
        try {
            progressFlow.collect { event ->
                sawGestureEvent = true
                mode = ParallaxTransitionMode.DRAGGING
                swipeEdge = when (event.swipeEdge) {
                    BackEventCompat.EDGE_RIGHT -> BackEventCompat.EDGE_RIGHT
                    else -> BackEventCompat.EDGE_LEFT
                }
                transitionProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            if (!sawGestureEvent) {
                swipeEdge = BackEventCompat.EDGE_LEFT
            }
            mode = ParallaxTransitionMode.ANIMATING_POP
            withContext(NonCancellable) {
                transitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = ClassicalMotion.appleParallaxSpring(),
                )
                Snapshot.withMutableSnapshot {
                    mode = ParallaxTransitionMode.IDLE
                    onPopCommit()
                }
                transitionProgress.snapTo(0f)
            }
        } catch (ce: CancellationException) {
            scope.launch {
                try {
                    transitionProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = ClassicalMotion.appleParallaxSpring(),
                    )
                } finally {
                    if (mode == ParallaxTransitionMode.DRAGGING) {
                        mode = ParallaxTransitionMode.IDLE
                    }
                }
            }
            throw ce
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val shadowWidthDp = 18.dp
        val shadowWidthPx = with(density) { shadowWidthDp.toPx() }
        val showPrevLayer = prevRoute != null && prevKey != null && mode != ParallaxTransitionMode.IDLE
        val isRightEdgePop = (mode == ParallaxTransitionMode.DRAGGING || mode == ParallaxTransitionMode.ANIMATING_POP) &&
            swipeEdge == BackEventCompat.EDGE_RIGHT

        if (showPrevLayer && prevRoute != null && prevKey != null) {
            key(prevKey) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = transitionProgress.value.coerceIn(0f, 1f)
                            translationX = when (mode) {
                                ParallaxTransitionMode.ANIMATING_PUSH -> -0.30f * widthPx * (1f - p)
                                ParallaxTransitionMode.DRAGGING,
                                ParallaxTransitionMode.ANIMATING_POP,
                                -> {
                                    if (isRightEdgePop) {
                                        +0.30f * widthPx * (1f - p)
                                    } else {
                                        -0.30f * widthPx * (1f - p)
                                    }
                                }
                                ParallaxTransitionMode.IDLE -> 0f
                            }
                        },
                ) {
                    saveableStateHolder.SaveableStateProvider(prevKey) {
                        content(prevRoute, false) {}
                    }
                }
            }

            // Input-absorbing dimming scrim over underlying screen (blocks bleed-through taps)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                    .graphicsLayer {
                        val p = transitionProgress.value.coerceIn(0f, 1f)
                        alpha = 0.26f * (1f - p)
                    }
                    .background(Color.Black),
            )

            // Hardware-safe sibling edge shadow next to the moving top pane (avoids TextureView clipping bugs)
            val shadowColors = remember(isRightEdgePop) {
                if (isRightEdgePop) {
                    listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent)
                } else {
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.26f))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(shadowWidthDp)
                    .graphicsLayer {
                        val p = transitionProgress.value.coerceIn(0f, 1f)
                        val topTx = when (mode) {
                            ParallaxTransitionMode.ANIMATING_PUSH -> widthPx * p
                            ParallaxTransitionMode.DRAGGING,
                            ParallaxTransitionMode.ANIMATING_POP,
                            -> if (isRightEdgePop) -widthPx * p else widthPx * p
                            ParallaxTransitionMode.IDLE -> 0f
                        }
                        translationX = if (isRightEdgePop) {
                            topTx + widthPx
                        } else {
                            topTx - shadowWidthPx
                        }
                        alpha = (1f - p).coerceIn(0f, 1f)
                    }
                    .background(Brush.horizontalGradient(shadowColors)),
            )
        }

        key(topKey) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = if (mode == ParallaxTransitionMode.IDLE) 0f else transitionProgress.value.coerceIn(0f, 1f)
                        translationX = when (mode) {
                            ParallaxTransitionMode.IDLE -> 0f
                            ParallaxTransitionMode.ANIMATING_PUSH -> widthPx * p
                            ParallaxTransitionMode.DRAGGING,
                            ParallaxTransitionMode.ANIMATING_POP,
                            -> if (isRightEdgePop) -widthPx * p else widthPx * p
                        }
                    },
            ) {
                saveableStateHolder.SaveableStateProvider(topKey) {
                    content(topRoute, true, requestAnimatedPop)
                }
            }
        }
    }
}
