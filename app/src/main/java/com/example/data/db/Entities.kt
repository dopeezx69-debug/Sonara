package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["title"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["folderPath"]),
    ],
)
data class SongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long = -1L,
    val durationMs: Long = 0L,
    val folderPath: String = "",
    val folderName: String = "Imported",
    val mimeType: String = "audio/mpeg",
    val fileExtension: String = "MP3",
    val bitrateBps: Int = 0,
    val sampleRateHz: Int = 0,
    val sizeBytes: Long = 0L,
    val dateAdded: Long = System.currentTimeMillis(),
    val artworkUri: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val sourceType: String = SOURCE_MEDIA_STORE,
) {
    companion object {
        const val SOURCE_MEDIA_STORE = "MEDIA_STORE"
        const val SOURCE_SAF_IMPORT = "SAF_IMPORT"
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val coverArtUri: String? = null,
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["songId"]),
    ],
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolderEntity(
    @PrimaryKey val folderPath: String,
    val folderName: String,
    val excludedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "queue_items",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["songId"])],
)
data class QueueItemEntity(
    @PrimaryKey val position: Int,
    val songId: Long,
)

data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val description: String,
    val createdAt: Long,
    val coverArtUri: String?,
    @ColumnInfo(name = "songCount") val songCount: Int,
    @ColumnInfo(name = "totalDurationMs") val totalDurationMs: Long,
)

data class AlbumSummary(
    val album: String,
    val artist: String,
    val artworkUri: String?,
    val songCount: Int,
    val totalDurationMs: Long,
)

data class ArtistSummary(
    val artist: String,
    val songCount: Int,
    val albumCount: Int,
    val artworkUri: String?,
)

data class FolderSummary(
    val folderPath: String,
    val folderName: String,
    val songCount: Int,
    val totalDurationMs: Long,
)

enum class RepeatModeOption(val key: String) {
    OFF("off"),
    ALL("all"),
    ONE("one");

    fun next(): RepeatModeOption = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromKey(key: String?): RepeatModeOption =
            entries.firstOrNull { it.key == key } ?: OFF
    }
}

enum class LibrarySortOption(val key: String, val label: String) {
    RECENT("recent", "Recently Added"),
    TITLE("title", "A – Z"),
    ARTIST("artist", "Artist");

    companion object {
        fun fromKey(key: String?): LibrarySortOption =
            entries.firstOrNull { it.key == key } ?: RECENT
    }
}

enum class LibraryTabOption(val key: String, val label: String) {
    SONGS("songs", "Songs"),
    ARTISTS("artists", "Artists"),
    ALBUMS("albums", "Albums"),
    FOLDERS("folders", "Folders");

    companion object {
        fun fromKey(key: String?): LibraryTabOption =
            entries.firstOrNull { it.key == key } ?: SONGS
    }
}
