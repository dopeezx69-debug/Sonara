package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.SongEntity
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CreateEditPlaylistDialog
import com.example.ui.components.ImportOptionsSheet
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SongInfoDialog
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.QueueBottomSheet
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsAudioStudioSheet
import com.example.ui.theme.LocalSonoraAccent
import com.example.ui.theme.SonoraTheme
import com.example.ui.viewmodel.LibraryDrillDown
import com.example.ui.viewmodel.SonoraTab
import com.example.ui.viewmodel.SonoraViewModel
import com.example.util.FormatUtils

@Composable
fun SonoraApp(viewModel: SonoraViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val allSongs by viewModel.sortedLibrarySongs.collectAsStateWithLifecycle()
    val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val excludedFolders by viewModel.excludedFolders.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val drillDown by viewModel.libraryDrillDown.collectAsStateWithLifecycle()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
    val isLikedSongsOpen by viewModel.isLikedSongsOpen.collectAsStateWithLifecycle()
    val selectedPlaylistSongs by viewModel.selectedPlaylistSongs.collectAsStateWithLifecycle()
    val isNowPlayingOpen by viewModel.isNowPlayingOpen.collectAsStateWithLifecycle()
    val isQueueOpen by viewModel.isQueueOpen.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Modal state holders
    var optionsSong by remember { mutableStateOf<Pair<SongEntity, Long?>?>(null) }
    var addToPlaylistSong by remember { mutableStateOf<SongEntity?>(null) }
    var infoSong by remember { mutableStateOf<SongEntity?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showNewPlaylistForSong by remember { mutableStateOf<SongEntity?>(null) }

    // Permissions
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* notification controls degrade gracefully if declined */ },
    )

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                viewModel.scanDeviceMusic()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        },
    )

    val triggerScanDevice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanDeviceMusic()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    // SAF Pickers
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importFiles(uris)
            }
        },
    )

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.importFolder(uri)
            }
        },
    )

    // Auto-scan once on launch ONLY if permission is already granted and library empty
    LaunchedEffect(Unit) {
        val audioGranted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (audioGranted && !settings.hasAttemptedInitialScan) {
            viewModel.scanDeviceMusic()
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it.text)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        playbackState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.playback.clearError()
        }
    }

    SonoraTheme(
        accentPreset = settings.accentPreset,
        amoledTrueBlack = settings.amoledTrueBlack,
    ) {
        val accent = LocalSonoraAccent.current

        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 680.dp

                if (useRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            SonoraTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, isSelected),
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = accent.accent,
                                        selectedTextColor = accent.accent,
                                        indicatorColor = accent.accent.copy(alpha = 0.16f),
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            SonoraTabContent(
                                selectedTab = selectedTab,
                                viewModel = viewModel,
                                allSongs = allSongs,
                                favoriteSongs = favoriteSongs,
                                recentlyPlayed = recentlyPlayed,
                                mostPlayed = mostPlayed,
                                recentlyAdded = recentlyAdded,
                                albums = albums,
                                artists = artists,
                                folders = folders,
                                playlists = playlists,
                                selectedPlaylistId = selectedPlaylistId,
                                isLikedSongsOpen = isLikedSongsOpen,
                                selectedPlaylistSongs = selectedPlaylistSongs,
                                drillDown = drillDown,
                                selectedLibraryTab = settings.libraryTab,
                                selectedLibrarySort = settings.librarySort,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                playbackState = playbackState,
                                isScanning = isScanning,
                                onTriggerScan = triggerScanDevice,
                                onImportFiles = { filePickerLauncher.launch(FormatUtils.SUPPORTED_MIME_TYPES) },
                                onImportFolder = { folderPickerLauncher.launch(null) },
                                onOpenImport = { showImportSheet = true },
                                onSongMoreClick = { song, plId -> optionsSong = song to plId },
                            )

                            MiniPlayer(
                                state = playbackState,
                                onOpenNowPlaying = { viewModel.setNowPlayingOpen(true) },
                                onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                                onSkipNext = { viewModel.playback.skipNext() },
                                onSkipPrevious = { viewModel.playback.skipPrevious() },
                                onToggleFavorite = { playbackState.currentSong?.let(viewModel::toggleFavorite) },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Transparent),
                            ) {
                                MiniPlayer(
                                    state = playbackState,
                                    onOpenNowPlaying = { viewModel.setNowPlayingOpen(true) },
                                    onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                                    onSkipNext = { viewModel.playback.skipNext() },
                                    onSkipPrevious = { viewModel.playback.skipPrevious() },
                                    onToggleFavorite = { playbackState.currentSong?.let(viewModel::toggleFavorite) },
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    SonoraTab.entries.forEach { tab ->
                                        val isSelected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = { viewModel.selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, isSelected),
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = accent.accent,
                                                selectedTextColor = accent.accent,
                                                indicatorColor = accent.accent.copy(alpha = 0.16f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        SonoraTabContent(
                            selectedTab = selectedTab,
                            viewModel = viewModel,
                            allSongs = allSongs,
                            favoriteSongs = favoriteSongs,
                            recentlyPlayed = recentlyPlayed,
                            mostPlayed = mostPlayed,
                            recentlyAdded = recentlyAdded,
                            albums = albums,
                            artists = artists,
                            folders = folders,
                            playlists = playlists,
                            selectedPlaylistId = selectedPlaylistId,
                            isLikedSongsOpen = isLikedSongsOpen,
                            selectedPlaylistSongs = selectedPlaylistSongs,
                            drillDown = drillDown,
                            selectedLibraryTab = settings.libraryTab,
                            selectedLibrarySort = settings.librarySort,
                            searchQuery = searchQuery,
                            searchResults = searchResults,
                            playbackState = playbackState,
                            isScanning = isScanning,
                            onTriggerScan = triggerScanDevice,
                            onImportFiles = { filePickerLauncher.launch(FormatUtils.SUPPORTED_MIME_TYPES) },
                            onImportFolder = { folderPickerLauncher.launch(null) },
                            onOpenImport = { showImportSheet = true },
                            onSongMoreClick = { song, plId -> optionsSong = song to plId },
                            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                        )
                    }
                }
            }

            // Full-Screen Now Playing Overlay
            AnimatedVisibility(
                visible = isNowPlayingOpen && playbackState.currentSong != null,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f),
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f),
                ) + fadeOut(),
            ) {
                NowPlayingScreen(
                    state = playbackState,
                    onDismiss = { viewModel.setNowPlayingOpen(false) },
                    onTogglePlayPause = { viewModel.playback.togglePlayPause() },
                    onSeekTo = { viewModel.playback.seekTo(it) },
                    onSkipNext = { viewModel.playback.skipNext() },
                    onSkipPrevious = { viewModel.playback.skipPrevious() },
                    onToggleShuffle = { viewModel.playback.toggleShuffle() },
                    onCycleRepeat = { viewModel.playback.cycleRepeatMode() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onVolumeChange = { viewModel.playback.setVolume(it) },
                    onSpeedChange = { viewModel.playback.setPlaybackSpeed(it) },
                    onOpenQueue = { viewModel.setQueueOpen(true) },
                    onOpenEqualizer = { viewModel.setSettingsOpen(true) },
                    onOpenAddToPlaylist = { addToPlaylistSong = it },
                    onStartSleepTimer = { viewModel.playback.startSleepTimerMinutes(it) },
                    onCancelSleepTimer = { viewModel.playback.cancelSleepTimer() },
                )
            }

            // Modal Sheets & Dialogs
            if (isQueueOpen) {
                QueueBottomSheet(
                    state = playbackState,
                    onJumpToIndex = { viewModel.playback.jumpToQueueIndex(it) },
                    onMoveItem = { from, to -> viewModel.playback.moveQueueItem(from, to) },
                    onRemoveItem = { viewModel.playback.removeFromQueue(it) },
                    onClearQueue = { viewModel.playback.clearQueue() },
                    onDismiss = { viewModel.setQueueOpen(false) },
                )
            }

            if (isSettingsOpen) {
                SettingsAudioStudioSheet(
                    settings = settings,
                    eqState = eqState,
                    sleepTimerRemainingMs = playbackState.sleepTimerRemainingMs,
                    excludedFolders = excludedFolders,
                    totalTrackCount = allSongs.size,
                    totalSizeBytes = allSongs.sumOf { it.sizeBytes },
                    onApplyEqualizer = { en, preset, bands, bass, virt ->
                        viewModel.playback.applyEqualizer(en, preset, bands, bass, virt)
                    },
                    onCrossfadeChange = { viewModel.playback.setCrossfadeSeconds(it) },
                    onGaplessChange = { viewModel.setGaplessEnabled(it) },
                    onSpeedChange = { viewModel.playback.setPlaybackSpeed(it) },
                    onStartSleepTimer = { viewModel.playback.startSleepTimerMinutes(it) },
                    onCancelSleepTimer = { viewModel.playback.cancelSleepTimer() },
                    onAccentChange = { viewModel.setAccentPreset(it) },
                    onAmoledChange = { viewModel.setAmoledTrueBlack(it) },
                    onRestoreFolder = { viewModel.restoreExcludedFolder(it) },
                    onScanDevice = triggerScanDevice,
                    onImportFiles = { filePickerLauncher.launch(FormatUtils.SUPPORTED_MIME_TYPES) },
                    onImportFolder = { folderPickerLauncher.launch(null) },
                    onDismiss = { viewModel.setSettingsOpen(false) },
                )
            }

            if (showImportSheet) {
                ImportOptionsSheet(
                    onScanDevice = triggerScanDevice,
                    onImportFiles = { filePickerLauncher.launch(FormatUtils.SUPPORTED_MIME_TYPES) },
                    onImportFolder = { folderPickerLauncher.launch(null) },
                    onDismiss = { showImportSheet = false },
                )
            }

            optionsSong?.let { (song, plId) ->
                SongOptionsBottomSheet(
                    song = song,
                    onDismiss = { optionsSong = null },
                    onPlayNext = { viewModel.playback.playNext(song) },
                    onAddToQueue = { viewModel.playback.addToQueue(song) },
                    onAddToPlaylist = { addToPlaylistSong = song },
                    onToggleFavorite = { viewModel.toggleFavorite(song) },
                    onShowInfo = { infoSong = song },
                    onRemoveFromPlaylist = if (plId != null) {
                        { viewModel.removeSongFromPlaylist(plId, song.id) }
                    } else null,
                    onDeleteFromLibrary = { viewModel.deleteSong(song) },
                )
            }

            addToPlaylistSong?.let { song ->
                AddToPlaylistSheet(
                    playlists = playlists,
                    onSelectPlaylist = { pl -> viewModel.addSongToPlaylist(pl.id, song.id) },
                    onCreateNewPlaylist = { showNewPlaylistForSong = song },
                    onDismiss = { addToPlaylistSong = null },
                )
            }

            showNewPlaylistForSong?.let { song ->
                CreateEditPlaylistDialog(
                    title = "New Playlist",
                    onDismiss = { showNewPlaylistForSong = null },
                    onConfirm = { name, desc ->
                        viewModel.createPlaylist(name, desc) { newId ->
                            viewModel.addSongToPlaylist(newId, song.id)
                        }
                        showNewPlaylistForSong = null
                    },
                )
            }

            infoSong?.let { song ->
                SongInfoDialog(song = song, onDismiss = { infoSong = null })
            }
        }
    }
}

