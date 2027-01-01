package com.classical.clone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.classical.clone.AppUiState
import com.classical.clone.ClassicalRoute
import com.classical.clone.R
import com.classical.clone.data.AlbumBooklet
import com.classical.clone.data.AppFontStyle
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.data.PlayerArtworkStyle
import com.classical.clone.data.ScrollTopBarMode
import com.classical.clone.data.ArtistPageStyle
import com.classical.clone.data.ThemeMode
import com.classical.clone.playback.PlaybackUiState
import com.classical.clone.service.AudioOutputRouteState
import com.classical.clone.service.EqPresets
import com.classical.clone.ui.components.ClassicalDivider
import com.classical.clone.ui.theme.ClassicalDimens
import com.classical.clone.ui.theme.LocalClassicalColors
import com.classical.clone.ui.theme.LocalClassicalTypography
import kotlinx.coroutines.launch
import com.classical.clone.ui.components.ClassicalPressIconButton
import com.classical.clone.ui.components.classicalRowPress

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onNavigate: (ClassicalRoute) -> Unit,
    onRequestLocalScan: () -> Unit,
    onSetAnimatedArt: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetFontStyle: (AppFontStyle) -> Unit = {},
    onSetArtistPageStyle: (ArtistPageStyle) -> Unit = {},
    onSetAlbumPageStyle: (AlbumPageStyle) -> Unit = {},
    onSetPlayerArtworkStyle: (PlayerArtworkStyle) -> Unit = {},
    onSetScrollTopBarMode: (ScrollTopBarMode) -> Unit = {},
    onSetCrossfadeSeconds: (Int) -> Unit = {},
    onSetMediaCacheCapMb: (Int) -> Unit = {},
    onClearMediaCache: () -> Unit = {},
    onRefreshMediaCacheUsage: () -> Unit = {},
    playbackState: PlaybackUiState = PlaybackUiState(),
    onSetSoundCheck: (Boolean) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSetDownloadWifiOnly: (Boolean) -> Unit = {},
    onSetListenBrainzEnabled: (Boolean) -> Unit = {},
    onSaveListenBrainzToken: (String) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPlayerArtStyleDialog by remember { mutableStateOf(false) }
    var showListenBrainzDialog by remember { mutableStateOf(false) }
    var tokenDraft by remember(uiState.listenBrainzToken) { mutableStateOf(uiState.listenBrainzToken) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showArtistStyleDialog by remember { mutableStateOf(false) }
    var showAlbumStyleDialog by remember { mutableStateOf(false) }
    var showTopBarModeDialog by remember { mutableStateOf(false) }
    var showCrossfadeDialog by remember { mutableStateOf(false) }
    var showCacheCapDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshMediaCacheUsage() }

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
            Text("Settings", style = typo.title3, color = colors.labelPrimary)
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            // Section 1: Library / Local Source (System Blue header)
            item(key = "sec_library") {
                SettingsSectionHeader("Library & Audio Source")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .classicalRowPress(onClick = onRequestLocalScan)
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                ) {
                    Text("Rescan Local Audio Library", style = typo.body, color = colors.labelPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${uiState.localLibrary.tracks.size} local tracks detected · Curated Classical catalog active as fallback.",
                        style = typo.footnote,
                        color = colors.labelSecondary,
                    )
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            // Section 2: Audio (1000149591: clean single label, NO trailing chevron or "Lossless" text)
            item(key = "sec_audio") {
                SettingsSectionHeader(stringResource(R.string.settings_audio))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .classicalRowPress { onNavigate(ClassicalRoute.AudioQualitySettings) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Audio Quality", style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            // Section 3: Display Options (1000149591: NO chevrons, clean subtitle rows)
            item(key = "sec_display") {
                SettingsSectionHeader(stringResource(R.string.settings_display_options))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { onSetAnimatedArt(!uiState.animatedArtEnabled) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Animated Art", style = typo.body, color = colors.labelPrimary)
                        Text(if (uiState.animatedArtEnabled) "On" else "Off", style = typo.footnote, color = colors.labelSecondary)
                    }
                    Switch(
                        checked = uiState.animatedArtEnabled,
                        onCheckedChange = onSetAnimatedArt,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.systemBlue),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showThemeDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Theme", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.themeMode.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showFontDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Font Style", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.fontStyle.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showArtistStyleDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Artist Page Layout", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.artistPageStyle.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showAlbumStyleDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Album Page Layout", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.albumPageStyle.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showPlayerArtStyleDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Player Artwork Style", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.playerArtworkStyle.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showTopBarModeDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Scroll Top Bar", style = typo.body, color = colors.labelPrimary)
                        Text(uiState.scrollTopBarMode.label, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = 0.dp)
            }


            // Section 3b: Playback & Storage (Wave 1)
            item(key = "sec_playback_storage") {
                SettingsSectionHeader("Playback & Storage")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showCrossfadeDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Crossfade", style = typo.body, color = colors.labelPrimary)
                        val cfLabel = if (uiState.crossfadeSeconds <= 0) {
                            "Off (Bit-Perfect Neutral)"
                        } else {
                            "${uiState.crossfadeSeconds}s smooth fade between tracks"
                        }
                        Text(cfLabel, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { onNavigate(ClassicalRoute.EqualizerSettings) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("10-Band Equalizer", style = typo.body, color = colors.labelPrimary)
                        val eqSummary = if (!uiState.eqEnabled) {
                            "Off (Bit-Perfect Neutral)"
                        } else {
                            "On · ${uiState.eqPresetName}"
                        }
                        Text(eqSummary, style = typo.footnote, color = colors.labelSecondary)
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .classicalRowPress { onSetSoundCheck(!uiState.soundCheckEnabled) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sound Check", style = typo.body, color = colors.labelPrimary)
                        Text(
                            if (uiState.soundCheckEnabled) "Loudness leveling active" else "Off (Bit-Perfect Neutral)",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Switch(
                        checked = uiState.soundCheckEnabled,
                        onCheckedChange = onSetSoundCheck,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.systemBlue,
                        ),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showSpeedDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Playback Speed", style = typo.body, color = colors.labelPrimary)
                        val spdLabel = if (kotlin.math.abs(uiState.playbackSpeed - 1.0f) < 0.01f) {
                            "1.0× (Normal)"
                        } else {
                            String.format(java.util.Locale.US, "%.2g×", uiState.playbackSpeed)
                        }
                        Text(spdLabel, style = typo.footnote, color = colors.labelSecondary)
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showSleepTimerDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sleep Timer", style = typo.body, color = colors.labelPrimary)
                        val timerLabel = when {
                            playbackState.sleepTimerEndOfTrack -> "Stops at end of current track"
                            playbackState.sleepTimerRemainingMs != null -> {
                                val totalSec = (playbackState.sleepTimerRemainingMs / 1000L).coerceAtLeast(1L)
                                val min = totalSec / 60L
                                val sec = totalSec % 60L
                                String.format(java.util.Locale.US, "%d:%02d remaining", min, sec)
                            }
                            else -> "Off"
                        }
                        Text(
                            timerLabel,
                            style = typo.footnote,
                            color = if (playbackState.sleepTimerEndOfTrack || playbackState.sleepTimerRemainingMs != null) {
                                colors.systemBlue
                            } else {
                                colors.labelSecondary
                            },
                        )
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { showCacheCapDialog = true }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Media Disk Cache", style = typo.body, color = colors.labelPrimary)
                        val usedMb = uiState.mediaCacheUsageBytes / (1024.0 * 1024.0)
                        val capLabel = if (uiState.mediaCacheCapMb >= 1024) {
                            "${uiState.mediaCacheCapMb / 1024} GB"
                        } else {
                            "${uiState.mediaCacheCapMb} MB"
                        }
                        Text(
                            String.format("%.1f MB / %s used · Audio & Motion Art", usedMb, capLabel),
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress { onNavigate(ClassicalRoute.DownloadsManager) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Downloads Manager", style = typo.body, color = colors.labelPrimary)
                        val dlCount = uiState.downloadedTracks.size
                        val activeCnt = uiState.downloadingTrackIds.size
                        val dlSub = if (activeCnt > 0) "$activeCnt downloading · $dlCount saved offline" else "$dlCount songs saved offline"
                        Text(dlSub, style = typo.footnote, color = colors.labelSecondary)
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .classicalRowPress { onSetDownloadWifiOnly(!uiState.downloadWifiOnly) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Download over Wi-Fi only", style = typo.body, color = colors.labelPrimary)
                        Text(
                            if (uiState.downloadWifiOnly) "Blocks cellular offline downloads" else "Allows Wi-Fi and cellular downloads",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Switch(
                        checked = uiState.downloadWifiOnly,
                        onCheckedChange = onSetDownloadWifiOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.systemBlue,
                        ),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .classicalRowPress(onClick = onClearMediaCache)
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Clear Media Cache", style = typo.body, color = colors.systemBlue)
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            // Section 3c: Scrobbling & Backup (Wave 4)
            item(key = "sec_scrobble_backup") {
                SettingsSectionHeader("Scrobbling & Backup")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .classicalRowPress { onSetListenBrainzEnabled(!uiState.listenBrainzEnabled) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ListenBrainz Scrobbling", style = typo.body, color = colors.labelPrimary)
                        val lbSub = when {
                            !uiState.listenBrainzEnabled -> "Off"
                            uiState.listenBrainzToken.isBlank() -> "On · Add user token below"
                            else -> "On · Scrobbling listens"
                        }
                        Text(lbSub, style = typo.footnote, color = colors.labelSecondary)
                    }
                    Switch(
                        checked = uiState.listenBrainzEnabled,
                        onCheckedChange = onSetListenBrainzEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.systemBlue,
                        ),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress {
                            tokenDraft = uiState.listenBrainzToken
                            showListenBrainzDialog = true
                        }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ListenBrainz User Token", style = typo.body, color = colors.labelPrimary)
                        val tokLabel = if (uiState.listenBrainzToken.isBlank()) {
                            "Not set"
                        } else {
                            "Configured (••••••••${uiState.listenBrainzToken.takeLast(4)})"
                        }
                        Text(tokLabel, style = typo.footnote, color = colors.labelSecondary)
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress(onClick = onExportBackup)
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Export Library Backup (JSON)", style = typo.body, color = colors.labelPrimary)
                        Text(
                            "Playlists, favorites, artists, albums & history",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                ClassicalDivider(startIndent = ClassicalDimens.ScreenSideMargin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .classicalRowPress(onClick = onImportBackup)
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Restore Library Backup (JSON)", style = typo.body, color = colors.labelPrimary)
                        Text(
                            "Prompts to Merge or Replace before restoring",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            // Section 4: About (static version info only)
            item(key = "sec_about") {
                SettingsSectionHeader(stringResource(R.string.settings_about))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
                ) {
                    Text("Version", style = typo.body, color = colors.labelPrimary)
                    Text("4.1 (262)", style = typo.footnote, color = colors.labelSecondary)
                }
            }
        }
    }

    if (showPlayerArtStyleDialog) {
        AlertDialog(
            onDismissRequest = { showPlayerArtStyleDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Player Artwork Style", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    PlayerArtworkStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetPlayerArtworkStyle(style)
                                    showPlayerArtStyleDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = typo.body, color = colors.labelPrimary)
                                Text(style.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.playerArtworkStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlayerArtStyleDialog = false }) {
                    Text("Close", color = colors.systemBlue)
                }
            },
        )
    }

    if (showListenBrainzDialog) {
        AlertDialog(
            onDismissRequest = { showListenBrainzDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("ListenBrainz User Token", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste your user token from listenbrainz.org/settings. Tokens are stored locally and never included in JSON backups.",
                        style = typo.footnote,
                        color = colors.labelSecondary,
                    )
                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        singleLine = true,
                        placeholder = { Text("User token") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveListenBrainzToken(tokenDraft)
                        showListenBrainzDialog = false
                    },
                ) {
                    Text("Test & Save", color = colors.systemBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenBrainzDialog = false }) {
                    Text("Cancel", color = colors.labelSecondary)
                }
            },
        )
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Playback Speed", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    speeds.forEach { spd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .classicalRowPress {
                                    onSetPlaybackSpeed(spd)
                                    showSpeedDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val label = if (spd == 1.0f) "1.0× (Normal)" else "${spd}×"
                            Text(label, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                            if (kotlin.math.abs(uiState.playbackSpeed - spd) < 0.02f) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showSleepTimerDialog) {
        val presets = listOf(0 to "Off", 15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes")
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Sleep Timer", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    presets.forEach { (mins, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .classicalRowPress {
                                    if (mins == 0) onCancelSleepTimer() else onSetSleepTimerMinutes(mins)
                                    showSleepTimerDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .classicalRowPress {
                                onSetSleepTimerEndOfTrack()
                                showSleepTimerDialog = false
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("End of Current Track", style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        if (playbackState.sleepTimerEndOfTrack) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showCrossfadeDialog) {
        val options = listOf(0, 2, 4, 6, 8, 12)
        AlertDialog(
            onDismissRequest = { showCrossfadeDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Crossfade", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    options.forEach { sec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .classicalRowPress {
                                    onSetCrossfadeSeconds(sec)
                                    showCrossfadeDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val label = if (sec == 0) "Off (Bit-Perfect Neutral)" else "${sec} seconds"
                            Text(label, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                            if (uiState.crossfadeSeconds == sec) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCrossfadeDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showCacheCapDialog) {
        val capOptions = listOf(512 to "512 MB", 1024 to "1 GB", 2048 to "2 GB (Default)")
        AlertDialog(
            onDismissRequest = { showCacheCapDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Media Disk Cache Limit", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    capOptions.forEach { (mb, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .classicalRowPress {
                                    onSetMediaCacheCapMb(mb)
                                    showCacheCapDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                            if (uiState.mediaCacheCapMb == mb) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCacheCapDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Theme", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .classicalRowPress {
                                    onSetThemeMode(mode)
                                    showThemeDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(mode.label, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                            if (uiState.themeMode == mode) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }
    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Font Style", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    AppFontStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetFontStyle(style)
                                    showFontDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = typo.body, color = colors.labelPrimary)
                                Text(style.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.fontStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFontDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showArtistStyleDialog) {
        AlertDialog(
            onDismissRequest = { showArtistStyleDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Artist Page Layout", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    ArtistPageStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetArtistPageStyle(style)
                                    showArtistStyleDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = typo.body, color = colors.labelPrimary)
                                Text(style.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.artistPageStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showArtistStyleDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showAlbumStyleDialog) {
        AlertDialog(
            onDismissRequest = { showAlbumStyleDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Album Page Layout", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    AlbumPageStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetAlbumPageStyle(style)
                                    showAlbumStyleDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = typo.body, color = colors.labelPrimary)
                                Text(style.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.albumPageStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAlbumStyleDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

    if (showTopBarModeDialog) {
        AlertDialog(
            onDismissRequest = { showTopBarModeDialog = false },
            containerColor = colors.surfaceElevated,
            title = { Text("Scroll Top Bar", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    ScrollTopBarMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetScrollTopBarMode(mode)
                                    showTopBarModeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.label, style = typo.body, color = colors.labelPrimary)
                                Text(mode.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.scrollTopBarMode == mode) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTopBarModeDialog = false }) {
                    Text("Close", style = typo.headline, color = colors.systemBlue)
                }
            },
        )
    }

}

@Composable
fun AudioQualitySettingsScreen(
    uiState: AppUiState,
    outputRoute: AudioOutputRouteState,
    onBack: () -> Unit,
    onSetLossless: (Boolean) -> Unit,
    onSetBitPerfectUsbDac: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current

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
            Text("Audio Quality", style = typo.title3, color = colors.labelPrimary)
        }
        ClassicalDivider(startIndent = 0.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Lossless Audio", style = typo.body, color = colors.labelPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Lossless files preserve every detail of the original audio. Turning this on will consume significantly more data.",
                    style = typo.footnote,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = uiState.losslessAudioEnabled,
                onCheckedChange = onSetLossless,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.systemBlue),
            )
        }
        ClassicalDivider(startIndent = 0.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Bit-Perfect USB DAC Output", style = typo.body, color = colors.labelPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Bypass Android's audio mixer on Android 14+ when a compatible USB DAC is connected. Volume is controlled by the DAC and may play at full scale on DACs without hardware volume.",
                    style = typo.footnote,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = uiState.bitPerfectUsbDacEnabled,
                onCheckedChange = onSetBitPerfectUsbDac,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.systemBlue),
            )
        }
        ClassicalDivider(startIndent = 0.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 14.dp),
        ) {
            Text("Active Output Route", style = typo.body, color = colors.labelPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                outputRoute.statusSummary,
                style = typo.footnote,
                color = if (outputRoute.isBitPerfectActive || outputRoute.offersBitPerfect) colors.systemBlue else colors.labelSecondary,
            )
        }
        ClassicalDivider(startIndent = 0.dp)
    }

}

@Composable
private fun SettingsSectionHeader(title: String) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Text(
        text = title,
        style = typo.subhead.copy(fontWeight = FontWeight.SemiBold),
        color = colors.systemBlue,
        modifier = Modifier.padding(start = ClassicalDimens.ScreenSideMargin, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsSimpleRow(title: String, onClick: () -> Unit) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .classicalRowPress(onClick = onClick)
            .padding(horizontal = ClassicalDimens.ScreenSideMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = typo.body, color = colors.labelPrimary, modifier = Modifier.weight(1f))
    }
}

@Composable
fun AlbumBookletScreen(
    booklet: AlbumBooklet,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typo = LocalClassicalTypography.current
    val pagerState = rememberPagerState(pageCount = { booklet.pages.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E10))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
            }
            Text(booklet.title, style = typo.headlineBold, color = Color.White, modifier = Modifier.weight(1f))
            Text(
                "${pagerState.currentPage + 1} / ${booklet.pages.size}",
                style = typo.timecode,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(end = 16.dp),
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            pageSpacing = 12.dp,
        ) { pageIdx ->
            val page = booklet.pages[pageIdx]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(page.accentColor)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("PAGE ${page.pageNumber}", style = typo.caption2Bold, color = Color.White.copy(alpha = 0.6f))
                Spacer(Modifier.height(10.dp))
                Text(page.heading, style = typo.title1Bold, color = Color.White)
                Spacer(Modifier.height(6.dp))
                Text(page.subtitle, style = typo.callout, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(18.dp))
                Text(page.body, style = typo.body, color = Color.White.copy(alpha = 0.92f))
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(booklet.pages, key = { _, p -> p.pageNumber }) { idx, page ->
                val selected = idx == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .width(63.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(if (selected) 4.dp else 2.dp))
                        .background(page.accentColor)
                        .border(
                            width = if (selected) 2.dp else 0.5.dp,
                            color = if (selected) Color(0xFFFF4245) else Color.White.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(if (selected) 4.dp else 2.dp),
                        )
                        .classicalRowPress { scope.launch { pagerState.animateScrollToPage(idx) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${page.pageNumber}", style = typo.timecode, color = Color.White)
                }
            }
        }
        Text(
            text = booklet.publisher,
            style = typo.caption2,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp),
        )
    }
}


@Composable
fun EqualizerSettingsScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSetBand: (Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClassicalColors.current
    val typo = LocalClassicalTypography.current
    val presetNames = remember { EqPresets.ALL.keys.toList() }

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
            Text("10-Band Equalizer", style = typo.title3, color = colors.labelPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onResetFlat) {
                Text("Reset", style = typo.headline, color = colors.systemBlue)
            }
        }
        ClassicalDivider(startIndent = 0.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            item(key = "eq_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .classicalRowPress { onSetEqEnabled(!uiState.eqEnabled) }
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Equalizer", style = typo.body, color = colors.labelPrimary)
                        Text(
                            if (uiState.eqEnabled) "Active · ${uiState.eqPresetName}" else "Off · Bit-Perfect Neutral PCM",
                            style = typo.footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Switch(
                        checked = uiState.eqEnabled,
                        onCheckedChange = onSetEqEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.systemBlue,
                        ),
                    )
                }
                ClassicalDivider(startIndent = 0.dp)
            }

            item(key = "eq_presets") {
                SettingsSectionHeader("Presets")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(presetNames) { _, name ->
                        val selected = uiState.eqPresetName == name
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) colors.systemBlue else colors.surfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.systemBlue else colors.labelTertiary.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .clickable {
                                    if (!uiState.eqEnabled) onSetEqEnabled(true)
                                    onSelectPreset(name)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = name,
                                style = typo.footnote,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) Color.White else colors.labelPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                ClassicalDivider(startIndent = 0.dp)
            }

            item(key = "eq_bands_hdr") {
                SettingsSectionHeader("Frequency Bands (-12 dB to +12 dB)")
            }

            itemsIndexed(EqPresets.BAND_LABELS) { idx, freqLabel ->
                val gain = uiState.eqBandsDb.getOrElse(idx) { 0f }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ClassicalDimens.ScreenSideMargin, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${freqLabel} Hz",
                        style = typo.footnote,
                        color = colors.labelSecondary,
                        modifier = Modifier.width(54.dp),
                    )
                    Slider(
                        value = gain,
                        onValueChange = { newVal ->
                            if (!uiState.eqEnabled) onSetEqEnabled(true)
                            onSetBand(idx, (kotlin.math.round(newVal * 2f) / 2f))
                        },
                        valueRange = -12f..12f,
                        enabled = true,
                        colors = SliderDefaults.colors(
                            thumbColor = if (uiState.eqEnabled) colors.systemBlue else colors.labelTertiary,
                            activeTrackColor = if (uiState.eqEnabled) colors.systemBlue else colors.labelTertiary,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%+.1f dB", gain),
                        style = typo.footnote,
                        color = if (uiState.eqEnabled) colors.labelPrimary else colors.labelTertiary,
                        modifier = Modifier.width(58.dp),
                    )
                }
            }
        }
    }
}
