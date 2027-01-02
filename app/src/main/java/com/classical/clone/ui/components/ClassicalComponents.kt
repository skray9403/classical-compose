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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.Icons
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.theme.LocalClassicalStyleTokens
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
            Box {
                ClassicalPressIconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_more),
                        contentDescription = "More options",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                ClassicalContextMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    ClassicalContextMenuItem(
                        label = "Settings",
                        iconRes = R.drawable.ic_player_info,
                        isNav = true,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialNotesModalSheet(
    data: EditorialSheetData,
    onDismiss: () -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    val sheetRadius = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> 20.dp
        AppDesignStyle.APPLE_MUSIC -> 28.dp
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> 28.dp
    }
    val sheetBg = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
        AppDesignStyle.APPLE_MUSIC -> if (colors.isDark) Color(0xFF161618) else Color(0xFFF2F2F7)
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius),
        containerColor = sheetBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            when (styleTokens.designStyle) {
                AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(data.title, style = typo.title2BoldSerif, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismiss) {
                            Text("Done", style = typo.headline, color = colors.accentPink)
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider, modifier = Modifier.padding(vertical = 10.dp))
                    Text(data.body, style = typo.body, color = colors.labelPrimary, modifier = Modifier.padding(horizontal = 4.dp))
                }
                AppDesignStyle.APPLE_MUSIC -> {
                    val cardBg = if (colors.isDark) Color(0xFF242428) else Color(0xFFFFFFFF)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .padding(16.dp),
                    ) {
                        Text(data.title, style = typo.title3, color = colors.labelPrimary)
                        Spacer(Modifier.height(10.dp))
                        Text(data.body, style = typo.body, color = colors.labelSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFA2D48))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Done", style = typo.headlineBold, color = Color.White)
                    }
                }
                AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
                    val m3Scheme = MaterialTheme.colorScheme
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = m3Scheme.surfaceContainerHigh),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(data.title, style = typo.title3, color = colors.labelPrimary)
                            Spacer(Modifier.height(10.dp))
                            Text(data.body, style = typo.body, color = colors.labelSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(m3Scheme.primaryContainer)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Done", style = typo.headlineBold, color = m3Scheme.onPrimaryContainer)
                    }
                }
            }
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
    val sheetStyleTokens = LocalClassicalStyleTokens.current
    val sheetRadius = when (sheetStyleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> 20.dp
        AppDesignStyle.APPLE_MUSIC -> 28.dp
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> 28.dp
    }
    val sheetBg = when (sheetStyleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
        AppDesignStyle.APPLE_MUSIC -> if (colors.isDark) Color(0xFF161618) else Color(0xFFF2F2F7)
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius),
        containerColor = sheetBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            val cardShape = when (sheetStyleTokens.designStyle) {
                AppDesignStyle.APPLE_MUSIC_CLASSICAL -> RoundedCornerShape(0.dp)
                AppDesignStyle.APPLE_MUSIC -> RoundedCornerShape(16.dp)
                AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> RoundedCornerShape(20.dp)
            }
            val cardBg = when (sheetStyleTokens.designStyle) {
                AppDesignStyle.APPLE_MUSIC_CLASSICAL -> Color.Transparent
                AppDesignStyle.APPLE_MUSIC -> if (colors.isDark) Color(0xFF242428) else Color(0xFFFFFFFF)
                AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(cardBg)
                    .padding(if (sheetStyleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_CLASSICAL) 4.dp else 16.dp),
            ) {
                Text(trait.label, style = typo.title2BoldSerif, color = colors.labelPrimary)
                Spacer(Modifier.height(10.dp))
                Text(description, style = typo.body, color = colors.labelSecondary)
            }
            Spacer(Modifier.height(14.dp))
            val ctaBg = when (sheetStyleTokens.designStyle) {
                AppDesignStyle.APPLE_MUSIC_CLASSICAL -> colors.groupedFill
                AppDesignStyle.APPLE_MUSIC -> Color(0xFFFA2D48)
                AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> MaterialTheme.colorScheme.primaryContainer
            }
            val ctaFg = when (sheetStyleTokens.designStyle) {
                AppDesignStyle.APPLE_MUSIC_CLASSICAL -> colors.labelPrimary
                AppDesignStyle.APPLE_MUSIC -> Color.White
                AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> MaterialTheme.colorScheme.onPrimaryContainer
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(ctaBg)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text("Done", style = typo.headlineBold, color = ctaFg)
            }
        }
    }
}


/**
 * Android 16 Material 3 Expressive segmented card shape:
 * single = 24.dp all; first = 24.dp top / 4.dp bottom; middle = 4.dp; last = 4.dp top / 24.dp bottom.
 */
fun segmentedGroupShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(4.dp)
    }
}