@Composable
private fun SonoraTabContent(
    selectedTab: SonoraTab,
    viewModel: SonoraViewModel,
    allSongs: List<SongEntity>,
    favoriteSongs: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    mostPlayed: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    albums: List<com.example.data.db.AlbumSummary>,
    artists: List<com.example.data.db.ArtistSummary>,
    folders: List<com.example.data.db.FolderSummary>,
    playlists: List<com.example.data.db.PlaylistWithCount>,
    selectedPlaylistId: Long?,
    isLikedSongsOpen: Boolean,
    selectedPlaylistSongs: List<SongEntity>,
    drillDown: LibraryDrillDown,
    selectedLibraryTab: com.example.data.db.LibraryTabOption,
    selectedLibrarySort: com.example.data.db.LibrarySortOption,
    searchQuery: String,
    searchResults: com.example.ui.viewmodel.SearchResultsState,
    playbackState: com.example.playback.PlaybackUiState,
    isScanning: Boolean,
    onTriggerScan: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenImport: () -> Unit,
    onSongMoreClick: (SongEntity, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (selectedTab) {
        SonoraTab.HOME -> HomeScreen(
            allSongs = allSongs,
            favoriteSongs = favoriteSongs,
            recentlyPlayed = recentlyPlayed,
            mostPlayed = mostPlayed,
            recentlyAdded = recentlyAdded,
            albums = albums,
            playbackState = playbackState,
            isScanning = isScanning,
            onPlayList = { list, idx, src, shuf ->
                viewModel.playback.playSongList(list, idx, src, shuf)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onSongMoreClick = { onSongMoreClick(it, null) },
            onOpenLikedSongs = viewModel::openLikedSongs,
            onOpenAlbum = { album ->
                viewModel.openDrillDown(LibraryDrillDown.Album(album.album, album.artist, album.artworkUri))
            },
            onOpenLibrary = { viewModel.selectTab(SonoraTab.LIBRARY) },
            onOpenImport = onOpenImport,
            onOpenSettings = { viewModel.setSettingsOpen(true) },
            onScanDevice = onTriggerScan,
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
            modifier = modifier,
        )

        SonoraTab.SEARCH -> SearchScreen(
            query = searchQuery,
            results = searchResults,
            totalSongs = allSongs.size,
            totalArtists = artists.size,
            totalAlbums = albums.size,
            totalPlaylists = playlists.size,
            playbackState = playbackState,
            onQueryChange = viewModel::updateSearchQuery,
            onPlaySongs = { list, idx, src -> viewModel.playback.playSongList(list, idx, src) },
            onToggleFavorite = viewModel::toggleFavorite,
            onSongMoreClick = { onSongMoreClick(it, null) },
            onOpenArtist = { viewModel.openDrillDown(LibraryDrillDown.Artist(it.artist)) },
            onOpenAlbum = {
                viewModel.openDrillDown(LibraryDrillDown.Album(it.album, it.artist, it.artworkUri))
            },
            onOpenPlaylist = { viewModel.openPlaylist(it.id) },
            modifier = modifier,
        )

        SonoraTab.LIBRARY -> LibraryScreen(
            songs = allSongs,
            artists = artists,
            albums = albums,
            folders = folders,
            selectedTab = selectedLibraryTab,
            selectedSort = selectedLibrarySort,
            drillDown = drillDown,
            playbackState = playbackState,
            isScanning = isScanning,
            songsForArtist = viewModel::songsByArtist,
            songsForAlbum = viewModel::songsByAlbum,
            songsForFolder = viewModel::songsByFolder,
            onSelectTab = viewModel::setLibraryTab,
            onSelectSort = viewModel::setLibrarySort,
            onOpenDrillDown = viewModel::openDrillDown,
            onCloseDrillDown = viewModel::closeDrillDown,
            onExcludeFolder = viewModel::excludeFolder,
            onPlayList = { list, idx, src, shuf ->
                viewModel.playback.playSongList(list, idx, src, shuf)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onSongMoreClick = { onSongMoreClick(it, null) },
            onOpenImport = onOpenImport,
            onScanDevice = onTriggerScan,
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
            modifier = modifier,
        )

        SonoraTab.PLAYLISTS -> PlaylistsScreen(
            allSongs = allSongs,
            favoriteSongs = favoriteSongs,
            playlists = playlists,
            selectedPlaylistId = selectedPlaylistId,
            isLikedSongsOpen = isLikedSongsOpen,
            selectedPlaylistSongs = selectedPlaylistSongs,
            playbackState = playbackState,
            playlistSongIdsFlow = viewModel::playlistSongIds,
            onOpenPlaylist = viewModel::openPlaylist,
            onOpenLikedSongs = viewModel::openLikedSongs,
            onCloseDetail = viewModel::closePlaylistDetail,
            onCreatePlaylist = { n, d -> viewModel.createPlaylist(n, d) },
            onRenamePlaylist = viewModel::renamePlaylist,
            onDeletePlaylist = viewModel::deletePlaylist,
            onAddSongToPlaylist = viewModel::addSongToPlaylist,
            onRemoveSongFromPlaylist = viewModel::removeSongFromPlaylist,
            onPlayList = { list, idx, src, shuf ->
                viewModel.playback.playSongList(list, idx, src, shuf)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onSongMoreClick = onSongMoreClick,
            modifier = modifier,
        )
    }
}

private fun tabIcon(tab: SonoraTab, selected: Boolean) = when (tab) {
    SonoraTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    SonoraTab.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
    SonoraTab.LIBRARY -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    SonoraTab.PLAYLISTS -> if (selected) Icons.Filled.QueueMusic else Icons.Outlined.QueueMusic
}
