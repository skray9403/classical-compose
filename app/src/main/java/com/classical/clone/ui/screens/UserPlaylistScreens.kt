package com.classical.clone.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.classical.clone.R
import com.classical.clone.UserPlaylistUi
import com.classical.clone.data.ArtworkPalette
import com.classical.clone.data.MovementTrack
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.classicalRowPress
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlaylistMosaicArtwork(
    playlist: UserPlaylistUi,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    monogramSizeSp: Int = 24,
) {
    val distinctUris = remember(playlist.tracks) {
        playlist.tracks
            .mapNotNull { it.artwork.uri?.takeIf { u -> u.isNotBlank() } }
            .distinct()
            .take(4)
    }
    if (distinctUris.size >= 4) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(Color(0xFF282830)),
        ) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AsyncImage(
                    model = distinctUris[0],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = distinctUris[1],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AsyncImage(
                    model = distinctUris[2],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                AsyncImage(
                    model = distinctUris[3],
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    } else {
        val art = ArtworkPalette(
            primary = Color(0xFF282830),
            secondary = Color(0xFF42424E),
            accent = Color(0xFFFA2D48),
            monogram = playlist.name.take(2).uppercase().ifBlank { "PL" },
            uri = playlist.artworkUri ?: distinctUris.firstOrNull(),
        )
        ClassicalArtwork(
            palette = art,
            modifier = modifier,
            shape = shape,
            monogramSizeSp = monogramSizeSp,
        )
    }
}

@Composable
fun UserPlaylistDetailScreen(
    playlist: UserPlaylistUi,
    currentTrackId: String?,
    onBack: () -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onShufflePlay: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onRemoveTrack: (String) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onReorderTracks: (List<String>) -> Unit = {},
    onDownloadPlaylist: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    var localTracks by remember(playlist.id) { mutableStateOf(playlist.tracks.distinctBy { it.id }) }
    var draggedTrackId by remember(playlist.id) { mutableStateOf<String?>(null) }
    var draggedOffsetY by remember(playlist.id) { mutableFloatStateOf(0f) }
    var pendingOrderIds by remember(playlist.id) { mutableStateOf<List<String>?>(null) }

    LaunchedEffect(playlist.tracks, draggedTrackId, pendingOrderIds) {
        val incoming = playlist.tracks.distinctBy { it.id }
        val activeDrag = draggedTrackId
        if (activeDrag != null && incoming.none { it.id == activeDrag }) {
            draggedTrackId = null
            draggedOffsetY = 0f
            pendingOrderIds = null
            localTracks = incoming
            return@LaunchedEffect
        }
        if (draggedTrackId == null) {
            val pending = pendingOrderIds
            if (pending == null) {
                localTracks = incoming
            } else if (incoming.map { it.id } == pending) {
                pendingOrderIds = null
                localTracks = incoming
            }
        }
    }

    val totalMin = (localTracks.sumOf { it.durationMs } / 60_000L).coerceAtLeast(0L)
    val subtitle = if (localTracks.isEmpty()) {
        "No songs yet"
    } else {
        val countLabel = if (localTracks.size == 1) "1 song" else "${localTracks.size} songs"
        if (totalMin > 0L) "$countLabel · $totalMin min" else countLabel
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = colors.labelPrimary)
            }
            Text(
                text = playlist.name,
                style = typo.title3,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (localTracks.isNotEmpty()) {
                ClassicalPressIconButton(onClick = onDownloadPlaylist, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download playlist", tint = colors.labelPrimary)
                }
            }
            ClassicalPressIconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist", tint = colors.labelPrimary)
            }
            ClassicalPressIconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = colors.labelPrimary)
            }
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "pl_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PlaylistMosaicArtwork(
                        playlist = playlist.copy(tracks = localTracks),
                        modifier = Modifier.size(180.dp),
                        shape = RoundedCornerShape(14.dp),
                        monogramSizeSp = 40,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(playlist.name, style = typo.title2, color = colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(subtitle, style = typo.footnote, color = colors.labelSecondary)
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { if (localTracks.isNotEmpty()) onPlayTracks(localTracks, 0) },
                            enabled = localTracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPink, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", style = typo.headline)
                        }
                        OutlinedButton(
                            onClick = onShufflePlay,
                            enabled = localTracks.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", style = typo.headline, color = colors.accentPink)
                        }
                    }
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            if (localTracks.isEmpty()) {
                item(key = "pl_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No songs yet", style = typo.headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Add tracks from the player menu or Library to build this playlist.",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else {
                itemsIndexed(localTracks, key = { _, t -> t.id }) { idx, track ->
                    val isCurrent = track.id == currentTrackId
                    val rowHaptic = LocalHapticFeedback.current
                    val rowDensity = LocalDensity.current
                    val touchSlopPx = LocalViewConfiguration.current.touchSlop
                    val defaultRowStepPx = with(rowDensity) { 64.dp.toPx() }
                    val swipeRemoveThresholdPx = with(rowDensity) { 96.dp.toPx() }
                    val latestIdx by rememberUpdatedState(idx)
                    val latestTracks by rememberUpdatedState(localTracks)
                    val isDraggingRow = draggedTrackId == track.id
                    val activeDragY = if (isDraggingRow) draggedOffsetY else 0f
                    var isSwipingRow by remember(track.id) { mutableStateOf(false) }
                    var swipeOffsetX by remember(track.id) { mutableFloatStateOf(0f) }
                    val animatedSwipeX by animateFloatAsState(
                        targetValue = swipeOffsetX,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "playlistSwipeSnap",
                    )
                    val visualSwipeX = if (isSwipingRow) swipeOffsetX else animatedSwipeX
                    val rowScale by animateFloatAsState(
                        targetValue = if (isDraggingRow) 1.03f else 1.0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "playlistRowScale",
                    )

                    Column(modifier = Modifier.fillMaxWidth().animateItem()) {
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
                                        .background(Color(0xFFD93025).copy(alpha = 0.25f + 0.65f * revealAlpha)),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text(
                                        text = "Remove",
                                        style = typo.caption1.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White.copy(alpha = revealAlpha),
                                        modifier = Modifier.padding(end = 20.dp),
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
                                    .background(if (isDraggingRow) colors.surfaceElevated else colors.background)
                                    .semantics {
                                        customActions = buildList {
                                            if (latestIdx > 0) {
                                                add(
                                                    CustomAccessibilityAction("Move ${track.title} up") {
                                                        val cur = latestIdx
                                                        if (cur > 0) {
                                                            val next = latestTracks.toMutableList().apply {
                                                                add(cur - 1, removeAt(cur))
                                                            }
                                                            val ids = next.map { it.id }
                                                            localTracks = next
                                                            pendingOrderIds = ids
                                                            onReorderTracks(ids)
                                                        }
                                                        true
                                                    },
                                                )
                                            }
                                            if (latestIdx < latestTracks.lastIndex) {
                                                add(
                                                    CustomAccessibilityAction("Move ${track.title} down") {
                                                        val cur = latestIdx
                                                        if (cur < latestTracks.lastIndex) {
                                                            val next = latestTracks.toMutableList().apply {
                                                                add(cur + 1, removeAt(cur))
                                                            }
                                                            val ids = next.map { it.id }
                                                            localTracks = next
                                                            pendingOrderIds = ids
                                                            onReorderTracks(ids)
                                                        }
                                                        true
                                                    },
                                                )
                                            }
                                            add(
                                                CustomAccessibilityAction("Remove ${track.title} from playlist") {
                                                    pendingOrderIds = null
                                                    localTracks = latestTracks.filterNot { it.id == track.id }
                                                    onRemoveTrack(track.id)
                                                    true
                                                },
                                            )
                                        }
                                    }
                                    .pointerInput(track.id) {
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                if (draggedTrackId == null) isSwipingRow = true
                                            },
                                            onHorizontalDrag = { change, dragAmount ->
                                                if (draggedTrackId != null) return@detectHorizontalDragGestures
                                                val next = (swipeOffsetX + dragAmount).coerceIn(-swipeRemoveThresholdPx * 1.4f, 0f)
                                                if (next < 0f || swipeOffsetX < 0f) {
                                                    change.consume()
                                                    swipeOffsetX = next
                                                }
                                            },
                                            onDragEnd = {
                                                isSwipingRow = false
                                                if (draggedTrackId == null && swipeOffsetX <= -swipeRemoveThresholdPx) {
                                                    rowHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    pendingOrderIds = null
                                                    localTracks = latestTracks.filterNot { it.id == track.id }
                                                    onRemoveTrack(track.id)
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
                                        onClick = {
                                            if (!isDraggingRow && abs(swipeOffsetX) <= touchSlopPx) {
                                                onPlayTracks(latestTracks, latestIdx)
                                            }
                                        },
                                    )
                                    .padding(start = ClassicalDimens.ScreenSideMargin, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                                        text = track.title,
                                        style = typo.body,
                                        color = if (isCurrent) colors.accentPink else colors.labelPrimary,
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
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clearAndSetSemantics {}
                                        .pointerInput(track.id) {
                                            var currentIdx = latestIdx
                                            var didReorder = false
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    currentIdx = latestIdx
                                                    didReorder = false
                                                    draggedTrackId = track.id
                                                    draggedOffsetY = 0f
                                                    rowHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val stepPx = listState.layoutInfo.visibleItemsInfo
                                                        .firstOrNull { it.key == track.id }
                                                        ?.size
                                                        ?.toFloat()
                                                        ?.takeIf { it > 0f }
                                                        ?: defaultRowStepPx
                                                    draggedOffsetY += dragAmount
                                                    val steps = (draggedOffsetY / stepPx).roundToInt()
                                                    if (steps != 0) {
                                                        val list = latestTracks
                                                        val target = (currentIdx + steps).coerceIn(0, list.lastIndex.coerceAtLeast(0))
                                                        if (target != currentIdx && currentIdx in list.indices) {
                                                            val mutable = list.toMutableList()
                                                            val moved = mutable.removeAt(currentIdx)
                                                            mutable.add(target, moved)
                                                            localTracks = mutable
                                                            draggedOffsetY -= (target - currentIdx) * stepPx
                                                            currentIdx = target
                                                            didReorder = true
                                                            rowHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    val finalIds = latestTracks.map { it.id }
                                                    draggedTrackId = null
                                                    draggedOffsetY = 0f
                                                    if (didReorder) {
                                                        pendingOrderIds = finalIds
                                                        onReorderTracks(finalIds)
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggedTrackId = null
                                                    draggedOffsetY = 0f
                                                    pendingOrderIds = null
                                                    localTracks = playlist.tracks.distinctBy { it.id }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit_drag),
                                        contentDescription = null,
                                        tint = if (isDraggingRow) colors.labelPrimary else colors.labelTertiary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        ClassicalDivider(startIndent = 76.dp)
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        CreateOrRenamePlaylistDialog(
            title = "Rename playlist",
            confirmLabel = "Save",
            initialName = playlist.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                onRename(newName)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Delete playlist?", style = typo.headlineBold, color = colors.labelPrimary) },
            text = { Text("'${playlist.name}' will be removed from your library.", style = typo.body, color = colors.labelSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                    onBack()
                }) {
                    Text("Delete", style = typo.headline, color = colors.accentPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", style = typo.headline, color = colors.labelSecondary)
                }
            },
        )
    }
}

@Composable
fun CreateOrRenamePlaylistDialog(
    title: String = "New playlist",
    confirmLabel: String = "Create",
    initialName: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var text by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        title = { Text(title, style = typo.headlineBold, color = colors.labelPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Playlist name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
            ) {
                Text(confirmLabel, style = typo.headline, color = colors.systemBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = typo.headline, color = colors.labelSecondary)
            }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    track: MovementTrack,
    playlists: List<UserPlaylistUi>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showCreate by remember { mutableStateOf(false) }

    if (showCreate) {
        CreateOrRenamePlaylistDialog(
            title = "New playlist",
            confirmLabel = "Create & add",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreate = false
                onDismiss()
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        title = {
            Column {
                Text("Add to playlist", style = typo.headlineBold, color = colors.labelPrimary)
                Text(track.title, style = typo.footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .classicalRowPress { showCreate = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.systemBlue, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("New playlist", style = typo.body, color = colors.systemBlue)
                }
                if (playlists.isNotEmpty()) {
                    ClassicalDivider(startIndent = 0.dp)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val alreadyAdded = remember(pl.tracks, track.id) {
                                pl.tracks.any { it.id == track.id }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .semantics {
                                        if (alreadyAdded) stateDescription = "Already in playlist"
                                    }
                                    .then(
                                        if (!alreadyAdded) {
                                            Modifier.classicalRowPress {
                                                onSelectPlaylist(pl.id)
                                                onDismiss()
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PlaylistMosaicArtwork(
                                    playlist = pl,
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    monogramSizeSp = 14,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = typo.body,
                                        color = if (alreadyAdded) colors.labelSecondary else colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val cnt = if (pl.tracks.size == 1) "1 song" else "${pl.tracks.size} songs"
                                    Text(
                                        text = if (alreadyAdded) "$cnt · Added" else cnt,
                                        style = typo.footnote,
                                        color = colors.labelSecondary,
                                    )
                                }
                                if (alreadyAdded) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Already in playlist",
                                        tint = colors.accentPink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", style = typo.headline, color = colors.labelSecondary)
            }
        },
    )
}
