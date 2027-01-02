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
import com.classical.clone.ui.theme.SfProFamily
import com.classical.clone.ui.components.ClassicalStyleSwitch
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Layers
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.ui.components.SettingsStyleGroup
import com.classical.clone.ui.components.SettingsStyleRow
import com.classical.clone.ui.components.SettingsStyleSectionHeader
import com.classical.clone.ui.theme.LocalClassicalStyleTokens
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.data.DetailPageSurface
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
    onSetDesignStyle: (AppDesignStyle) -> Unit = {},
    onSetFontStyle: (AppFontStyle) -> Unit = {},
    onSetArtistPageStyle: (ArtistPageStyle) -> Unit = {},
    onSetAlbumPageStyle: (AlbumPageStyle) -> Unit = {},
    onSetDetailPageSurface: (DetailPageSurface) -> Unit = {},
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
    val styleTokens = LocalClassicalStyleTokens.current
    val listState = rememberLazyListState()
    var showDesignStyleDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showPlayerArtStyleDialog by remember { mutableStateOf(false) }
    var showListenBrainzDialog by remember { mutableStateOf(false) }
    var tokenDraft by remember(uiState.listenBrainzToken) { mutableStateOf(uiState.listenBrainzToken) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showArtistStyleDialog by remember { mutableStateOf(false) }
    var showAlbumStyleDialog by remember { mutableStateOf(false) }
    var showDetailSurfaceDialog by remember { mutableStateOf(false) }
    var showTopBarModeDialog by remember { mutableStateOf(false) }
    var showCrossfadeDialog by remember { mutableStateOf(false) }
    var showCacheCapDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onRefreshMediaCacheUsage() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(styleTokens.settingsCanvasColor)
            .statusBarsPadding(),
    ) {
        when (styleTokens.designStyle) {
            AppDesignStyle.APPLE_MUSIC -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_arrow_back),
                                contentDescription = "Back",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            "Settings",
                            style = typo.headlineBold.copy(fontFamily = SfProFamily),
                            color = colors.labelPrimary,
                        )
                    }
                    Spacer(Modifier.size(48.dp))
                }
            }
            AppDesignStyle.APPLE_MUSIC_M3_EXPRESSIVE -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClassicalPressIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            tint = colors.labelPrimary,
                        )
                    }
                    Text(
                        "Settings",
                        style = typo.title2Bold.copy(fontFamily = SfProFamily, fontWeight = FontWeight.Bold),
                        color = colors.labelPrimary,
                    )
                }
            }
            AppDesignStyle.APPLE_MUSIC_CLASSICAL -> {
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
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            // Section 1: Library / Local Source
            item(key = "sec_library") {
                SettingsStyleSectionHeader("Library & Audio Source")
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "Rescan Local Audio Library",
                        icon = Icons.Rounded.LibraryMusic,
                        subtitle = "${uiState.localLibrary.tracks.size} local tracks detected · Curated Classical catalog active as fallback.",
                        index = 0,
                        count = 1,
                        badgeGlyph = "♫",
                        badgeContainerDark = Color(0xFF7B61FF),
                        badgeContentDark = Color.White,
                        badgeContainerLight = Color(0xFFE5DEFF),
                        badgeContentLight = Color(0xFF28107A),
                        onClick = onRequestLocalScan,
                    )
                }
            }

            // Section 2: Audio
            item(key = "sec_audio") {
                SettingsStyleSectionHeader(stringResource(R.string.settings_audio))
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "Audio Quality",
                        icon = Icons.Rounded.GraphicEq,
                        subtitle = "Lossless, Hi-Res & USB DAC preferences",
                        index = 0,
                        count = 1,
                        badgeGlyph = "≋",
                        badgeContainerDark = Color(0xFF7CD4FD),
                        badgeContentDark = Color(0xFF003247),
                        badgeContainerLight = Color(0xFFCDEEFF),
                        badgeContentLight = Color(0xFF002D42),
                        onClick = { onNavigate(ClassicalRoute.AudioQualitySettings) },
                    )
                }
            }

            // Section 3: Display Options (including new Visual Style switcher)
            item(key = "sec_display") {
                SettingsStyleSectionHeader(stringResource(R.string.settings_display_options))
                SettingsStyleGroup(
                    footer = "Visual Style switches card geometry, surfaces, and accents immediately while keeping layout and animations identical.",
                ) {
                    SettingsStyleRow(
                        title = "Visual Style",
                        icon = Icons.Rounded.Palette,
                        subtitle = uiState.designStyle.label,
                        index = 0,
                        count = 8,
                        badgeGlyph = "◐",
                        badgeContainerDark = Color(0xFFF5BE7C),
                        badgeContentDark = Color(0xFF3E2400),
                        badgeContainerLight = Color(0xFFFFE0B5),
                        badgeContentLight = Color(0xFF3B2200),
                        onClick = { showDesignStyleDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Animated Art",
                        icon = Icons.Rounded.AutoAwesome,
                        subtitle = if (uiState.animatedArtEnabled) "On" else "Off",
                        index = 1,
                        count = 8,
                        badgeGlyph = "✦",
                        badgeContainerDark = Color(0xFFF5A7D2),
                        badgeContentDark = Color(0xFF4A0D30),
                        badgeContainerLight = Color(0xFFFFD8EE),
                        badgeContentLight = Color(0xFF46082C),
                        trailing = {
                            ClassicalStyleSwitch(checked = uiState.animatedArtEnabled, onCheckedChange = onSetAnimatedArt)
                        },
                        onClick = { onSetAnimatedArt(!uiState.animatedArtEnabled) },
                    )
                    SettingsStyleRow(
                        title = "Theme",
                        icon = Icons.Rounded.DarkMode,
                        subtitle = uiState.themeMode.label,
                        index = 2,
                        count = 8,
                        badgeGlyph = "☀",
                        badgeContainerDark = Color(0xFFFFD369),
                        badgeContentDark = Color(0xFF3D2B00),
                        badgeContainerLight = Color(0xFFFFEAB3),
                        badgeContentLight = Color(0xFF3A2800),
                        onClick = { showThemeDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Font Style",
                        icon = Icons.Rounded.TextFields,
                        subtitle = uiState.fontStyle.label,
                        index = 3,
                        count = 8,
                        badgeGlyph = "Aa",
                        badgeContainerDark = Color(0xFFB7C9FF),
                        badgeContentDark = Color(0xFF112352),
                        badgeContainerLight = Color(0xFFDCE5FF),
                        badgeContentLight = Color(0xFF0E1F4D),
                        onClick = { showFontDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Artist Page Layout",
                        icon = Icons.Rounded.Person,
                        subtitle = uiState.artistPageStyle.label,
                        index = 4,
                        count = 8,
                        badgeGlyph = "◎",
                        badgeContainerDark = Color(0xFF90D5F5),
                        badgeContentDark = Color(0xFF002F47),
                        badgeContainerLight = Color(0xFFD0EFFF),
                        badgeContentLight = Color(0xFF002C42),
                        onClick = { showArtistStyleDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Album Page Layout",
                        icon = Icons.Rounded.Album,
                        subtitle = uiState.albumPageStyle.label,
                        index = 5,
                        count = 8,
                        badgeGlyph = "▣",
                        badgeContainerDark = Color(0xFFA7E3B8),
                        badgeContentDark = Color(0xFF06381A),
                        badgeContainerLight = Color(0xFFD2F5DC),
                        badgeContentLight = Color(0xFF053317),
                        onClick = { showAlbumStyleDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Detail Page Surface",
                        icon = Icons.Rounded.Layers,
                        subtitle = uiState.detailPageSurface.label,
                        index = 6,
                        count = 8,
                        badgeGlyph = "◫",
                        badgeContainerDark = Color(0xFF90D5F5),
                        badgeContentDark = Color(0xFF002F47),
                        badgeContainerLight = Color(0xFFD0EFFF),
                        badgeContentLight = Color(0xFF002C42),
                        onClick = { showDetailSurfaceDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Player Artwork Style",
                        icon = Icons.Rounded.AspectRatio,
                        subtitle = uiState.playerArtworkStyle.label,
                        index = 7,
                        count = 8,
                        badgeGlyph = "▤",
                        badgeContainerDark = Color(0xFFF6B0B0),
                        badgeContentDark = Color(0xFF4F0E0E),
                        badgeContainerLight = Color(0xFFFFDAD9),
                        badgeContentLight = Color(0xFF4A0A0A),
                        onClick = { showPlayerArtStyleDialog = true },
                    )
                }
            }

            // Section 3b: Playback & Storage
            item(key = "sec_playback_storage") {
                val cfLabel = if (uiState.crossfadeSeconds <= 0) "Off (Bit-Perfect Neutral)" else "${uiState.crossfadeSeconds}s smooth fade between tracks"
                val eqSummary = if (!uiState.eqEnabled) "Off (Bit-Perfect Neutral)" else "On · ${uiState.eqPresetName}"
                val spdLabel = if (kotlin.math.abs(uiState.playbackSpeed - 1.0f) < 0.01f) "1.0× (Normal)" else String.format(java.util.Locale.US, "%.2g×", uiState.playbackSpeed)
                val timerLabel = when {
                    playbackState.sleepTimerEndOfTrack -> "Stops at end of current track"
                    playbackState.sleepTimerRemainingMs != null -> {
                        val totalSec = (playbackState.sleepTimerRemainingMs / 1000L).coerceAtLeast(1L)
                        String.format(java.util.Locale.US, "%d:%02d remaining", totalSec / 60L, totalSec % 60L)
                    }
                    else -> "Off"
                }
                val usedMb = uiState.mediaCacheUsageBytes / (1024.0 * 1024.0)
                val capLabel = if (uiState.mediaCacheCapMb >= 1024) "${uiState.mediaCacheCapMb / 1024} GB" else "${uiState.mediaCacheCapMb} MB"
                val dlCount = uiState.downloadedTracks.size
                val activeCnt = uiState.downloadingTrackIds.size
                val dlSub = if (activeCnt > 0) "$activeCnt downloading · $dlCount saved offline" else "$dlCount songs saved offline"

                SettingsStyleSectionHeader("Playback & Storage")
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "Scroll Top Bar",
                        icon = Icons.Rounded.ViewDay,
                        subtitle = uiState.scrollTopBarMode.label,
                        index = 0,
                        count = 9,
                        badgeGlyph = "⊤",
                        badgeContainerDark = Color(0xFFB7C9FF),
                        badgeContentDark = Color(0xFF112352),
                        badgeContainerLight = Color(0xFFDCE5FF),
                        badgeContentLight = Color(0xFF0E1F4D),
                        onClick = { showTopBarModeDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Crossfade",
                        icon = Icons.Rounded.SwapHoriz,
                        subtitle = cfLabel,
                        index = 1,
                        count = 9,
                        badgeGlyph = "⇄",
                        badgeContainerDark = Color(0xFFF5A7D2),
                        badgeContentDark = Color(0xFF4A0D30),
                        badgeContainerLight = Color(0xFFFFD8EE),
                        badgeContentLight = Color(0xFF46082C),
                        onClick = { showCrossfadeDialog = true },
                    )
                    SettingsStyleRow(
                        title = "10-Band Equalizer",
                        icon = Icons.Rounded.Tune,
                        subtitle = eqSummary,
                        index = 2,
                        count = 9,
                        badgeGlyph = "≡",
                        badgeContainerDark = Color(0xFFF5A7D2),
                        badgeContentDark = Color(0xFF4A0D30),
                        badgeContainerLight = Color(0xFFFFD8EE),
                        badgeContentLight = Color(0xFF46082C),
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = { onNavigate(ClassicalRoute.EqualizerSettings) },
                    )
                    SettingsStyleRow(
                        title = "Sound Check",
                        icon = Icons.Rounded.VolumeUp,
                        subtitle = if (uiState.soundCheckEnabled) "Loudness leveling active" else "Off (Bit-Perfect Neutral)",
                        index = 3,
                        count = 9,
                        badgeGlyph = "♪",
                        badgeContainerDark = Color(0xFF90D5F5),
                        badgeContentDark = Color(0xFF002F47),
                        badgeContainerLight = Color(0xFFD0EFFF),
                        badgeContentLight = Color(0xFF002C42),
                        trailing = {
                            ClassicalStyleSwitch(checked = uiState.soundCheckEnabled, onCheckedChange = onSetSoundCheck)
                        },
                        onClick = { onSetSoundCheck(!uiState.soundCheckEnabled) },
                    )
                    SettingsStyleRow(
                        title = "Playback Speed",
                        icon = Icons.Rounded.Speed,
                        subtitle = spdLabel,
                        index = 4,
                        count = 9,
                        badgeGlyph = "»",
                        badgeContainerDark = Color(0xFFA7E3B8),
                        badgeContentDark = Color(0xFF06381A),
                        badgeContainerLight = Color(0xFFD2F5DC),
                        badgeContentLight = Color(0xFF053317),
                        onClick = { showSpeedDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Sleep Timer",
                        icon = Icons.Rounded.Bedtime,
                        subtitle = timerLabel,
                        index = 5,
                        count = 9,
                        badgeGlyph = "☾",
                        badgeContainerDark = Color(0xFFD4B5FF),
                        badgeContentDark = Color(0xFF2D0A5C),
                        badgeContainerLight = Color(0xFFEBD9FF),
                        badgeContentLight = Color(0xFF2B0859),
                        onClick = { showSleepTimerDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Media Disk Cache",
                        icon = Icons.Rounded.Storage,
                        subtitle = String.format("%.1f MB / %s used · Audio & Motion Art", usedMb, capLabel),
                        index = 6,
                        count = 9,
                        badgeGlyph = "◫",
                        badgeContainerDark = Color(0xFFFFD369),
                        badgeContentDark = Color(0xFF3D2B00),
                        badgeContainerLight = Color(0xFFFFEAB3),
                        badgeContentLight = Color(0xFF3A2800),
                        onClick = { showCacheCapDialog = true },
                    )
                    SettingsStyleRow(
                        title = "Downloads Manager",
                        icon = Icons.Rounded.Download,
                        subtitle = dlSub,
                        index = 7,
                        count = 9,
                        badgeGlyph = "↓",
                        badgeContainerDark = Color(0xFF7CD4FD),
                        badgeContentDark = Color(0xFF003247),
                        badgeContainerLight = Color(0xFFCDEEFF),
                        badgeContentLight = Color(0xFF002D42),
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = { onNavigate(ClassicalRoute.DownloadsManager) },
                    )
                    SettingsStyleRow(
                        title = "Download over Wi-Fi only",
                        icon = Icons.Rounded.Wifi,
                        subtitle = if (uiState.downloadWifiOnly) "Blocks cellular offline downloads" else "Allows Wi-Fi and cellular downloads",
                        index = 8,
                        count = 9,
                        badgeGlyph = "⌁",
                        badgeContainerDark = Color(0xFFF5BE7C),
                        badgeContentDark = Color(0xFF3E2400),
                        badgeContainerLight = Color(0xFFFFE0B5),
                        badgeContentLight = Color(0xFF3B2200),
                        trailing = {
                            ClassicalStyleSwitch(checked = uiState.downloadWifiOnly, onCheckedChange = onSetDownloadWifiOnly)
                        },
                        onClick = { onSetDownloadWifiOnly(!uiState.downloadWifiOnly) },
                    )
                }
                Spacer(Modifier.height(6.dp))
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "Clear Media Cache",
                        icon = Icons.Rounded.DeleteOutline,
                        subtitle = "Frees cached audio segments & motion posters",
                        index = 0,
                        count = 1,
                        badgeGlyph = "✕",
                        badgeContainerDark = Color(0xFFF6B0B0),
                        badgeContentDark = Color(0xFF4F0E0E),
                        badgeContainerLight = Color(0xFFFFDAD9),
                        badgeContentLight = Color(0xFF4A0A0A),
                        onClick = onClearMediaCache,
                    )
                }
            }

            // Section 3c: Scrobbling & Backup
            item(key = "sec_scrobble_backup") {
                val lbSub = when {
                    !uiState.listenBrainzEnabled -> "Off"
                    uiState.listenBrainzToken.isBlank() -> "On · Add user token below"
                    else -> "On · Scrobbling listens"
                }
                val tokLabel = if (uiState.listenBrainzToken.isBlank()) "Not set" else "Configured (••••••••${uiState.listenBrainzToken.takeLast(4)})"
                SettingsStyleSectionHeader("Scrobbling & Backup")
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "ListenBrainz Scrobbling",
                        icon = Icons.Rounded.TrackChanges,
                        subtitle = lbSub,
                        index = 0,
                        count = 4,
                        badgeGlyph = "◎",
                        badgeContainerDark = Color(0xFFF5BE7C),
                        badgeContentDark = Color(0xFF3E2400),
                        badgeContainerLight = Color(0xFFFFE0B5),
                        badgeContentLight = Color(0xFF3B2200),
                        trailing = {
                            ClassicalStyleSwitch(checked = uiState.listenBrainzEnabled, onCheckedChange = onSetListenBrainzEnabled)
                        },
                        onClick = { onSetListenBrainzEnabled(!uiState.listenBrainzEnabled) },
                    )
                    SettingsStyleRow(
                        title = "ListenBrainz User Token",
                        icon = Icons.Rounded.Key,
                        subtitle = tokLabel,
                        index = 1,
                        count = 4,
                        badgeGlyph = "⌘",
                        badgeContainerDark = Color(0xFFB7C9FF),
                        badgeContentDark = Color(0xFF112352),
                        badgeContainerLight = Color(0xFFDCE5FF),
                        badgeContentLight = Color(0xFF0E1F4D),
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            tokenDraft = uiState.listenBrainzToken
                            showListenBrainzDialog = true
                        },
                    )
                    SettingsStyleRow(
                        title = "Export Library Backup (JSON)",
                        icon = Icons.Rounded.Upload,
                        subtitle = "Playlists, favorites, artists, albums & history",
                        index = 2,
                        count = 4,
                        badgeGlyph = "↑",
                        badgeContainerDark = Color(0xFFA7E3B8),
                        badgeContentDark = Color(0xFF06381A),
                        badgeContainerLight = Color(0xFFD2F5DC),
                        badgeContentLight = Color(0xFF053317),
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = onExportBackup,
                    )
                    SettingsStyleRow(
                        title = "Restore Library Backup (JSON)",
                        icon = Icons.Rounded.Restore,
                        subtitle = "Prompts to Merge or Replace before restoring",
                        index = 3,
                        count = 4,
                        badgeGlyph = "↓",
                        badgeContainerDark = Color(0xFF90D5F5),
                        badgeContentDark = Color(0xFF002F47),
                        badgeContainerLight = Color(0xFFD0EFFF),
                        badgeContentLight = Color(0xFF002C42),
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = onImportBackup,
                    )
                }
            }

            // Section 4: About
            item(key = "sec_about") {
                SettingsStyleSectionHeader(stringResource(R.string.settings_about))
                SettingsStyleGroup {
                    SettingsStyleRow(
                        title = "Version",
                        subtitle = "4.1 (262) · 3-Style Engine",
                        index = 0,
                        count = 1,
                        icon = Icons.Rounded.Info, badgeGlyph = "i",
                        badgeContainerDark = Color(0xFFD4B5FF),
                        badgeContentDark = Color(0xFF2D0A5C),
                        badgeContainerLight = Color(0xFFEBD9FF),
                        badgeContentLight = Color(0xFF2B0859),
                        onClick = {},
                    )
                }
            }
        }
    }

    if (showDesignStyleDialog) {
        AlertDialog(
            onDismissRequest = { showDesignStyleDialog = false },
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
            title = { Text("Visual Style", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    AppDesignStyle.entries.forEach { style ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetDesignStyle(style)
                                    showDesignStyleDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = typo.body, color = colors.labelPrimary)
                                Text(style.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.designStyle == style) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = styleTokens.settingsAccentColor)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDesignStyleDialog = false }) {
                    Text("Close", style = typo.headline, color = styleTokens.settingsAccentColor)
                }
            },
        )
    }

    if (showDetailSurfaceDialog) {
        AlertDialog(
            onDismissRequest = { showDetailSurfaceDialog = false },
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
            title = { Text("Detail Page Surface", style = typo.headlineBold, color = colors.labelPrimary) },
            text = {
                Column {
                    DetailPageSurface.entries.forEach { surface ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .classicalRowPress {
                                    onSetDetailPageSurface(surface)
                                    showDetailSurfaceDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(surface.label, style = typo.body, color = colors.labelPrimary)
                                Text(surface.subtitle, style = typo.footnote, color = colors.labelSecondary)
                            }
                            if (uiState.detailPageSurface == surface) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.systemBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetailSurfaceDialog = false }) {
                    Text("Close", color = colors.systemBlue)
                }
            },
        )
    }

    if (showPlayerArtStyleDialog) {
        AlertDialog(
            onDismissRequest = { showPlayerArtStyleDialog = false },
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
            shape = RoundedCornerShape(styleTokens.sheetCornerRadius),
            containerColor = styleTokens.dialogContainerColor,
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
