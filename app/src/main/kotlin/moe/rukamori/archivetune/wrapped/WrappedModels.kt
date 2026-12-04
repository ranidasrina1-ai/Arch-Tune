/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.wrapped

import androidx.compose.runtime.Immutable
import moe.rukamori.archivetune.db.entities.Album
import moe.rukamori.archivetune.db.entities.Artist
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.db.entities.SongWithStats

enum class WrappedTimeRange(val label: String) {
    THIS_YEAR("This Year"),
    LAST_YEAR("Last Year"),
    ALL_TIME("All Time"),
}

@Immutable
data class WrappedData(
    val timeRange: WrappedTimeRange,
    val yearLabel: String,
    val fromTimeStamp: Long,
    val toTimeStamp: Long,
    val totalPlayTimeMs: Long,
    val totalMinutes: Long = totalPlayTimeMs / 60000L,
    val uniqueSongsCount: Int,
    val uniqueArtistsCount: Int,
    val uniqueAlbumsCount: Int,
    val topSong: Song?,
    val topSongStats: SongWithStats?,
    val top5Songs: List<Song>,
    val top5SongsStats: List<SongWithStats>,
    val topArtist: Artist?,
    val top5Artists: List<Artist>,
    val topAlbum: Album?,
    val top5Albums: List<Album>,
    val dominantVibe: String = "Sonic Explorer",
)

sealed interface WrappedUiState {
    data object Loading : WrappedUiState

    data class InsufficientData(
        val songsPlayed: Int,
        val minSongsRequired: Int = 3,
    ) : WrappedUiState

    data class Ready(val data: WrappedData) : WrappedUiState
}

const val ArchiveWrappedRoute = "archive_wrapped"
