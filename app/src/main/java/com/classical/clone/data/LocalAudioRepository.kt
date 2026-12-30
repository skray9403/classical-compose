package com.classical.clone.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalLibrarySnapshot(
    val recordings: List<Recording> = emptyList(),
    val tracks: List<MovementTrack> = emptyList(),
    val composers: List<Composer> = emptyList(),
)

class LocalAudioRepository(private val context: Context) {

    private val palettePool = listOf(
        ArtworkPalette(Color(0xFF25242B), Color(0xFF514B63), Color(0xFFD5CEF0), "♪"),
        ArtworkPalette(Color(0xFF2A1E24), Color(0xFF6E3A4D), Color(0xFFF4C5D3), "♪"),
        ArtworkPalette(Color(0xFF1B2B34), Color(0xFF3B657A), Color(0xFFB8E2F2), "♪"),
        ArtworkPalette(Color(0xFF2B251D), Color(0xFF6E573E), Color(0xFFEBD3B0), "♪"),
    )

    suspend fun scanLocalAudio(): LocalLibrarySnapshot = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<MovementTrack>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.COMPOSER,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val composerCol = cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)

                var idx = 0
                while (cursor.moveToNext() && idx < 250) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Untitled Movement"
                    val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" && it.isNotBlank() } ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Local Recording"
                    val albumId = cursor.getLong(albumIdCol)
                    val duration = cursor.getLong(durCol).coerceAtLeast(1000L)
                    val composerRaw = if (composerCol >= 0) cursor.getString(composerCol) else null
                    val composerName = composerRaw?.takeIf { it.isNotBlank() } ?: artist

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId,
                    ).toString()

                    val basePalette = palettePool[idx % palettePool.size]
                    val initials = composerName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifEmpty { "♪" }
                    val artwork = basePalette.copy(monogram = initials, uri = albumArtUri)

                    tracks.add(
                        MovementTrack(
                            id = "local_trk_$id",
                            recordingId = "local_rec_$albumId",
                            workId = "local_work_$albumId",
                            workTitle = album,
                            composerName = composerName,
                            composerShort = composerName.uppercase(),
                            catalogNumber = "Local",
                            title = title,
                            artists = artist,
                            durationMs = duration,
                            artwork = artwork,
                            audioUri = contentUri.toString(),
                            traits = listOf(AudioTrait.LOSSLESS),
                            recordLabel = "On-Device Library",
                            isLocal = true,
                        ),
                    )
                    idx++
                }
            }
        }

        val recordings = tracks.groupBy { it.recordingId }.map { (recId, recTracks) ->
            val first = recTracks.first()
            Recording(
                id = recId,
                workId = first.workId,
                composerId = "local_comp_${first.composerName.lowercase().hashCode()}",
                composerName = first.composerName,
                composerShort = first.composerShort,
                title = first.workTitle,
                catalogNumber = "Local",
                artists = first.artists,
                year = 2026,
                recordLabel = "On-Device Library",
                artwork = first.artwork,
                traits = listOf(AudioTrait.LOSSLESS),
                tracks = recTracks,
                isLocal = true,
            )
        }

        val composers = recordings.groupBy { it.composerName }.map { (name, recs) ->
            val first = recs.first()
            Composer(
                id = first.composerId,
                name = name,
                shortName = name.uppercase(),
                role = "Local Library",
                eraYears = "ON-DEVICE COMPOSER • ${recs.size} RECORDING${if (recs.size == 1) "" else "S"}",
                period = "Local",
                bio = "Imported from your on-device audio library.",
                artwork = first.artwork,
            )
        }

        LocalLibrarySnapshot(
            recordings = recordings,
            tracks = tracks,
            composers = composers,
        )
    }
}
