package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.PlaylistWithCount
import com.example.data.db.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.CreateEditPlaylistDialog
import com.example.ui.components.SongArtwork
import com.example.ui.components.SongRow
import com.example.ui.theme.LocalSonoraAccent
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.Flow

@Composable
fun PlaylistsScreen(
    allSongs: List<SongEntity>,
    favoriteSongs: List<SongEntity>,
    playlists: List<PlaylistWithCount>,
    selectedPlaylistId: Long?,
    isLikedSongsOpen: Boolean,
    selectedPlaylistSongs: List<SongEntity>,
    playbackState: PlaybackUiState,
    playlistSongIdsFlow: (Long) -> Flow<List<Long>>,
    onOpenPlaylist: (Long) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onCloseDetail: () -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onRenamePlaylist: (Long, String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddSongToPlaylist: (Long, Long) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    onPlayList: (List<SongEntity>, Int, String, Boolean?) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onSongMoreClick: (SongEntity, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalSonoraAccent.current
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        CreateEditPlaylistDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, desc ->
                onCreatePlaylist(name, desc)
                showCreateDialog = false
            },
        )
    }

    if (isLikedSongsOpen) {
        BackHandler { onCloseDetail() }
        PlaylistDetailContent(
            title = "Liked Songs",
            description = "Tracks you hearted across SONORA",
            coverUri = null,
            useLikedArtwork = true,
            songs = favoriteSongs,
            allSongs = allSongs,
            isUserPlaylist = false,
            playbackState = playbackState,
            playlistId = null,
            existingSongIds = favoriteSongs.map { it.id }.toSet(),
            onBack = onCloseDetail,
            onPlayList = onPlayList,
            onToggleFavorite = onToggleFavorite,
            onSongMoreClick = { onSongMoreClick(it, null) },
            onRename = { _, _ -> },
            onDelete = {},
            onAddSong = {},
            onRemoveSong = {},
            modifier = modifier,
        )
        return
    }

    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    if (selectedPlaylist != null) {
        BackHandler { onCloseDetail() }
        val existingIds by remember(selectedPlaylist.id) {
            playlistSongIdsFlow(selectedPlaylist.id)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        PlaylistDetailContent(
            title = selectedPlaylist.name,
            description = selectedPlaylist.description.ifEmpty { "Custom offline playlist" },
            coverUri = selectedPlaylist.coverArtUri,
            useLikedArtwork = false,
            songs = selectedPlaylistSongs,
            allSongs = allSongs,
            isUserPlaylist = true,
            playbackState = playbackState,
            playlistId = selectedPlaylist.id,
            existingSongIds = existingIds.toSet(),
            onBack = onCloseDetail,
            onPlayList = onPlayList,
            onToggleFavorite = onToggleFavorite,
            onSongMoreClick = { onSongMoreClick(it, selectedPlaylist.id) },
            onRename = { name, desc -> onRenamePlaylist(selectedPlaylist.id, name, desc) },
            onDelete = { onDeletePlaylist(selectedPlaylist.id) },
            onAddSong = { songId -> onAddSongToPlaylist(selectedPlaylist.id, songId) },
            onRemoveSong = { songId -> onRemoveSongFromPlaylist(selectedPlaylist.id, songId) },
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 14.dp),
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Playlists",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("create_playlist_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Pinned Liked Songs Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(112.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenLikedSongs)
                    .testTag("liked_songs_card"),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_playlist_liked),
                    contentDescription = "Liked Songs",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.85f),
                                    accent.glow.copy(alpha = 0.35f),
                                )
                            )
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = accent.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PINNED", style = MaterialTheme.typography.labelSmall, color = accent.accent)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Liked Songs", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        Text(
                            "${favoriteSongs.size} favorite track${if (favoriteSongs.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(accent.accent)
                            .clickable(enabled = favoriteSongs.isNotEmpty()) {
                                onPlayList(favoriteSongs, 0, "Liked Songs", false)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Play liked songs",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (playlists.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        "Create your first playlist",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Organize your offline MP3 & FLAC collection into unlimited custom mixes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item {
                Text(
                    text = "Your Playlists (${playlists.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(playlists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlaylist(pl.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("playlist_row_${pl.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SongArtwork(
                        artworkUri = pl.coverArtUri,
                        contentDescription = pl.name,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(60.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            pl.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${pl.songCount} track${if (pl.songCount == 1) "" else "s"} • ${FormatUtils.formatTotalDurationHuman(pl.totalDurationMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistDetailContent(
    title: String,
    description: String,
    coverUri: String?,
    useLikedArtwork: Boolean,
    songs: List<SongEntity>,
    allSongs: List<SongEntity>,
    isUserPlaylist: Boolean,
    playbackState: PlaybackUiState,
    playlistId: Long?,
    existingSongIds: Set<Long>,
    onBack: () -> Unit,
    onPlayList: (List<SongEntity>, Int, String, Boolean?) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: () -> Unit,
    onAddSong: (Long) -> Unit,
    onRemoveSong: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalSonoraAccent.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddSongsSheet by remember { mutableStateOf(false) }

    if (showRenameDialog) {
        CreateEditPlaylistDialog(
            title = "Edit Playlist",
            initialName = title,
            initialDescription = description,
            confirmLabel = "Save",
            onDismiss = { showRenameDialog = false },
            onConfirm = { n, d ->
                onRename(n, d)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete \"$title\"?") },
            text = { Text("This only removes the playlist. Your audio files stay safely in your library.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddSongsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSongsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Add Songs to $title",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                if (allSongs.isEmpty()) {
                    Text(
                        "Import music first to add songs to this playlist.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(allSongs, key = { "add_${it.id}" }) { song ->
                            val alreadyIn = song.id in existingSongIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (alreadyIn) onRemoveSong(song.id) else onAddSong(song.id)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SongArtwork(
                                    artworkUri = song.artworkUri,
                                    contentDescription = song.title,
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(
                                    imageVector = if (alreadyIn) Icons.Filled.Check else Icons.Filled.Add,
                                    contentDescription = if (alreadyIn) "Added" else "Add",
                                    tint = if (alreadyIn) accent.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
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
            if (isUserPlaylist) {
                Row {
                    IconButton(onClick = { showAddSongsSheet = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "Add songs")
                    }
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Rename playlist")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.error)
                    }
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
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SongArtwork(
                        artworkUri = coverUri,
                        contentDescription = title,
                        shape = RoundedCornerShape(20.dp),
                        fallbackRes = if (useLikedArtwork) R.drawable.img_playlist_liked else R.drawable.img_default_album,
                        modifier = Modifier.size(176.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${songs.size} track${if (songs.size == 1) "" else "s"} • ${FormatUtils.formatTotalDurationHuman(songs.sumOf { it.durationMs })}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.accent,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlayList(songs, 0, title, false) },
                            enabled = songs.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accent.accent),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play All")
                        }
                        OutlinedButton(
                            onClick = { onPlayList(songs, 0, title, true) },
                            enabled = songs.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Filled.Shuffle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle")
                        }
                        if (isUserPlaylist) {
                            OutlinedButton(
                                onClick = { showAddSongsSheet = true },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (songs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isUserPlaylist) "No songs yet. Tap + to add tracks from your library." else "Tap the heart on any song to collect favorites here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(songs, key = { _, s -> "pl_${playlistId ?: -1}_${s.id}" }) { idx, song ->
                    SongRow(
                        song = song,
                        isCurrent = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                        onClick = { onPlayList(songs, idx, title, false) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
