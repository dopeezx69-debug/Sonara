package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SonoraDao {

    // --- Songs ---
    @Query(
        """
        SELECT * FROM songs
        WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders)
        ORDER BY dateAdded DESC
        """
    )
    fun observeVisibleSongsByRecent(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongById(songId: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs WHERE contentUri = :uri LIMIT 1")
    suspend fun getSongByUri(uri: String): SongEntity?

    @Query("SELECT * FROM songs WHERE isFavorite = 1 AND folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY title COLLATE NOCASE ASC")
    fun observeFavoriteSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 AND folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeRecentlyPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE playCount > 0 AND folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 30")
    fun observeMostPlayed(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY dateAdded DESC LIMIT 20")
    fun observeRecentlyAdded(): Flow<List<SongEntity>>

    @Query(
        """
        SELECT * FROM songs
        WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders)
          AND (title LIKE '%' || :query || '%'
            OR artist LIKE '%' || :query || '%'
            OR album LIKE '%' || :query || '%'
            OR folderName LIKE '%' || :query || '%')
        ORDER BY title COLLATE NOCASE ASC
        """
    )
    fun searchSongs(query: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE album = :album AND folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY title COLLATE NOCASE ASC")
    fun observeSongsByAlbum(album: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE artist = :artist AND folderPath NOT IN (SELECT folderPath FROM excluded_folders) ORDER BY album COLLATE NOCASE ASC, title COLLATE NOCASE ASC")
    fun observeSongsByArtist(artist: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE folderPath = :folderPath ORDER BY title COLLATE NOCASE ASC")
    fun observeSongsByFolder(folderPath: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT album, artist, MAX(artworkUri) AS artworkUri, COUNT(*) AS songCount, SUM(durationMs) AS totalDurationMs
        FROM songs
        WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders)
        GROUP BY album
        ORDER BY album COLLATE NOCASE ASC
        """
    )
    fun observeAlbums(): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT artist, COUNT(*) AS songCount, COUNT(DISTINCT album) AS albumCount, MAX(artworkUri) AS artworkUri
        FROM songs
        WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders)
        GROUP BY artist
        ORDER BY artist COLLATE NOCASE ASC
        """
    )
    fun observeArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT folderPath, folderName, COUNT(*) AS songCount, SUM(durationMs) AS totalDurationMs
        FROM songs
        WHERE folderPath NOT IN (SELECT folderPath FROM excluded_folders)
        GROUP BY folderPath
        ORDER BY folderName COLLATE NOCASE ASC
        """
    )
    fun observeFolders(): Flow<List<FolderSummary>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongIgnore(song: SongEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSong(song: SongEntity): Long

    @Update
    suspend fun updateSong(song: SongEntity)

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :songId")
    suspend fun setFavorite(songId: Long, favorite: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun recordSongPlay(songId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE songs SET lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun touchLastPlayed(songId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM songs WHERE id = :songId")
    suspend fun deleteSongById(songId: Long)

    @Query("DELETE FROM songs WHERE sourceType = 'MEDIA_STORE' AND contentUri NOT IN (:activeUris)")
    suspend fun deleteStaleMediaStoreSongs(activeUris: List<String>)

    @Query("DELETE FROM songs WHERE sourceType = 'MEDIA_STORE'")
    suspend fun deleteAllMediaStoreSongs()

    // --- Playlists ---
    @Query(
        """
        SELECT p.id, p.name, p.description, p.createdAt,
               COALESCE(p.coverArtUri, (
                   SELECT s.artworkUri FROM playlist_songs ps2
                   INNER JOIN songs s ON s.id = ps2.songId
                   WHERE ps2.playlistId = p.id AND s.artworkUri IS NOT NULL
                   ORDER BY ps2.sortOrder ASC LIMIT 1
               )) AS coverArtUri,
               COUNT(ps.songId) AS songCount,
               COALESCE(SUM(s2.durationMs), 0) AS totalDurationMs
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        LEFT JOIN songs s2 ON s2.id = ps.songId
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """
    )
    fun observePlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Query(
        """
        SELECT p.id, p.name, p.description, p.createdAt,
               COALESCE(p.coverArtUri, (
                   SELECT s.artworkUri FROM playlist_songs ps2
                   INNER JOIN songs s ON s.id = ps2.songId
                   WHERE ps2.playlistId = p.id AND s.artworkUri IS NOT NULL
                   ORDER BY ps2.sortOrder ASC LIMIT 1
               )) AS coverArtUri,
               COUNT(ps.songId) AS songCount,
               COALESCE(SUM(s2.durationMs), 0) AS totalDurationMs
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        LEFT JOIN songs s2 ON s2.id = ps.songId
        WHERE p.name LIKE '%' || :query || '%' OR p.description LIKE '%' || :query || '%'
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE ASC
        """
    )
    fun searchPlaylists(query: String): Flow<List<PlaylistWithCount>>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON ps.songId = s.id
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.sortOrder ASC, ps.addedAt ASC
        """
    )
    fun observeSongsForPlaylist(playlistId: Long): Flow<List<SongEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun getNextPlaylistSortOrder(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylistMeta(playlistId: Long, name: String, description: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId")
    fun observePlaylistSongIds(playlistId: Long): Flow<List<Long>>

    // --- Excluded folders ---
    @Query("SELECT * FROM excluded_folders ORDER BY folderName COLLATE NOCASE ASC")
    fun observeExcludedFolders(): Flow<List<ExcludedFolderEntity>>

    @Query("SELECT folderPath FROM excluded_folders")
    suspend fun getExcludedFolderPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun excludeFolder(folder: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE folderPath = :folderPath")
    suspend fun restoreExcludedFolder(folderPath: String)

    // --- Persistent queue ---
    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN queue_items q ON q.songId = s.id
        ORDER BY q.position ASC
        """
    )
    suspend fun getPersistedQueueSongs(): List<SongEntity>

    @Query("DELETE FROM queue_items")
    suspend fun clearQueueItems()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<QueueItemEntity>)

    @Transaction
    suspend fun replaceQueue(songIds: List<Long>) {
        clearQueueItems()
        if (songIds.isNotEmpty()) {
            insertQueueItems(songIds.mapIndexed { index, id -> QueueItemEntity(index, id) })
        }
    }
}
