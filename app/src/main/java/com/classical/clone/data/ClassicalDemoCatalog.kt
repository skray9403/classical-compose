package com.classical.clone.data

import androidx.compose.ui.graphics.Color

/**
 * All hardcoded demo tracks, composers, works, recordings, and playlists have been removed.
 * Content is fetched live from Apple Music Charts & Search + YouTube Music recommendations.
 * Only standard genre/mood Browse categories remain here to drive live search discovery.
 */
object ClassicalDemoCatalog {
    val composers: List<Composer> = emptyList()
    val works: List<Work> = emptyList()
    val recordings: List<Recording> = emptyList()
    val playlists: List<ClassicalPlaylist> = emptyList()
    val allDemoTracks: List<MovementTrack> = emptyList()

    val browseCategories: List<BrowseCategory> = listOf(
        BrowseCategory(
            id = "cat_top_charts",
            title = "Top Charts",
            subtitle = "Trending worldwide",
            palette = ArtworkPalette(Color(0xFFC81E3E), Color(0xFF8C142B), Color(0xFFFA2D48), "TC"),
        ),
        BrowseCategory(
            id = "cat_pop",
            title = "Pop",
            subtitle = "Hits & new releases",
            palette = ArtworkPalette(Color(0xFF1E56C8), Color(0xFF133682), Color(0xFF4C8DFF), "PO"),
        ),
        BrowseCategory(
            id = "cat_hiphop",
            title = "Hip-Hop",
            subtitle = "Rap & trap essentials",
            palette = ArtworkPalette(Color(0xFF7A28CB), Color(0xFF4A1580), Color(0xFFA855F7), "HH"),
        ),
        BrowseCategory(
            id = "cat_rnb",
            title = "R&B & Soul",
            subtitle = "Smooth vocals & grooves",
            palette = ArtworkPalette(Color(0xFF9A3412), Color(0xFF5C1E0A), Color(0xFFEA580C), "RB"),
        ),
        BrowseCategory(
            id = "cat_rock",
            title = "Rock",
            subtitle = "Alternative & classic",
            palette = ArtworkPalette(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF94A3B8), "RK"),
        ),
        BrowseCategory(
            id = "cat_electronic",
            title = "Electronic",
            subtitle = "House, synth & dance",
            palette = ArtworkPalette(Color(0xFF0F766E), Color(0xFF115E59), Color(0xFF2DD4BF), "EL"),
        ),
        BrowseCategory(
            id = "cat_indie",
            title = "Indie",
            subtitle = "Fresh & underground",
            palette = ArtworkPalette(Color(0xFF4D7C0F), Color(0xFF365314), Color(0xFFA3E635), "IN"),
        ),
        BrowseCategory(
            id = "cat_chill",
            title = "Chill & Focus",
            subtitle = "Ambient, lo-fi & acoustic",
            palette = ArtworkPalette(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF60A5FA), "CH"),
        ),
        BrowseCategory(
            id = "cat_jazz",
            title = "Jazz",
            subtitle = "Modern & timeless",
            palette = ArtworkPalette(Color(0xFFB45309), Color(0xFF78350F), Color(0xFFF59E0B), "JZ"),
        ),
        BrowseCategory(
            id = "cat_classical",
            title = "Classical",
            subtitle = "Orchestral & piano",
            palette = ArtworkPalette(Color(0xFF6B21A8), Color(0xFF3B0764), Color(0xFFC084FC), "CL"),
        ),
    )
}
