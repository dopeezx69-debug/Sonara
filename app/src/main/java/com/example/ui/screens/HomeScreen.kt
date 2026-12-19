package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.AlbumSummary
import com.example.data.db.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.EmptyLibraryHero
import com.example.ui.components.SongArtwork
import com.example.ui.components.SongRow
import com.example.ui.theme.LocalSonoraAccent
import java.util.Calendar

@Composable
fun HomeScreen(
    allSongs: List<SongEntity>,
    favoriteSongs: List<SongEntity>,
    recentlyPlayed: List<SongEntity>,
    mostPlayed: List<SongEntity>,
    recentlyAdded: List<SongEntity>,
    albums: List<AlbumSummary>,
    playbackState: PlaybackUiState,
    isScanning: Boolean,
    onPlayList: (List<SongEntity>, Int, String, Boolean?) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onSongMoreClick: (SongEntity) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenSettings: () -> Unit,
    onScanDevice: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalSonoraAccent.current
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp),
    ) {
        // Atmospheric Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_soundwave),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accent.glow.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.background,
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(accent.accent),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.brand_wordmark),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    letterSpacing = 3.2.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = Color.White,
                            )
                        }

                        Row {
                            IconButton(
                                onClick = onOpenImport,
                                modifier = Modifier.testTag("home_import_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddCircleOutline,
                                    contentDescription = stringResource(R.string.action_import_files),
                                    tint = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("home_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = stringResource(R.string.action_settings),
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (allSongs.isEmpty()) {
                                "Offline Hi-Fi Audio • Zero Ads"
                            } else {
                                "${allSongs.size} offline track${if (allSongs.size == 1) "" else "s"} ready to play"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (allSongs.isEmpty()) {
            item {
                EmptyLibraryHero(
                    isScanning = isScanning,
                    onScanDevice = onScanDevice,
                    onImportFiles = onImportFiles,
                    onImportFolder = onImportFolder,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else {
            // 2x2 Quick Access Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickAccessTile(
                            title = "Liked Songs",
                            subtitle = "${favoriteSongs.size} tracks",
                            icon = Icons.Filled.Favorite,
                            artworkRes = R.drawable.img_playlist_liked,
                            accentTint = accent.accent,
                            onClick = onOpenLikedSongs,
                            modifier = Modifier.weight(1f),
                        )
                        QuickAccessTile(
                            title = "Shuffle All",
                            subtitle = "${allSongs.size} tracks",
                            icon = Icons.Filled.Shuffle,
                            accentTint = accent.secondary,
                            onClick = { onPlayList(allSongs, 0, "Shuffle All", true) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickAccessTile(
                            title = "Recently Added",
                            subtitle = "${recentlyAdded.size} latest",
                            icon = Icons.Filled.AutoAwesome,
                            accentTint = accent.accent,
                            onClick = {
                                if (recentlyAdded.isNotEmpty()) {
                                    onPlayList(recentlyAdded, 0, "Recently Added", false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        QuickAccessTile(
                            title = "All Music",
                            subtitle = "${albums.size} albums",
                            icon = Icons.Filled.LibraryMusic,
                            accentTint = accent.secondary,
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Recently Played Carousel
            if (recentlyPlayed.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.recently_played_title),
                        icon = Icons.Filled.History,
                        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(recentlyPlayed.take(12), key = { _, s -> "rp_${s.id}" }) { index, song ->
                            FeaturedSquareCard(
                                title = song.title,
                                subtitle = song.artist,
                                artworkUri = song.artworkUri,
                                isPlayingThis = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                                onClick = { onPlayList(recentlyPlayed, index, "Recently Played", false) },
                            )
                        }
                    }
                }
            }

            // Albums Carousel
            if (albums.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Your Albums",
                        modifier = Modifier.padding(top = 26.dp, bottom = 12.dp, start = 16.dp, end = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(albums.take(12), key = { "alb_${it.album}" }) { album ->
                            FeaturedSquareCard(
                                title = album.album,
                                subtitle = "${album.artist} • ${album.songCount}",
                                artworkUri = album.artworkUri,
                                isPlayingThis = false,
                                onClick = { onOpenAlbum(album) },
                            )
                        }
                    }
                }
            }

            // Most Played Chart
            if (mostPlayed.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.most_played_title),
                        icon = Icons.Filled.TrendingUp,
                        actionLabel = "Play All",
                        onAction = { onPlayList(mostPlayed, 0, "Most Played", false) },
                        modifier = Modifier.padding(top = 26.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                    )
                }
                itemsIndexed(mostPlayed.take(6), key = { _, s -> "mp_${s.id}" }) { idx, song ->
                    SongRow(
                        song = song,
                        rankNumber = idx + 1,
                        isCurrent = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                        onClick = { onPlayList(mostPlayed, idx, "Most Played", false) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            // Recently Added Tracks
            if (recentlyAdded.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.recently_added_title),
                        actionLabel = "See Library",
                        onAction = onOpenLibrary,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                    )
                }
                itemsIndexed(recentlyAdded.take(8), key = { _, s -> "ra_${s.id}" }) { idx, song ->
                    SongRow(
                        song = song,
                        isCurrent = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.currentSong?.id == song.id && playbackState.isPlaying,
                        onClick = { onPlayList(recentlyAdded, idx, "Recently Added", false) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAccessTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkRes: Int? = null,
) {
    Row(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                width = 0.6.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (artworkRes != null) {
            Image(
                painter = painterResource(id = artworkRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .background(accentTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FeaturedSquareCard(
    title: String,
    subtitle: String,
    artworkUri: String?,
    isPlayingThis: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalSonoraAccent.current
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box(modifier = Modifier.size(142.dp)) {
            SongArtwork(
                artworkUri = artworkUri,
                contentDescription = title,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isPlayingThis) accent.accent else Color.Black.copy(alpha = 0.68f)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = if (isPlayingThis) Color.Black else Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPlayingThis) accent.accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}
