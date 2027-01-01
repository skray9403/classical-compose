package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.R
import com.classical.clone.data.MovementTrack
import com.classical.clone.ui.components.ClassicalArtwork
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.ClassicalSectionHeading
import com.classical.clone.ui.components.classicalRowPress
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography

@Composable
fun DownloadsManagerScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onPlayTracks: (List<MovementTrack>, Int) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onRefreshStorage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.downloadedTracks.size) { onRefreshStorage() }

    val usedMb = uiState.offlineStorageBytes / (1024.0 * 1024.0)
    val activeEntries = uiState.downloadProgress.entries.toList()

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
            Text("Downloads", style = typo.title3, color = colors.labelPrimary, modifier = Modifier.weight(1f))
            if (uiState.downloadedTracks.isNotEmpty()) {
                TextButton(onClick = { showClearConfirm = true }) {
                    Text("Clear all", style = typo.headline, color = colors.accentPink)
                }
            }
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp),
        ) {
            item(key = "dl_summary") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val cnt = if (uiState.downloadedTracks.size == 1) "1 song" else "${uiState.downloadedTracks.size} songs"
                        Text(
                            text = String.format(java.util.Locale.US, "%s · %.1f MB stored offline", cnt, usedMb),
                            style = typo.body,
                            color = colors.labelPrimary,
                        )
                        Text(
                            text = if (uiState.losslessAudioEnabled) "Quality: Lossless FLAC (follows Audio Quality)" else "Quality: High Efficiency (follows Audio Quality)",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            if (activeEntries.isNotEmpty()) {
                item(key = "dl_active_hdr") {
                    Spacer(Modifier.height(12.dp))
                    ClassicalSectionHeading(title = "Downloading (${activeEntries.size})", showChevron = false)
                }
                items(activeEntries, key = { "act_${it.key}" }) { (trackId, progress) ->
                    val title = uiState.activeDownloadTitles[trackId] ?: trackId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = ClassicalDimens.ScreenSideMargin, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = title,
                                    style = typo.body,
                                    color = colors.labelPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (progress < 0f) "Preparing…" else "${(progress * 100f).toInt()}%",
                                    style = typo.footnote,
                                    color = colors.systemBlue,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (progress < 0f) {
                                LinearProgressIndicator(
                                    color = colors.systemBlue,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0f, 1f) },
                                    color = colors.systemBlue,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                        IconButton(onClick = { onCancelDownload(trackId) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel download", tint = colors.labelSecondary)
                        }
                    }
                    ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                }
            }

            if (uiState.downloadedTracks.isEmpty() && activeEntries.isEmpty()) {
                item(key = "dl_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("No downloads yet", style = typo.headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Download songs or playlists to listen offline.",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                }
            } else if (uiState.downloadedTracks.isNotEmpty()) {
                item(key = "dl_saved_hdr") {
                    Spacer(Modifier.height(14.dp))
                    ClassicalSectionHeading(title = "Downloaded songs", showChevron = false)
                }
                itemsIndexed(uiState.downloadedTracks, key = { _, t -> "saved_${t.id}" }) { idx, track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .classicalRowPress { onPlayTracks(uiState.downloadedTracks, idx) }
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
                            Text(track.title, style = typo.body, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${track.artists} · ${track.recordLabel}",
                                style = typo.footnote,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onRemoveDownload(track.id) }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove download", tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                        }
                    }
                    ClassicalDivider(startIndent = 76.dp)
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Clear all downloads?", style = typo.headlineBold, color = colors.labelPrimary) },
            text = { Text("All offline songs and cached lyrics will be deleted from this device.", style = typo.body, color = colors.labelSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearAllDownloads()
                }) {
                    Text("Clear all", style = typo.headline, color = colors.accentPink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", style = typo.headline, color = colors.labelSecondary)
                }
            },
        )
    }
}
