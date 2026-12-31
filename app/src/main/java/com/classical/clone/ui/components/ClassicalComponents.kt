package com.classical.clone.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.classical.clone.EditorialSheetData
import com.classical.clone.R
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.AudioTrait
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import com.classical.clone.ui.theme.NewYorkSerifFamily
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

fun formatTimecode(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

/**
 * Authentic Apple Music Classical pz1 press-scale spring modifier
 * (dampingRatio = 0.63246f, stiffness = 288.0f), zero rectangular ripple.
 */
fun Modifier.classicalPressScale(
    targetScale: Float = ClassicalMotion.PressScaleCard,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = if (pressed) ClassicalMotion.spatialFast() else ClassicalMotion.crispSpring(),
        label = "classicalPressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = {
                if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

fun Modifier.classicalRowPress(
    targetScale: Float = 0.985f,
    highlightColor: Color = Color.Unspecified,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val fallbackHighlight = LocalClassicalColors.current.labelPrimary
    val resolvedHighlight = if (highlightColor != Color.Unspecified) highlightColor else fallbackHighlight
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = if (pressed) ClassicalMotion.spatialFast() else ClassicalMotion.crispSpring(),
        label = "classicalRowPressScale",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.08f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 90 else 160),
        label = "classicalRowPressScrim",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (scrimAlpha > 0.001f) {
                drawRect(color = resolvedHighlight.copy(alpha = scrimAlpha))
            }
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = {
                if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

@Composable
fun ClassicalPressIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    targetScale: Float = ClassicalMotion.PressScaleButton,
    haptic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = if (pressed) ClassicalMotion.spatialFast() else ClassicalMotion.crispSpring(),
        label = "classicalIconPressScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (haptic) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun ClassicalMenuIcon(
    @DrawableRes resId: Int,
    tint: Color = LocalClassicalColors.current.labelPrimary,
) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
    )
}

/**
 * Scroll-linked collapsing header matching original Apple Music Classical v4.1:
 * Black Cast & More icons on light screens, smooth GPU alpha crossfade (zero layout jump).
 */
@Composable
fun ClassicalCollapsingTopBar(
    title: String,
    collapseFraction: Float,
    onOpenCast: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showMoreMenu by remember { mutableStateOf(false) }
    val barAlpha by animateFloatAsState(
        targetValue = collapseFraction.coerceIn(0f, 1f),
        animationSpec = tween(140, easing = ClassicalMotion.StandardEasing),
        label = "collapsingBarAlpha",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = ClassicalDimens.ScreenSideMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = typo.headlineBoldSerif,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = barAlpha },
            )
            ClassicalPressIconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_cast),
                    contentDescription = "Chromecast",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Box {
                ClassicalPressIconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more),
                        contentDescription = "More options",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("Settings", style = typo.body, color = colors.labelPrimary) },
                        trailingIcon = { ClassicalMenuIcon(R.drawable.ic_player_info) },
                        onClick = {
                            showMoreMenu = false
                            onOpenSettings()
                        },
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.divider.copy(alpha = barAlpha * 0.45f),
        )
    }
}

@Composable
fun ClassicalArtwork(
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(ClassicalDimens.CornerRadiusL),
    showMonogram: Boolean = true,
    monogramSizeSp: Int = 26,
    isPerson: Boolean = false,
) {
    val colors = LocalClassicalColors.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.primary, palette.secondary, palette.primary.copy(alpha = 0.92f)),
                ),
            )
            .border(ClassicalDimens.ImageBorderWidth, colors.labelQuaternary, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (palette.uri.isNullOrBlank()) {
            Icon(
                painter = painterResource(if (isPerson) R.drawable.ic_people_placeholder else R.drawable.bg_placeholder),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.24f),
                modifier = Modifier.fillMaxSize(0.56f),
            )
            if (showMonogram) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(palette.accent.copy(alpha = 0.28f), Color.Transparent),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = palette.monogram,
                        fontFamily = NewYorkSerifFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = monogramSizeSp.sp,
                        color = palette.accent.copy(alpha = 0.92f),
                        maxLines = 1,
                    )
                }
            }
        } else {
            val ctx = LocalContext.current
            AsyncImage(
                model = remember(palette.uri) {
                    ImageRequest.Builder(ctx)
                        .data(palette.uri)
                        .crossfade(true)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun ClassicalSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    showChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(
                if (onClick != null) {
                    Modifier.classicalPressScale(
                        targetScale = 0.98f,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = typo.title2BoldSerif,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showChevron && onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_small),
                contentDescription = null,
                tint = colors.labelSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Exact full-pill CircleShape light-gray Play button with black icon & black label
 * matching original Apple Music Classical v4.1 (1000149585.png).
 */
@Composable
fun ClassicalPlayPill(
    label: String = "Play",
    modifier: Modifier = Modifier,
    width: Dp = 230.dp,
    onClick: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current

    Row(
        modifier = modifier
            .classicalPressScale(ClassicalMotion.PressScaleButton, onClick = onClick)
            .width(width)
            .height(48.dp)
            .clip(CircleShape)
            .background(colors.groupedFill),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_play_small),
            contentDescription = label,
            tint = colors.labelPrimary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = typo.headline,
            color = colors.labelPrimary,
        )
    }
}

// Exact kit spec: 16dp total box, 4dp bar width, 1dp gap between 3 bars
@Composable
fun DancingEqualizerBars(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "eqBars")
    val b1 by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq1",
    )
    val b2 by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq2",
    )
    val b3 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), AnimRepeatMode.Reverse),
        label = "eq3",
    )
    Row(
        modifier = modifier.size(16.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(if (isPlaying) b1 else 0.3f, if (isPlaying) b2 else 0.6f, if (isPlaying) b3 else 0.4f).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((16f * frac).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint),
            )
        }
    }
}

