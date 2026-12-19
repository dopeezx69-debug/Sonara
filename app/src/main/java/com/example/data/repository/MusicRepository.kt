package com.example.data.repository

import android.net.Uri
import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.ExcludedFolderEntity
import com.example.data.db.FolderSummary
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistSongCrossRef
import com.example.data.db.PlaylistWithCount
import com.example.data.db.SongEntity
import com.example.data.db.SonoraDao
import com.example.data.prefs.SonoraPreferences
import com.example.data.prefs.SonoraSettings
import com.example.data.scanner.LocalMusicScanner
import kotlinx.coroutines.flow.Flow

data class ImportSummary(
    val addedCount: Int,
    val totalFound: Int,
    val skippedCount: Int,
)

class MusicRepository(
    private val dao: SonoraDao,
    val preferences: SonoraPreferences,
    private val scanner: LocalMusicScanner,
) {
    val settings: Flow<SonoraSettings> = preferences.settingsFlow
    val allSongs: Flow<List<SongEntity>> = dao.observeVisibleSongsByRecent()
    val favoriteSongs: Flow<List<SongEntity>> = dao.observeFavoriteSongs()
    val recentlyPlayed: Flow<List<SongEntity>> = dao.observeRecentlyPlayed()
    val mostPlayed: Flow<List<SongEntity>> = dao.observeMostPlayed()
    val recentlyAdded: Flow<List<SongEntity>> = dao.observeRecentlyAdded()
    val albums: Flow<List<AlbumSummary>> = dao.observeAlbums()
    val artists: Flow<List<ArtistSummary>> = dao.observeArtists()
    val folders: Flow<List<FolderSummary>> = dao.observeFolders()
    val playlists: Flow<List<PlaylistWithCount>> = dao.observePlaylistsWithCount()
    val excludedFolders: Flow<List<ExcludedFolderEntity>> = dao.observeExcludedFolders()

    fun searchSongs(query: String): Flow<List<SongEntity>> = dao.searchSongs(query)
    fun searchPlaylists(query: String): Flow<List<PlaylistWithCount>> = dao.searchPlaylists(query)
    fun songsForPlaylist(playlistId: Long): Flow<List<SongEntity>> = dao.observeSongsForPlaylist(playlistId)
    fun songsByAlbum(album: String): Flow<List<SongEntity>> = dao.observeSongsByAlbum(album)
    fun songsByArtist(artist: String): Flow<List<SongEntity>> = dao.observeSongsByArtist(artist)
    fun songsByFolder(folderPath: String): Flow<List<SongEntity>> = dao.observeSongsByFolder(folderPath)
    fun playlistSongIds(playlistId: Long): Flow<List<Long>> = dao.observePlaylistSongIds(playlistId)

    suspend fun getSongById(id: Long): SongEntity? = dao.getSongById(id)
    suspend fun getPersistedQueueSongs(): List<SongEntity> = dao.getPersistedQueueSongs()
    suspend fun saveQueue(songIds: List<Long>) = dao.replaceQueue(songIds)

    suspend fun scanDeviceLibrary(): ImportSummary {
        val result = scanner.scanDeviceMediaStore()
        var added = 0
        val activeUris = mutableListOf<String>()
        for (song in result.songs) {
            activeUris.add(song.contentUri)
            val existing = dao.getSongByUri(song.contentUri)
            if (existing == null) {
                val id = dao.insertSongIgnore(song)
                if (id > 0L) added++
            } else {
                dao.updateSong(
                    existing.copy(
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        albumId = song.albumId,
                        durationMs = if (song.durationMs > 0) song.durationMs else existing.durationMs,
                        artworkUri = song.artworkUri ?: existing.artworkUri,
                        bitrateBps = if (song.bitrateBps > 0) song.bitrateBps else existing.bitrateBps,
                        sizeBytes = if (song.sizeBytes > 0) song.sizeBytes else existing.sizeBytes,
                        folderPath = song.folderPath,
                        folderName = song.folderName,
                    )
                )
            }
        }
        if (activeUris.isNotEmpty()) {
            dao.deleteStaleMediaStoreSongs(activeUris)
        }
        preferences.setInitialScanAttempted()
        return ImportSummary(addedCount = added, totalFound = result.scannedCount, skippedCount = result.skippedCount)
    }

    suspend fun importFiles(uris: List<Uri>): ImportSummary {
        val result = scanner.importDocumentUris(uris)
        var added = 0
        for (song in result.songs) {
            val id = dao.insertSongIgnore(song)
            if (id > 0L) added++
        }
        return ImportSummary(addedCount = added, totalFound = result.scannedCount, skippedCount = result.skippedCount)
    }

    suspend fun importFolder(treeUri: Uri): ImportSummary {
        val result = scanner.importFolderTree(treeUri)
        var added = 0
        for (song in result.songs) {
            val id = dao.insertSongIgnore(song)
            if (id > 0L) added++
        }
        return ImportSummary(addedCount = added, totalFound = result.scannedCount, skippedCount = result.skippedCount)
    }

    suspend fun toggleFavorite(songId: Long, newFavorite: Boolean) = dao.setFavorite(songId, newFavorite)
    suspend fun recordPlay(songId: Long) = dao.recordSongPlay(songId)
    suspend fun touchLastPlayed(songId: Long) = dao.touchLastPlayed(songId)
    suspend fun deleteSong(songId: Long) = dao.deleteSongById(songId)

    suspend fun createPlaylist(name: String, description: String = ""): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim(), description = description.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String, description: String) {
        dao.updatePlaylistMeta(playlistId, name.trim(), description.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        val nextOrder = dao.getNextPlaylistSortOrder(playlistId)
        dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId, songId, nextOrder))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun excludeFolder(folderPath: String, folderName: String) {
        dao.excludeFolder(ExcludedFolderEntity(folderPath, folderName))
    }

    suspend fun restoreExcludedFolder(folderPath: String) {
        dao.restoreExcludedFolder(folderPath)
    }
}
