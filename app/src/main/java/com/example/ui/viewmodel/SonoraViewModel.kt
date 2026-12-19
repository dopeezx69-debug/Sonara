package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.ExcludedFolderEntity
import com.example.data.db.FolderSummary
import com.example.data.db.LibrarySortOption
import com.example.data.db.LibraryTabOption
import com.example.data.db.PlaylistWithCount
import com.example.data.db.SongEntity
import com.example.data.prefs.SonoraSettings
import com.example.data.repository.MusicRepository
import com.example.playback.EqualizerState
import com.example.playback.PlaybackController
import com.example.playback.PlaybackUiState
import com.example.playback.SonoraServiceBridge
import com.example.ui.theme.AccentPreset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SonoraTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
    PLAYLISTS("Playlists"),
}

sealed interface LibraryDrillDown {
    data object None : LibraryDrillDown
    data class Artist(val name: String) : LibraryDrillDown
    data class Album(val name: String, val artist: String, val artworkUri: String?) : LibraryDrillDown
    data class Folder(val path: String, val name: String) : LibraryDrillDown
}

data class SearchResultsState(
    val query: String = "",
    val songs: List<SongEntity> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val playlists: List<PlaylistWithCount> = emptyList(),
)

data class ScanStatusMessage(
    val text: String,
    val isError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SonoraViewModel(
    private val repository: MusicRepository,
    val playback: PlaybackController,
) : ViewModel() {

    val settings: StateFlow<SonoraSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SonoraSettings())

    val playbackState: StateFlow<PlaybackUiState> = playback.state

    private val _allSongsRaw: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sortedLibrarySongs: StateFlow<List<SongEntity>> = combine(
        _allSongsRaw,
        settings,
    ) { songs, prefs ->
        when (prefs.librarySort) {
            LibrarySortOption.RECENT -> songs.sortedByDescending { it.dateAdded }
            LibrarySortOption.TITLE -> songs.sortedBy { it.title.lowercase() }
            LibrarySortOption.ARTIST -> songs.sortedWith(
                compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.title.lowercase() })
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteSongs: StateFlow<List<SongEntity>> = repository.favoriteSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = repository.mostPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = repository.recentlyAdded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = repository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val excludedFolders: StateFlow<List<ExcludedFolderEntity>> = repository.excludedFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val equalizerState: StateFlow<EqualizerState> = combine(
        settings,
        SonoraServiceBridge.eqSupported,
        SonoraServiceBridge.eqMinBandMb,
        SonoraServiceBridge.eqMaxBandMb,
        SonoraServiceBridge.eqBandLabels,
    ) { prefs, supported, minMb, maxMb, labels ->
        EqualizerState(
            isSupported = supported,
            enabled = prefs.eqEnabled,
            presetName = prefs.eqPresetName,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bandLabels = labels,
            bandLevelsMb = prefs.eqBandLevelsMb,
            bassBoostStrength = prefs.bassBoostStrength,
            virtualizerStrength = prefs.virtualizerStrength,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EqualizerState())

    // --- Navigation & UI state ---
    private val _selectedTab = MutableStateFlow(SonoraTab.HOME)
    val selectedTab: StateFlow<SonoraTab> = _selectedTab.asStateFlow()

    private val _libraryDrillDown = MutableStateFlow<LibraryDrillDown>(LibraryDrillDown.None)
    val libraryDrillDown: StateFlow<LibraryDrillDown> = _libraryDrillDown.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    private val _isLikedSongsOpen = MutableStateFlow(false)
    val isLikedSongsOpen: StateFlow<Boolean> = _isLikedSongsOpen.asStateFlow()

    private val _isNowPlayingOpen = MutableStateFlow(false)
    val isNowPlayingOpen: StateFlow<Boolean> = _isNowPlayingOpen.asStateFlow()

    private val _isQueueOpen = MutableStateFlow(false)
    val isQueueOpen: StateFlow<Boolean> = _isQueueOpen.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusBanner = MutableStateFlow<ScanStatusMessage?>(null)
    val statusBanner: StateFlow<ScanStatusMessage?> = _statusBanner.asStateFlow()

    val searchResults: StateFlow<SearchResultsState> = combine(
        _searchQuery,
        _allSongsRaw,
        artists,
        albums,
        playlists,
    ) { rawQuery, allSongs, allArtists, allAlbums, allPlaylists ->
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            SearchResultsState()
        } else {
            val lower = q.lowercase()
            SearchResultsState(
                query = q,
                songs = allSongs.filter {
                    it.title.lowercase().contains(lower) ||
                        it.artist.lowercase().contains(lower) ||
                        it.album.lowercase().contains(lower) ||
                        it.folderName.lowercase().contains(lower)
                },
                artists = allArtists.filter { it.artist.lowercase().contains(lower) },
                albums = allAlbums.filter {
                    it.album.lowercase().contains(lower) || it.artist.lowercase().contains(lower)
                },
                playlists = allPlaylists.filter {
                    it.name.lowercase().contains(lower) || it.description.lowercase().contains(lower)
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResultsState())

    val selectedPlaylistSongs: StateFlow<List<SongEntity>> = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.songsForPlaylist(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            _allSongsRaw.collect { songs ->
                playback.updateSongCache(songs)
            }
        }
    }

    fun selectTab(tab: SonoraTab) {
        _selectedTab.value = tab
    }

    fun openDrillDown(drillDown: LibraryDrillDown) {
        _libraryDrillDown.value = drillDown
        _selectedTab.value = SonoraTab.LIBRARY
    }

    fun closeDrillDown() {
        _libraryDrillDown.value = LibraryDrillDown.None
    }

    fun openPlaylist(playlistId: Long) {
        _isLikedSongsOpen.value = false
        _selectedPlaylistId.value = playlistId
        _selectedTab.value = SonoraTab.PLAYLISTS
    }

    fun openLikedSongs() {
        _selectedPlaylistId.value = null
        _isLikedSongsOpen.value = true
        _selectedTab.value = SonoraTab.PLAYLISTS
    }

    fun closePlaylistDetail() {
        _selectedPlaylistId.value = null
        _isLikedSongsOpen.value = false
    }

    fun setNowPlayingOpen(open: Boolean) {
        _isNowPlayingOpen.value = open
    }

    fun setQueueOpen(open: Boolean) {
        _isQueueOpen.value = open
    }

    fun setSettingsOpen(open: Boolean) {
        _isSettingsOpen.value = open
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun songsByArtist(artist: String): Flow<List<SongEntity>> = repository.songsByArtist(artist)
    fun songsByAlbum(album: String): Flow<List<SongEntity>> = repository.songsByAlbum(album)
    fun songsByFolder(path: String): Flow<List<SongEntity>> = repository.songsByFolder(path)
    fun playlistSongIds(playlistId: Long): Flow<List<Long>> = repository.playlistSongIds(playlistId)

    // --- Scanning & Importing ---
    fun scanDeviceMusic() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val summary = repository.scanDeviceLibrary()
                val msg = when {
                    summary.totalFound == 0 -> "No local music found on device storage. Try importing files or folders."
                    summary.addedCount > 0 -> "Added ${summary.addedCount} new track${if (summary.addedCount == 1) "" else "s"} (${summary.totalFound} total scanned)."
                    else -> "Library is up to date (${summary.totalFound} tracks verified)."
                }
                _statusBanner.value = ScanStatusMessage(msg)
            } catch (e: Exception) {
                _statusBanner.value = ScanStatusMessage("Scan failed: ${e.message}", isError = true)
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val summary = repository.importFiles(uris)
                val msg = if (summary.addedCount > 0) {
                    "Imported ${summary.addedCount} track${if (summary.addedCount == 1) "" else "s"} to SONORA."
                } else {
                    "Selected track${if (uris.size == 1) " is" else "s are"} already in your library."
                }
                _statusBanner.value = ScanStatusMessage(msg)
            } catch (e: Exception) {
                _statusBanner.value = ScanStatusMessage("Import failed: ${e.message}", isError = true)
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val summary = repository.importFolder(treeUri)
                val msg = when {
                    summary.addedCount > 0 -> "Imported ${summary.addedCount} track${if (summary.addedCount == 1) "" else "s"} from folder."
                    summary.totalFound > 0 -> "Folder already synced (${summary.totalFound} tracks)."
                    else -> "No supported audio files found inside that folder."
                }
                _statusBanner.value = ScanStatusMessage(msg)
            } catch (e: Exception) {
                _statusBanner.value = ScanStatusMessage("Folder import failed: ${e.message}", isError = true)
            } finally {
                _isScanning.value = false
            }
        }
    }

    // --- Library Actions ---
    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(song.id, !song.isFavorite)
        }
    }

    fun deleteSong(song: SongEntity) {
        viewModelScope.launch {
            repository.deleteSong(song.id)
            _statusBanner.value = ScanStatusMessage("Removed \"${song.title}\" from library.")
        }
    }

    fun setLibrarySort(sort: LibrarySortOption) {
        viewModelScope.launch { repository.preferences.setLibrarySort(sort) }
    }

    fun setLibraryTab(tab: LibraryTabOption) {
        viewModelScope.launch { repository.preferences.setLibraryTab(tab) }
    }

    fun excludeFolder(folderPath: String, folderName: String) {
        viewModelScope.launch {
            repository.excludeFolder(folderPath, folderName)
            if (_libraryDrillDown.value is LibraryDrillDown.Folder &&
                (_libraryDrillDown.value as LibraryDrillDown.Folder).path == folderPath
            ) {
                _libraryDrillDown.value = LibraryDrillDown.None
            }
            _statusBanner.value = ScanStatusMessage("Hidden folder \"$folderName\". Restore it in Settings.")
        }
    }

    fun restoreExcludedFolder(folderPath: String) {
        viewModelScope.launch { repository.restoreExcludedFolder(folderPath) }
    }

    // --- Playlist Actions ---
    fun createPlaylist(name: String, description: String = "", onCreated: ((Long) -> Unit)? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name, description)
            _statusBanner.value = ScanStatusMessage("Created playlist \"${name.trim()}\".")
            onCreated?.invoke(id)
        }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, name, description)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
            _statusBanner.value = ScanStatusMessage("Playlist deleted.")
        }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            _statusBanner.value = ScanStatusMessage("Added to playlist.")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    // --- Theme & Audio Settings ---
    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { repository.preferences.setAccentPreset(preset) }
    }

    fun setAmoledTrueBlack(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAmoledTrueBlack(enabled) }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setGaplessEnabled(enabled) }
    }

    class Factory(
        private val repository: MusicRepository,
        private val playback: PlaybackController,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SonoraViewModel(repository, playback) as T
        }
    }
}
