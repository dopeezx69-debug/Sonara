package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.AlbumSummary
import com.example.data.db.ArtistSummary
import com.example.data.db.FolderSummary
import com.example.data.db.LibrarySortOption
import com.example.data.db.LibraryTabOption
import com.example.data.db.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.EmptyLibraryHero
import com.example.ui.components.SongArtwork
import com.example.ui.components.SongRow
import com.example.ui.theme.LocalSonoraAccent
import com.example.ui.viewmodel.LibraryDrillDown
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.Flow

@Composable
fun LibraryScreen(
    songs: List<SongEntity>,
    artists: List<ArtistSummary>,
    albums: List<AlbumSummary>,
    folders: List<FolderSummary>,
    selectedTab: LibraryTabOption,
    selectedSort: LibrarySortOption,
    drillDown: LibraryDrillDown,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
    songsForArtist: (String) -> Flow<List<SongEntity>>,
    songsForAlbum: (String) -> Flow<List<SongEntity>>,
    songsForFolder: (String) -> Flow<List<SongEntity>>,
    onSelectTab: (LibraryTabOption) -> Unit,
    onSelectSort: (LibrarySortOption) -> Unit,
    onOpenDrillDown: (LibraryDrillDown) -> Unit,
    onCloseDrillDown: () -> Unit,
    onExcludeFolder: (String, String) -> Unit,
    onPlayList: (List<SongEntity>, Int, String, Boolean?) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onOpenImport: () -> Unit,
    onScanDevice: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalSonoraAccent.current

    if (drillDown !is LibraryDrillDown.None) {
        BackHandler { onCloseDrillDown() }
        LibraryDrillDownView(
            drillDown = drillDown,
            playbackState = playbackState,
            songsForArtist = songsForArtist,
            songsForAlbum = songsForAlbum,
            songsForFolder = songsForFolder,
            onBack = onCloseDrillDown,
            onExcludeFolder = onExcludeFolder,
            onPlayList = onPlayList,
            onToggleFavorite = onToggleFavorite,
            onSongMoreClick = onSongMoreClick,
            modifier = modifier,
        )
        return
    }

    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Your Library",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${songs.size} tracks • ${folders.size} folders",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(
                    onClick = onScanDevice,
                    enabled = !isScanning,
                    modifier = Modifier.testTag("library_rescan_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan device storage")
                }
                IconButton(
                    onClick = onOpenImport,
                    modifier = Modifier.testTag("library_import_button"),
                ) {
                    Icon(Icons.Filled.AddCircleOutline, contentDescription = "Import music", tint = accent.accent)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryTabOption.entries) { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.accent,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("library_tab_${tab.key}"),
                )
            }
        }

        if (songs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                EmptyLibraryHero(
                    isScanning = isScanning,
                    onScanDevice = onScanDevice,
                    onImportFiles = onImportFiles,
                    onImportFolder = onImportFolder,
                )
            }
            return
        }

        if (selectedTab == LibraryTabOption.SONGS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { sortMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort tracks",
                            tint = accent.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(selectedSort.label, style = MaterialTheme.typography.labelLarge)
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                    ) {
                        LibrarySortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    onSelectSort(option)
                                    sortMenuOpen = false
                                },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onPlayList(songs, 0, "Your Library", true) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Shuffle", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onPlayList(songs, 0, "Your Library", false) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent.accent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            when (selectedTab) {
                LibraryTabOption.SONGS -> {
                    itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                        SongRow(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            isPlaying = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                            onClick = { onPlayList(songs, idx, "Your Library", false) },
                            onToggleFavorite = { onToggleFavorite(song) },
                            onMoreClick = { onSongMoreClick(song) },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                LibraryTabOption.ARTISTS -> {
                    items(artists, key = { it.artist }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDrillDown(LibraryDrillDown.Artist(artist.artist)) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (artist.artworkUri != null) {
                                    SongArtwork(
                                        artworkUri = artist.artworkUri,
                                        contentDescription = artist.artist,
                                        shape = CircleShape,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = accent.accent)
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    artist.artist,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${artist.songCount} track${if (artist.songCount == 1) "" else "s"} • ${artist.albumCount} album${if (artist.albumCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                LibraryTabOption.ALBUMS -> {
                    items(albums, key = { it.album }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenDrillDown(
                                        LibraryDrillDown.Album(album.album, album.artist, album.artworkUri)
                                    )
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SongArtwork(
                                artworkUri = album.artworkUri,
                                contentDescription = album.album,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(54.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    album.album,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${album.artist} • ${album.songCount} track${if (album.songCount == 1) "" else "s"} • ${FormatUtils.formatTotalDurationHuman(album.totalDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                LibraryTabOption.FOLDERS -> {
                    items(folders, key = { it.folderPath }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenDrillDown(LibraryDrillDown.Folder(folder.folderPath, folder.folderName))
                                }
                                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = accent.accent)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    folder.folderName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${folder.songCount} track${if (folder.songCount == 1) "" else "s"} • ${FormatUtils.formatTotalDurationHuman(folder.totalDurationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { onExcludeFolder(folder.folderPath, folder.folderName) },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = "Hide folder ${folder.folderName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryDrillDownView(
    drillDown: LibraryDrillDown,
    playbackState: PlaybackUiState,
    songsForArtist: (String) -> Flow<List<SongEntity>>,
    songsForAlbum: (String) -> Flow<List<SongEntity>>,
    songsForFolder: (String) -> Flow<List<SongEntity>>,
    onBack: () -> Unit,
    onExcludeFolder: (String, String) -> Unit,
    onPlayList: (List<SongEntity>, Int, String, Boolean?) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalSonoraAccent.current
    val tracksFlow = remember(drillDown) {
        when (drillDown) {
            is LibraryDrillDown.Artist -> songsForArtist(drillDown.name)
            is LibraryDrillDown.Album -> songsForAlbum(drillDown.name)
            is LibraryDrillDown.Folder -> songsForFolder(drillDown.path)
            LibraryDrillDown.None -> kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }
    val tracks by tracksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val title = when (drillDown) {
        is LibraryDrillDown.Artist -> drillDown.name
        is LibraryDrillDown.Album -> drillDown.name
        is LibraryDrillDown.Folder -> drillDown.name
        LibraryDrillDown.None -> ""
    }
    val subtitle = when (drillDown) {
        is LibraryDrillDown.Artist -> "Artist • ${tracks.size} tracks"
        is LibraryDrillDown.Album -> "${drillDown.artist} • ${tracks.size} tracks"
        is LibraryDrillDown.Folder -> "${tracks.size} tracks in folder"
        LibraryDrillDown.None -> ""
    }
    val artUri = when (drillDown) {
        is LibraryDrillDown.Album -> drillDown.artworkUri
        else -> tracks.firstOrNull { it.artworkUri != null }?.artworkUri
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            if (drillDown is LibraryDrillDown.Folder) {
                IconButton(onClick = { onExcludeFolder(drillDown.path, drillDown.name) }) {
                    Icon(
                        Icons.Filled.VisibilityOff,
                        contentDescription = "Hide folder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SongArtwork(
                        artworkUri = artUri,
                        contentDescription = title,
                        shape = if (drillDown is LibraryDrillDown.Artist) CircleShape else RoundedCornerShape(18.dp),
                        modifier = Modifier.size(168.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onPlayList(tracks, 0, title, false) },
                            enabled = tracks.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent.accent),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play All")
                        }
                        OutlinedButton(
                            onClick = { onPlayList(tracks, 0, title, true) },
                            enabled = tracks.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            itemsIndexed(tracks, key = { _, s -> "dd_${s.id}" }) { idx, song ->
                SongRow(
                    song = song,
                    isCurrent = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                    onClick = { onPlayList(tracks, idx, title, false) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onMoreClick = { onSongMoreClick(song) },
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}
