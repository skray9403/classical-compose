package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    onDownloadPlaylist: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val totalMin = (playlist.tracks.sumOf { it.durationMs } / 60_000L).coerceAtLeast(0L)
    val subtitle = if (playlist.tracks.isEmpty()) {
        "No songs yet"
    } else {
        val countLabel = if (playlist.tracks.size == 1) "1 song" else "${playlist.tracks.size} songs"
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
            if (playlist.tracks.isNotEmpty()) {
                ClassicalPressIconButton(onClick = onDownloadPlaylist, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download playlist", tint = colors.labelPrimary)
                }
            }
            ClassicalPressIconButton(onClick = { showRenameDialog = true }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist", tint = colors.labelPrimary)
            }
            ClassicalPressIconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = colors.labelPrimary)
            }
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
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
                    val art = ArtworkPalette(
                        primary = Color(0xFF282830),
                        secondary = Color(0xFF42424E),
                        accent = Color(0xFFFA2D48),
                        monogram = playlist.name.take(2).uppercase(),
                        uri = playlist.artworkUri,
                    )
                    ClassicalArtwork(
                        palette = art,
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
                            onClick = { if (playlist.tracks.isNotEmpty()) onPlayTracks(playlist.tracks, 0) },
                            enabled = playlist.tracks.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPink, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", style = typo.headline)
                        }
                        OutlinedButton(
                            onClick = onShufflePlay,
                            enabled = playlist.tracks.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Shuffle", style = typo.headline, color = colors.accentPink)
                        }
                    }
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            if (playlist.tracks.isEmpty()) {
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
                            "Add tracks from Library to build this playlist.",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else {
                itemsIndexed(playlist.tracks, key = { _, t -> t.id }) { idx, track ->
                    val isCurrent = track.id == currentTrackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(playlist.tracks, idx) }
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
                        if (idx > 0) {
                            IconButton(onClick = { onMoveTrack(idx, idx - 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < playlist.tracks.lastIndex) {
                            IconButton(onClick = { onMoveTrack(idx, idx + 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = colors.labelSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { onRemoveTrack(track.id) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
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
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .classicalRowPress {
                                    onSelectPlaylist(pl.id)
                                    onDismiss()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, style = typo.body, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val cnt = if (pl.tracks.size == 1) "1 song" else "${pl.tracks.size} songs"
                                Text(cnt, style = typo.footnote, color = colors.labelSecondary)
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
