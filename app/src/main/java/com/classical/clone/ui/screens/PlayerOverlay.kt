package com.classical.clone.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.ClassicalRoute
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.MovementTrack
import com.classical.clone.data.PlayerTabMode
import com.classical.clone.data.RepeatMode
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.formatTimecode
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.ClassicalMotion
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.classical.clone.R

// Exact 64.0dp Mini-Player docked directly above the 80dp bottom nav bar
@Composable
fun ClassicalMiniPlayer(
    playback: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current

    Column(modifier = modifier.fillMaxWidth().background(colors.miniPlayerBackground)) {
        ClassicalDivider(startIndent = 0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ClassicalDimens.MiniPlayerHeight)
                .clickable(onClick = onExpand)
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
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(30.dp),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_forward_small),
                    contentDescription = "Next track",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

// Full-screen Now Playing overlay with Artwork / Info / Listening Guide / Queue modes
@Composable
fun ExpandedNowPlayingOverlay(
    playback: PlaybackUiState,
    tabMode: PlayerTabMode,
    isFavorite: Boolean,
    onCollapse: () -> Unit,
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
    val typo = LocalClassicalTypography.current
    val colors = LocalClassicalColors.current
    var showMoreMenu by remember { mutableStateOf(false) }

    // Exact pz1 bouncy spring (0.63246f, 288.0f) for artwork pause/play scale
    val artSize by animateDpAsState(
        targetValue = if (playback.isPlaying) 316.dp else 265.dp,
        animationSpec = ClassicalMotion.bouncySpring(),
        label = "npArtSize",
    )

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101014))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) dragAccum += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccum > 140f) onCollapse()
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                )
            },
    ) {
        // Dynamic blurred real album artwork ambient backdrop (RenderEffect BlurEffect on API 31+)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            track.artwork.secondary,
                            track.artwork.primary,
                            Color(0xFF0A0A0E),
                        ),
                    ),
                ),
        ) {
            if (!track.artwork.uri.isNullOrBlank()) {
                AsyncImage(
                    model = track.artwork.uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.35f
                            scaleY = 1.35f
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                renderEffect = BlurEffect(125f, 125f, TileMode.Decal)
                            }
                            alpha = 0.82f
                        },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCollapse)
                    .padding(top = 10.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f)),
                )
            }

            if (tabMode != PlayerTabMode.ARTWORK) {
                // Exact compact 60dp header when Info / Listening Guide / Queue is open
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.PlayerMetaSideMargin, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClassicalArtwork(
                        palette = track.artwork,
                        modifier = Modifier
                            .size(60.dp)
                            .clickable { onToggleMode(tabMode) },
                        shape = RoundedCornerShape(8.dp),
                        monogramSizeSp = 18,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.composerShort, style = typo.caption2Bold, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
                        Text(track.title, style = typo.headline, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                        Icon(
                            painter = painterResource(if (isFavorite) R.drawable.ic_player_favorite_fill else R.drawable.ic_player_favorite_empty),
                            contentDescription = "Favorite",
                            tint = if (isFavorite) Color(0xFFFF4245) else Color.White,
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(44.dp)) {
                            Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = Color.White)
                        }
                        PlayerOverflowMenu(
                            expanded = showMoreMenu,
                            isFavorite = isFavorite,
                            track = track,
                            onDismiss = { showMoreMenu = false },
                            onToggleFavorite = onToggleFavorite,
                            onNavigateFromPlayer = onNavigateFromPlayer,
                            onMessage = onMessage,
                        )
                    }
                }
            }

            // Center Mode Switcher (Artwork / Info / Listening Guide / Queue)
            AnimatedContent(
                targetState = tabMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "playerModeContent",
            ) { mode ->
                when (mode) {
                    PlayerTabMode.ARTWORK -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                ClassicalArtwork(
                                    palette = track.artwork,
                                    modifier = Modifier
                                        .size(artSize)
                                        .shadow(24.dp, RoundedCornerShape(12.dp)),
                                    shape = RoundedCornerShape(12.dp),
                                    monogramSizeSp = 72,
                                )
                            }
                            // Metadata block at exact 32dp side margins
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = ClassicalDimens.PlayerMetaSideMargin),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.composerShort, style = typo.caption2Bold, color = Color.White.copy(alpha = 0.72f))
                                    Spacer(Modifier.height(2.dp))
                                    Text(track.title, style = typo.headlineBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(track.artists, style = typo.subhead, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        painter = painterResource(if (isFavorite) R.drawable.ic_player_favorite_fill else R.drawable.ic_player_favorite_empty),
                                        contentDescription = "Favorite",
                                        tint = if (isFavorite) Color(0xFFFF4245) else Color.White,
                                    )
                                }
                                Box {
                                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(44.dp)) {
                                        Icon(painterResource(R.drawable.ic_more), contentDescription = "More options", tint = Color.White)
                                    }
                                    PlayerOverflowMenu(
                                        expanded = showMoreMenu,
                                        isFavorite = isFavorite,
                                        track = track,
                                        onDismiss = { showMoreMenu = false },
                                        onToggleFavorite = onToggleFavorite,
                                        onNavigateFromPlayer = onNavigateFromPlayer,
                                        onMessage = onMessage,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    PlayerTabMode.INFO -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (track.booklet != null) {
                                item(key = "info_booklet") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .clickable { onOpenBooklet(track.booklet) }
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(painterResource(R.drawable.ic_booklet_player_metadata), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(14.dp))
                                        Text("Album Booklet", style = typo.headline, color = Color.White, modifier = Modifier.weight(1f))
                                        Icon(painterResource(R.drawable.ic_chevron_small), contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                            }
                            item(key = "info_composer") {
                                InfoMetadataBlock("COMPOSER", track.composerName)
                            }
                            item(key = "info_work") {
                                InfoMetadataBlock("WORK & MOVEMENT", "${track.workTitle}\n${track.catalogNumber} · ${track.title}")
                            }
                            item(key = "info_artists") {
                                InfoMetadataBlock("PERFORMING ARTISTS", track.artists)
                            }
                            if (track.conductor.isNotBlank()) {
                                item(key = "info_conductor") { InfoMetadataBlock("CONDUCTOR", track.conductor) }
                            }
                            if (track.orchestra.isNotBlank()) {
                                item(key = "info_orchestra") { InfoMetadataBlock("ORCHESTRA", track.orchestra) }
                            }
                            item(key = "info_label") {
                                InfoMetadataBlock("RECORD LABEL", track.recordLabel)
                            }
                        }
                    }

                    PlayerTabMode.LISTENING_GUIDE -> {
                        // Exact kit spacing: 15dp platter padding, 50dp segment spacing, 8dp eyebrow spacing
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
                                        .clickable { onSeek(seg.startTimeMs) }
                                        .padding(ClassicalDimens.ListeningGuidePlatterPadding),
                                ) {
                                    Text(
                                        text = "${seg.eyebrow} · ${formatTimecode(seg.startTimeMs)}",
                                        style = typo.caption2Bold,
                                        color = if (isActive) Color(0xFFFF4245) else Color.White.copy(alpha = 0.55f),
                                    )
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
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            item(key = "q_hdr") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Continue playing", style = typo.headlineBold, color = Color.White)
                                        Text("Classical Station", style = typo.footnote, color = Color.White.copy(alpha = 0.65f))
                                    }
                                    IconButton(onClick = onCycleRepeat, modifier = Modifier.size(48.dp)) {
                                        val tint = if (playback.repeatMode == RepeatMode.OFF) Color.White.copy(alpha = 0.5f) else Color(0xFFFF4245)
                                        Icon(
                                            painter = painterResource(when (playback.repeatMode) { RepeatMode.ONE -> R.drawable.ic_player_repeat_one_selected; RepeatMode.ALL -> R.drawable.ic_player_repeat_all_selected; RepeatMode.OFF -> R.drawable.ic_player_repeat }),
                                            contentDescription = "Repeat",
                                            tint = tint,
                                        )
                                    }
                                }
                            }
                            itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, qTrack ->
                                val isCur = idx == playback.currentIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCur) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                                        .clickable { onPlayQueueIndex(idx) }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ClassicalArtwork(qTrack.artwork, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(6.dp), monogramSizeSp = 14)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(qTrack.title, style = typo.subhead, color = if (isCur) Color(0xFFFF4245) else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(qTrack.artists, style = typo.caption1, color = Color.White.copy(alpha = 0.68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (idx > 0) {
                                        IconButton(onClick = { onMoveQueueItem(idx, idx - 1) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (idx < playback.queue.lastIndex) {
                                        IconButton(onClick = { onMoveQueueItem(idx, idx + 1) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Scrubber hidden in Queue mode just like live Apple Music Classical (06c_player_queue.xml)
            if (tabMode != PlayerTabMode.QUEUE) {
                val dur = playback.durationMs.coerceAtLeast(1L)
                val progress = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.PlayerSideMargin),
                ) {
                    Slider(
                        value = progress,
                        onValueChange = { frac -> onSeek((frac * dur).toLong()) },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatTimecode(playback.positionMs), style = typo.timecode, color = Color.White.copy(alpha = 0.72f))
                        Text("-${formatTimecode((dur - playback.positionMs).coerceAtLeast(0L))}", style = typo.timecode, color = Color.White.copy(alpha = 0.72f))
                    }
                }
            }

            // Transport row: exact 64x64dp Rewind / Play-Pause / Forward
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPrev, modifier = Modifier.size(64.dp)) {
                    Icon(painterResource(R.drawable.ic_rewind), contentDescription = "Previous track", tint = Color.White, modifier = Modifier.size(38.dp))
                }
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(64.dp)) {
                    Icon(
                        painter = painterResource(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(46.dp),
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(64.dp)) {
                    Icon(painterResource(R.drawable.ic_forward), contentDescription = "Next track", tint = Color.White, modifier = Modifier.size(38.dp))
                }
            }

            // Bottom action bar: Info / Listening Guide (if available) / Cast / Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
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
                IconButton(onClick = onOpenCast, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_cast), contentDescription = "Cast", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(26.dp))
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

@Composable
private fun PlayerBottomToggleIcon(
    iconRes: Int,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun InfoMetadataBlock(caption: String, body: String) {
    val typo = LocalClassicalTypography.current
    Column {
        Text(caption, style = typo.caption2Bold, color = Color.White.copy(alpha = 0.62f))
        Spacer(Modifier.height(4.dp))
        Text(body, style = typo.title3, color = Color.White)
    }
}

@Composable
private fun PlayerOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    track: MovementTrack,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onNavigateFromPlayer: (ClassicalRoute) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
    ) {
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Undo Favorite" else "Favorite", style = typo.body, color = colors.labelPrimary) },
            onClick = { onDismiss(); onToggleFavorite() },
        )
        DropdownMenuItem(
            text = { Text("Go to Recording", style = typo.body, color = colors.labelPrimary) },
            onClick = { onDismiss(); onNavigateFromPlayer(ClassicalRoute.RecordingDetail(track.recordingId)) },
        )
        DropdownMenuItem(
            text = { Text("Go to Work", style = typo.body, color = colors.labelPrimary) },
            onClick = { onDismiss(); onNavigateFromPlayer(ClassicalRoute.WorkDetail(track.workId)) },
        )
        DropdownMenuItem(
            text = { Text("Share Album…", style = typo.body, color = colors.labelPrimary) },
            onClick = { onDismiss(); onMessage("Shared ${track.workTitle}") },
        )
    }
}