@Composable
fun AudioTraitsInlineRow(
    year: Int?,
    traits: List<AudioTrait>,
    onTraitClick: (AudioTrait) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (year != null) {
            Text(
                text = year.toString(),
                style = typo.caption1,
                color = colors.labelSecondary,
            )
        }
        traits.forEach { trait ->
            if (year != null || trait != traits.first()) {
                Text("·", style = typo.caption1, color = colors.labelTertiary)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onTraitClick(trait) }
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val iconRes = when (trait) {
                    AudioTrait.HI_RES_LOSSLESS, AudioTrait.LOSSLESS -> R.drawable.ic_audio_trait_lossless
                    AudioTrait.DOLBY_ATMOS -> R.drawable.ic_audio_trait_dolby_atmos_icon
                    AudioTrait.APPLE_DIGITAL_MASTER -> R.drawable.ic_audio_trait_apple_digital_master
                    AudioTrait.LISTENING_GUIDE -> R.drawable.ic_listening_guide_header_badge
                }
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = trait.label,
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = trait.label,
                    style = typo.caption1,
                    color = colors.labelSecondary,
                )
            }
        }
    }
}

@Composable
fun ClassicalDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = ClassicalDimens.ScreenSideMargin,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = LocalClassicalColors.current.divider.copy(alpha = 0.45f),
    )
}

@Composable
fun CastDeviceDialog(onDismiss: () -> Unit) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        icon = { Icon(painterResource(R.drawable.ic_cast), contentDescription = null, tint = colors.systemBlue, modifier = Modifier.size(24.dp)) },
        title = { Text("Cast to", style = typo.headlineBold, color = colors.labelPrimary) },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = colors.systemBlue,
                )
                Text("Looking for devices...", style = typo.subhead, color = colors.labelSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", style = typo.headline, color = colors.systemBlue)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialNotesModalSheet(
    data: EditorialSheetData,
    onDismiss: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = data.title,
                    style = typo.title2BoldSerif,
                    color = colors.labelPrimary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismiss) {
                    Text("Done", style = typo.headline, color = colors.systemBlue)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = data.body,
                style = typo.body,
                color = colors.labelPrimary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTraitInfoSheet(
    trait: AudioTrait,
    onDismiss: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val description = when (trait) {
        AudioTrait.HI_RES_LOSSLESS -> "Hi-Res Lossless uses lossless audio up to 24-bit/192 kHz, providing the highest resolution possible."
        AudioTrait.LOSSLESS -> "Lossless preserves every detail of the original studio master recording."
        AudioTrait.DOLBY_ATMOS -> "Dolby Atmos is an immersive audio experience that surrounds you with sound from all sides, including above."
        AudioTrait.APPLE_DIGITAL_MASTER -> "Mastered specifically to preserve subtle dynamic range and orchestral clarity."
        AudioTrait.LISTENING_GUIDE -> "Read synchronized commentary about each part of this work as you listen."
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(trait.label, style = typo.title2BoldSerif, color = colors.labelPrimary)
            Spacer(Modifier.height(10.dp))
            Text(description, style = typo.body, color = colors.labelSecondary)
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(colors.groupedFill)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text("Done", style = typo.headline, color = colors.labelPrimary)
            }
        }
    }
}