/**
 * 3-Style adaptive card primitive:
 * - APPLE_MUSIC_M3_EXPRESSIVE: native Material 3 tonal Card (zero glassmorphism)
 * - APPLE_MUSIC: frosted glass container + subtle hairline border
 * - APPLE_MUSIC_CLASSICAL: editorial grouped surface + fine border
 */
@Composable
fun ClassicalSurfaceCard(
    modifier: Modifier = Modifier,
    useDarkSurface: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalClassicalStyleTokens.current
    val shape = RoundedCornerShape(tokens.cardCornerRadius)
    val bgColor = if (useDarkSurface) tokens.darkCardContainerColor else tokens.cardContainerColor
    val borderColor = if (useDarkSurface) tokens.darkCardBorderColor else tokens.cardBorderColor
    when (tokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            if (onClick != null) {
                Card(
                    onClick = onClick,
                    modifier = modifier,
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = bgColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    content = content,
                )
            } else {
                Card(
                    modifier = modifier,
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = bgColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    content = content,
                )
            }
        }
        AppDesignStyle.APPLE_MUSIC,
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
            val baseMod = modifier
                .clip(shape)
                .background(bgColor)
                .then(
                    if (tokens.cardBorderWidth > 0.dp && borderColor != Color.Transparent) {
                        Modifier.border(BorderStroke(tokens.cardBorderWidth, borderColor), shape)
                    } else {
                        Modifier
                    }
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            Column(modifier = baseMod, content = content)
        }
    }
}

@Composable
fun SettingsStyleSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalClassicalStyleTokens.current
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    when (tokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
            Text(
                text = title,
                style = typo.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.settingsAccentColor,
                modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            )
        }
        AppDesignStyle.APPLE_MUSIC -> {
            Text(
                text = title.uppercase(),
                style = typo.caption1.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
                color = colors.labelSecondary,
                modifier = modifier.padding(start = 28.dp, end = 28.dp, top = 18.dp, bottom = 7.dp),
            )
        }
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            // Android 16 Expressive Settings relies on 14.dp card-group gaps + tonal icon badges
            Spacer(modifier = modifier.height(10.dp))
        }
    }
}

@Composable
fun SettingsStyleGroup(
    modifier: Modifier = Modifier,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalClassicalStyleTokens.current
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    when (tokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
            Column(modifier = modifier.fillMaxWidth()) {
                content()
                ClassicalDivider(startIndent = 0.dp)
            }
        }
        AppDesignStyle.APPLE_MUSIC -> {
            val shape = RoundedCornerShape(18.dp)
            Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(tokens.settingsCardColor)
                        .border(BorderStroke(0.5.dp, tokens.settingsDividerColor), shape),
                    content = content,
                )
                if (!footer.isNullOrBlank()) {
                    Text(
                        text = footer,
                        style = typo.footnote,
                        color = colors.labelSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            val shape = RoundedCornerShape(24.dp)
            Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = tokens.settingsCardColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    content = content,
                )
                if (!footer.isNullOrBlank()) {
                    Text(
                        text = footer,
                        style = typo.footnote,
                        color = colors.labelSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsStyleRow(
    title: String,
    subtitle: String? = null,
    index: Int = 0,
    count: Int = 1,
    icon: ImageVector? = null,
    badgeGlyph: String = "•",
    badgeContainerDark: Color = Color(0xFF8AB4F8),
    badgeContentDark: Color = Color(0xFF062E6F),
    badgeContainerLight: Color = Color(0xFFD3E3FD),
    badgeContentLight: Color = Color(0xFF041E49),
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tokens = LocalClassicalStyleTokens.current
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val isDark = !tokens.isLightCanvas

    when (tokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = tokens.settingsRowMinHeight)
                    .classicalRowPress(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = typo.body, color = colors.labelPrimary)
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(subtitle, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                if (trailing != null) {
                    Spacer(Modifier.width(12.dp))
                    trailing()
                }
            }
        }

        AppDesignStyle.APPLE_MUSIC -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = tokens.settingsRowMinHeight)
                        .classicalRowPress(onClick = onClick)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = typo.body, color = colors.labelPrimary)
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(subtitle, style = typo.footnote, color = colors.labelSecondary)
                        }
                    }
                    if (trailing != null) {
                        Spacer(Modifier.width(12.dp))
                        trailing()
                    }
                }
                if (index < count - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = tokens.settingsDividerColor,
                    )
                }
            }
        }

        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            val badgeBg = if (isDark) badgeContainerDark else badgeContainerLight
            val badgeFg = if (isDark) badgeContentDark else badgeContentLight
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onClick)
                        .defaultMinSize(minHeight = tokens.settingsRowMinHeight)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(
                                text = badgeGlyph,
                                style = typo.callout.copy(fontWeight = FontWeight.Bold),
                                color = badgeFg,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = typo.callout.copy(fontWeight = FontWeight.Medium), color = colors.labelPrimary)
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(subtitle, style = typo.footnote, color = colors.labelSecondary)
                        }
                    }
                    if (trailing != null) {
                        Spacer(Modifier.width(12.dp))
                        trailing()
                    }
                }
                if (index < count - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                        thickness = 0.5.dp,
                        color = tokens.settingsDividerColor,
                    )
                }
            }
        }
    }
}

