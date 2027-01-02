package com.classical.clone.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class AudioTrait(val label: String) {
    HI_RES_LOSSLESS("Hi-Res Lossless"),
    LOSSLESS("Lossless"),
    DOLBY_ATMOS("Dolby Atmos"),
    APPLE_DIGITAL_MASTER("Apple Digital Master"),
    LISTENING_GUIDE("Listening Guides"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class LibraryCategory(val title: String) {
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    TRACKS("Tracks"),
    ARTISTS("Artists"),
    RECORDINGS("Recordings"),
    WORKS("Works"),
    COMPOSERS("Composers"),
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    FAVORITED("Favorited"),
}

enum class LibrarySort(val label: String) {
    TITLE("Title"),
    RECENTLY_ADDED("Recently Added"),
    RELEASE_DATE("Release Date"),
}

enum class RepeatMode { OFF, ALL, ONE }

enum class PlayerTabMode { ARTWORK, INFO, LISTENING_GUIDE, QUEUE }

@Immutable
data class ArtworkPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val monogram: String,
    val uri: String? = null,
)

@Immutable
data class Composer(
    val id: String,
    val name: String,
    val shortName: String,
    val role: String,
    val eraYears: String,
    val period: String,
    val bio: String,
    val artwork: ArtworkPalette,
    val featuredPlaylistId: String? = null,
)

@Immutable
data class Work(
    val id: String,
    val composerId: String,
    val composerName: String,
    val composerShort: String,
    val title: String,
    val catalogNumber: String,
    val period: String,
    val genre: String,
    val instrument: String,
    val recordingsCount: Int,
    val editorialNotes: String,
    val editorsChoiceRecordingId: String,
)

@Immutable
data class ListeningGuideSegment(
    val id: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val eyebrow: String,
    val caption: String,
)

@Immutable
data class BookletPage(
    val pageNumber: Int,
    val heading: String,
    val subtitle: String,
    val body: String,
    val accentColor: Color,
)

@Immutable
data class AlbumBooklet(
    val title: String,
    val publisher: String,
    val pages: List<BookletPage>,
)

@Immutable
data class MovementTrack(
    val id: String,
    val recordingId: String,
    val workId: String,
    val workTitle: String,
    val composerName: String,
    val composerShort: String,
    val catalogNumber: String,
    val title: String,
    val artists: String,
    val conductor: String = "",
    val orchestra: String = "",
    val durationMs: Long,
    val artwork: ArtworkPalette,
    val audioUri: String? = null,
    val youtubeVideoId: String? = null,
    val previewBaseFreqHz: Double = 261.63,
    val traits: List<AudioTrait> = emptyList(),
    val listeningGuide: List<ListeningGuideSegment> = emptyList(),
    val booklet: AlbumBooklet? = null,
    val recordLabel: String = "Deutsche Grammophon",
    val isLocal: Boolean = false,
    val releaseDateLabel: String = "",
    val isExplicit: Boolean = false,
    val discNumber: Int = 1,
)

@Immutable
data class Recording(
    val id: String,
    val workId: String,
    val composerId: String,
    val composerName: String,
    val composerShort: String,
    val title: String,
    val catalogNumber: String,
    val artists: String,
    val year: Int,
    val recordLabel: String,
    val artwork: ArtworkPalette,
    val traits: List<AudioTrait>,
    val tracks: List<MovementTrack>,
    val booklet: AlbumBooklet? = null,
    val isLocal: Boolean = false,
    val releaseDateLabel: String = "",
    val isExplicit: Boolean = false,
    val editorialNotes: String = "",
)

@Immutable
data class ClassicalPlaylist(
    val id: String,
    val eyebrow: String,
    val title: String,
    val curator: String,
    val updatedLabel: String,
    val editorialNotes: String,
    val artwork: ArtworkPalette,
    val trackIds: List<String>,
)

@Immutable
data class BrowseCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val palette: ArtworkPalette,
)

enum class AppDesignStyle(val label: String, val subtitle: String) {
    APPLE_MUSIC_CLASSICAL("Apple Music Classical", "Editorial serif, flat hairline rows & System Blue"),
    APPLE_MUSIC("Apple Music", "Inset grouped cards, frosted glass & Apple Red"),
    APPLE_MUSIC_M3_EXPRESSIVE("Apple Music Material Expressive", "Android 16 segmented cards, tonal surfaces & Monet"),
}

enum class AppFontStyle(val label: String, val subtitle: String) {
    FOLLOW_STYLE("Follow Style", "Automatically matches the active Visual Style"),
    CLASSICAL_SERIF("Classical Serif", "New York serif headings + clean sans"),
    MODERN_SANS("Modern Sans", "Pure Apple Music geometric sans-serif"),
    EDITORIAL_DISPLAY("Editorial Display", "Refined serif throughout titles & cards"),
    MONOSPACE("Studio Mono", "Crisp technical monospace headings"),
}

enum class ArtistPageStyle(val label: String, val subtitle: String) {
    APPLE_MUSIC("Apple Music", "Full-bleed portrait, circular Play & horizontal albums"),
    CLASSICAL("Classical", "Editorial serif header & stacked recordings list"),
}

enum class AlbumPageStyle(val label: String, val subtitle: String) {
    APPLE_MUSIC("Apple Music", "Tinted backdrop, Play/Shuffle/Add row & numbered tracks"),
    CLASSICAL("Classical", "Editorial serif header & movement tracklist"),
}

enum class DetailPageSurface(val label: String, val subtitle: String) {
    MATCH_STYLE("Match Visual Style", "Apple Music tints bottom bar; Classical & M3E transition to theme surface"),
    FULL_PAGE_IMMERSIVE("Full-Page Immersive", "Album & artist colors fill the page with color-matched bottom bar"),
    HERO_TO_SURFACE("Hero-to-Surface", "Colored hero transitions cleanly into the Light/Dark theme surface"),
}

enum class PlayerArtworkStyle(val label: String, val subtitle: String) {
    FULL_BLEED("Full-Bleed (Overflow)", "Edge-to-edge full-width artwork & motion poster"),
    SQUARE("Square Card", "Classic centered 1:1 rounded-square thumbnail"),
}

enum class ScrollTopBarMode(val label: String, val subtitle: String) {
    PINNED_CONTROLS("Pinned Controls", "Solid bar with centered Play & quick actions on scroll"),
    SOLID_BAR("Solid Bar", "Clean opaque bar with Back, Share & More on scroll"),
    FLOATING_ONLY("Floating Only", "Transparent — only floating circular buttons, no bar"),
}
