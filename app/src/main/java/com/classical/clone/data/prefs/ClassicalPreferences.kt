package com.classical.clone.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.classical.clone.data.AppDesignStyle
import com.classical.clone.data.AppFontStyle
import com.classical.clone.data.AlbumPageStyle
import com.classical.clone.data.PlayerArtworkStyle
import com.classical.clone.data.PlayerBackgroundStyle
import com.classical.clone.data.ScrollTopBarMode
import com.classical.clone.data.ArtistPageStyle
import com.classical.clone.data.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.classicalDataStore by preferencesDataStore(name = "classical_settings")

data class ClassicalSettingsSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val designStyle: AppDesignStyle = AppDesignStyle.APPLE_MUSIC_CLASSICAL,
    val animatedArtEnabled: Boolean = true,
    val losslessAudioEnabled: Boolean = true,
    val bitPerfectUsbDacEnabled: Boolean = false,
    val cellularStreamingQuality: String = "High Efficiency",
    val fontStyle: AppFontStyle = AppFontStyle.FOLLOW_STYLE,
    val artistPageStyle: ArtistPageStyle = ArtistPageStyle.APPLE_MUSIC,
    val albumPageStyle: AlbumPageStyle = AlbumPageStyle.APPLE_MUSIC,
    val playerArtworkStyle: PlayerArtworkStyle = PlayerArtworkStyle.FULL_BLEED,
    val playerBackgroundStyle: PlayerBackgroundStyle = PlayerBackgroundStyle.FLUID_ARTWORK,
    val scrollTopBarMode: ScrollTopBarMode = ScrollTopBarMode.PINNED_CONTROLS,
    val crossfadeSeconds: Int = 0,
    val mediaCacheCapMb: Int = 2048,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandsDb: List<Float> = List(10) { 0f },
    val soundCheckEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val downloadWifiOnly: Boolean = false,
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String = "",
)

class ClassicalPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DESIGN_STYLE = stringPreferencesKey("app_design_style")
        val ANIMATED_ART = booleanPreferencesKey("animated_art")
        val LOSSLESS_AUDIO = booleanPreferencesKey("lossless_audio")
        val BIT_PERFECT_DAC = booleanPreferencesKey("bit_perfect_usb_dac")
        val CELLULAR_QUALITY = stringPreferencesKey("cellular_quality")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val ARTIST_PAGE_STYLE = stringPreferencesKey("artist_page_style")
        val ALBUM_PAGE_STYLE = stringPreferencesKey("album_page_style")
        val PLAYER_ARTWORK_STYLE = stringPreferencesKey("player_artwork_style")
        val PLAYER_BACKGROUND_STYLE = stringPreferencesKey("player_background_style")
        val PINNED_SCROLL_TOP_BAR = booleanPreferencesKey("pinned_scroll_top_bar")
        val SCROLL_TOP_BAR_MODE = stringPreferencesKey("scroll_top_bar_mode")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val MEDIA_CACHE_CAP_MB = intPreferencesKey("media_cache_cap_mb")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val SOUND_CHECK_ENABLED = booleanPreferencesKey("sound_check_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val LISTENBRAINZ_ENABLED = booleanPreferencesKey("listenbrainz_enabled")
        val LISTENBRAINZ_TOKEN = stringPreferencesKey("listenbrainz_token")
    }

    val settingsFlow: Flow<ClassicalSettingsSnapshot> = context.classicalDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
        ClassicalSettingsSnapshot(
            themeMode = theme,
            designStyle = AppDesignStyle.entries.firstOrNull { it.name == prefs[Keys.DESIGN_STYLE] } ?: AppDesignStyle.APPLE_MUSIC_CLASSICAL,
            animatedArtEnabled = prefs[Keys.ANIMATED_ART] ?: true,
            losslessAudioEnabled = prefs[Keys.LOSSLESS_AUDIO] ?: true,
            bitPerfectUsbDacEnabled = prefs[Keys.BIT_PERFECT_DAC] ?: false,
            cellularStreamingQuality = prefs[Keys.CELLULAR_QUALITY] ?: "High Efficiency",
            fontStyle = AppFontStyle.entries.firstOrNull { it.name == prefs[Keys.FONT_STYLE] } ?: AppFontStyle.FOLLOW_STYLE,
            artistPageStyle = ArtistPageStyle.entries.firstOrNull { it.name == prefs[Keys.ARTIST_PAGE_STYLE] } ?: ArtistPageStyle.APPLE_MUSIC,
            albumPageStyle = AlbumPageStyle.entries.firstOrNull { it.name == prefs[Keys.ALBUM_PAGE_STYLE] } ?: AlbumPageStyle.APPLE_MUSIC,
            playerArtworkStyle = PlayerArtworkStyle.entries.firstOrNull { it.name == prefs[Keys.PLAYER_ARTWORK_STYLE] } ?: PlayerArtworkStyle.FULL_BLEED,
            playerBackgroundStyle = PlayerBackgroundStyle.entries.firstOrNull { it.name == prefs[Keys.PLAYER_BACKGROUND_STYLE] } ?: PlayerBackgroundStyle.FLUID_ARTWORK,
            scrollTopBarMode = ScrollTopBarMode.entries.firstOrNull { it.name == prefs[Keys.SCROLL_TOP_BAR_MODE] }
                ?: if (prefs[Keys.PINNED_SCROLL_TOP_BAR] == false) ScrollTopBarMode.FLOATING_ONLY else ScrollTopBarMode.PINNED_CONTROLS,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 12),
            mediaCacheCapMb = (prefs[Keys.MEDIA_CACHE_CAP_MB] ?: 2048).coerceIn(256, 4096),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetName = prefs[Keys.EQ_PRESET_NAME] ?: "Flat",
            eqBandsDb = parseEqBands(prefs[Keys.EQ_BANDS_CSV]),
            soundCheckEnabled = prefs[Keys.SOUND_CHECK_ENABLED] ?: false,
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            downloadWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: false,
            listenBrainzEnabled = prefs[Keys.LISTENBRAINZ_ENABLED] ?: false,
            listenBrainzToken = prefs[Keys.LISTENBRAINZ_TOKEN] ?: "",
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.classicalDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDesignStyle(style: AppDesignStyle) {
        context.classicalDataStore.edit { it[Keys.DESIGN_STYLE] = style.name }
    }

    suspend fun setAnimatedArt(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.ANIMATED_ART] = enabled }
    }

    suspend fun setLosslessAudio(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.LOSSLESS_AUDIO] = enabled }
    }

    suspend fun setBitPerfectUsbDac(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.BIT_PERFECT_DAC] = enabled }
    }

    suspend fun setCellularQuality(quality: String) {
        context.classicalDataStore.edit { it[Keys.CELLULAR_QUALITY] = quality }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        context.classicalDataStore.edit { it[Keys.FONT_STYLE] = style.name }
    }

    suspend fun setArtistPageStyle(style: ArtistPageStyle) {
        context.classicalDataStore.edit { it[Keys.ARTIST_PAGE_STYLE] = style.name }
    }

    suspend fun setAlbumPageStyle(style: AlbumPageStyle) {
        context.classicalDataStore.edit { it[Keys.ALBUM_PAGE_STYLE] = style.name }
    }

    suspend fun setPlayerArtworkStyle(style: PlayerArtworkStyle) {
        context.classicalDataStore.edit { it[Keys.PLAYER_ARTWORK_STYLE] = style.name }
    }

    suspend fun setPlayerBackgroundStyle(style: PlayerBackgroundStyle) {
        context.classicalDataStore.edit { it[Keys.PLAYER_BACKGROUND_STYLE] = style.name }
    }

    suspend fun setScrollTopBarMode(mode: ScrollTopBarMode) {
        context.classicalDataStore.edit {
            it[Keys.SCROLL_TOP_BAR_MODE] = mode.name
            it[Keys.PINNED_SCROLL_TOP_BAR] = (mode == ScrollTopBarMode.PINNED_CONTROLS)
        }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.classicalDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 12) }
    }

    suspend fun setMediaCacheCapMb(capMb: Int) {
        context.classicalDataStore.edit { it[Keys.MEDIA_CACHE_CAP_MB] = capMb.coerceIn(256, 4096) }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPreset(presetName: String, bands: List<Float>) {
        val csv = bands.take(10).joinToString(",") { String.format(java.util.Locale.US, "%.1f", it.coerceIn(-12f, 12f)) }
        context.classicalDataStore.edit {
            it[Keys.EQ_PRESET_NAME] = presetName
            it[Keys.EQ_BANDS_CSV] = csv
        }
    }

    suspend fun setSoundCheckEnabled(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.SOUND_CHECK_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.classicalDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setDownloadWifiOnly(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.DOWNLOAD_WIFI_ONLY] = enabled }
    }

    suspend fun setListenBrainzEnabled(enabled: Boolean) {
        context.classicalDataStore.edit { it[Keys.LISTENBRAINZ_ENABLED] = enabled }
    }

    suspend fun setListenBrainzToken(token: String) {
        context.classicalDataStore.edit { it[Keys.LISTENBRAINZ_TOKEN] = token.trim() }
    }

    private fun parseEqBands(csv: String?): List<Float> {
        if (csv.isNullOrBlank()) return List(10) { 0f }
        val parsed = csv.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
        return if (parsed.size == 10) parsed else List(10) { 0f }
    }
}