@Composable
fun ClassicalStyleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val tokens = LocalClassicalStyleTokens.current
    when (tokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            val scheme = MaterialTheme.colorScheme
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = if (checked) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = scheme.onPrimary,
                    checkedTrackColor = scheme.primary,
                    checkedIconColor = scheme.primary,
                ),
            )
        }
        else -> {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = tokens.settingsAccentColor,
                ),
            )
        }
    }
}


/**
 * Quick-action circle button for Material 3 Expressive context menus (Chrome Android reference).
 */
data class ClassicalQuickAction(
    val contentDescription: String,
    @DrawableRes val iconRes: Int,
    val tint: Color? = null,
    val onClick: () -> Unit,
)

/**
 * Style-aware solid (zero-blur) Context Menu matching all 3 design systems:
 * - Apple Music Classical: boxy 8dp corners, crisp hairline border, trailing icons, thick 6dp group bands
 * - Apple Music: 22dp rounded solid popover, subtle 0.75dp border, leading icons, inset 1dp group dividers
 * - Material 3 Expressive: 24dp surfaceContainerHigh card, optional top circular quick-action row, leading icons + trailing chevrons
 */
@Composable
fun ClassicalContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    forceDark: Boolean = false,
    quickActions: List<ClassicalQuickAction> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalClassicalColors.current
    val styleTokens = LocalClassicalStyleTokens.current
    val dark = forceDark || colors.isDark
    val m3Scheme = MaterialTheme.colorScheme
    val shape = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> RoundedCornerShape(8.dp)
        AppDesignStyle.APPLE_MUSIC -> RoundedCornerShape(22.dp)
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> RoundedCornerShape(24.dp)
    }
    val containerColor = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
        AppDesignStyle.APPLE_MUSIC -> if (dark) Color(0xFF232326) else Color(0xFFF8F8FA)
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> if (forceDark && !colors.isDark) Color(0xFF25262C) else m3Scheme.surfaceContainerHigh
    }
    val borderStroke = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> BorderStroke(0.5.dp, if (dark) Color(0xFF2E2E32) else Color(0xFFD8D8DE))
        AppDesignStyle.APPLE_MUSIC -> BorderStroke(0.75.dp, if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> null
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = borderStroke,
        modifier = modifier.widthIn(min = 236.dp),
    ) {
        if (styleTokens.designStyle == AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE && quickActions.isNotEmpty()) {
            val circleBg = if (forceDark && !colors.isDark) Color(0xFF343640) else m3Scheme.surfaceContainerHighest
            val defaultTint = if (dark) Color(0xFFE4E7F2) else m3Scheme.onSurface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                quickActions.forEach { action ->
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(circleBg)
                            .clickable(onClick = action.onClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(action.iconRes),
                            contentDescription = action.contentDescription,
                            tint = action.tint ?: defaultTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                thickness = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f),
            )
        }
        content()
    }
}

@Composable
fun ClassicalContextMenuItem(
    label: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    forceDark: Boolean = false,
    accentTint: Color? = null,
    isNav: Boolean = false,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val styleTokens = LocalClassicalStyleTokens.current
    val dark = forceDark || colors.isDark
    val fg = accentTint ?: if (dark) Color.White else colors.labelPrimary
    val iconSize = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> 20.dp
        AppDesignStyle.APPLE_MUSIC -> 18.dp
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> 20.dp
    }
    val rowHeight = when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> 48.dp
        else -> 46.dp
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (styleTokens.designStyle) {
            AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
                Text(
                    text = label,
                    style = typo.body,
                    color = fg,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Spacer(Modifier.width(12.dp))
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(iconSize),
                )
            }
            AppDesignStyle.APPLE_MUSIC -> {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = label,
                    style = typo.body,
                    color = fg,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
            AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(iconSize),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    style = typo.body,
                    color = fg,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (isNav) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = fg.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ClassicalContextMenuDivider(
    forceDark: Boolean = false,
) {
    val colors = LocalClassicalColors.current
    val styleTokens = LocalClassicalStyleTokens.current
    val dark = forceDark || colors.isDark
    when (styleTokens.designStyle) {
        AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
            // Thick 6dp tonal separator band (Apple Music Classical reference)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFEFEFF4)),
            )
        }
        AppDesignStyle.APPLE_MUSIC -> {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                thickness = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f),
            )
        }
        AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                thickness = 1.dp,
                color = if (dark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f),
            )
        }
    }
}
