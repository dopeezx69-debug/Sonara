package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.RepeatModeOption
import com.example.data.db.SongEntity
import com.example.playback.PlaybackUiState
import com.example.ui.components.SongArtwork
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSonoraAccent
import com.example.util.FormatUtils

@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAddToPlaylist: (SongEntity) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = state.currentSong ?: return
    val accent = LocalSonoraAccent.current

    BackHandler { onDismiss() }

    val artworkScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1.0f else 0.91f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "artwork_scale",
    )

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var sleepMenuExpanded by remember { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val displayPositionMs = if (isScrubbing) scrubPosition.toLong() else state.positionMs
    val safeDurationMs = state.durationMs.coerceAtLeast(1L)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accent.glow.copy(alpha = 0.78f),
                        Color(0xFF0A0D12),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Subtle radial ambient glow behind artwork
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.accent.copy(alpha = if (state.isPlaying) 0.22f else 0.10f),
                            Color.Transparent,
                        ),
                        radius = 900f,
                    )
                ),
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 8.dp),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("now_playing_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PLAYING FROM",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Text(
                            text = state.queueSourceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier.testTag("now_playing_queue_top"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = stringResource(R.string.action_queue),
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isWide) 18.dp else 20.dp))

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 380.dp)
                                .aspectRatio(1f)
                                .scale(artworkScale)
                                .shadow(28.dp, RoundedCornerShape(28.dp), ambientColor = accent.accent, spotColor = accent.accent)
                                .pointerInput(song.id) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragAccum = 0f },
                                        onHorizontalDrag = { _, d -> dragAccum += d },
                                        onDragEnd = {
                                            if (dragAccum < -110f) onSkipNext()
                                            else if (dragAccum > 110f) onSkipPrevious()
                                            dragAccum = 0f
                                        },
                                    )
                                },
                        ) {
                            SongArtwork(
                                artworkUri = song.artworkUri,
                                contentDescription = song.title,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        Column(modifier = Modifier.weight(1.1f)) {
                            NowPlayingControlsColumn(
                                song = song,
                                state = state,
                                displayPositionMs = displayPositionMs,
                                safeDurationMs = safeDurationMs,
                                onScrubChange = {
                                    isScrubbing = true
                                    scrubPosition = it
                                },
                                onScrubFinished = {
                                    isScrubbing = false
                                    onSeekTo(scrubPosition.toLong())
                                },
                                onToggleFavorite = { onToggleFavorite(song) },
                                onToggleShuffle = onToggleShuffle,
                                onSkipPrevious = onSkipPrevious,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onCycleRepeat = onCycleRepeat,
                                onVolumeChange = onVolumeChange,
                                speedMenuExpanded = speedMenuExpanded,
                                onSpeedMenuToggle = { speedMenuExpanded = it },
                                onSpeedChange = onSpeedChange,
                                sleepMenuExpanded = sleepMenuExpanded,
                                onSleepMenuToggle = { sleepMenuExpanded = it },
                                onStartSleepTimer = onStartSleepTimer,
                                onCancelSleepTimer = onCancelSleepTimer,
                                onOpenEqualizer = onOpenEqualizer,
                                onOpenQueue = onOpenQueue,
                                onOpenAddToPlaylist = { onOpenAddToPlaylist(song) },
                            )
                        }
                    }
                } else {
                    // Phone vertical immersive layout
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .aspectRatio(1f)
                            .scale(artworkScale)
                            .shadow(
                                elevation = 26.dp,
                                shape = RoundedCornerShape(28.dp),
                                ambientColor = accent.accent.copy(alpha = 0.65f),
                                spotColor = accent.accent.copy(alpha = 0.65f),
                            )
                            .pointerInput(song.id) {
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onHorizontalDrag = { _, d -> dragAccum += d },
                                    onDragEnd = {
                                        if (dragAccum < -110f) onSkipNext()
                                        else if (dragAccum > 110f) onSkipPrevious()
                                        dragAccum = 0f
                                    },
                                )
                            },
                    ) {
                        SongArtwork(
                            artworkUri = song.artworkUri,
                            contentDescription = song.title,
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    NowPlayingControlsColumn(
                        song = song,
                        state = state,
                        displayPositionMs = displayPositionMs,
                        safeDurationMs = safeDurationMs,
                        onScrubChange = {
                            isScrubbing = true
                            scrubPosition = it
                        },
                        onScrubFinished = {
                            isScrubbing = false
                            onSeekTo(scrubPosition.toLong())
                        },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onToggleShuffle = onToggleShuffle,
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onCycleRepeat = onCycleRepeat,
                        onVolumeChange = onVolumeChange,
                        speedMenuExpanded = speedMenuExpanded,
                        onSpeedMenuToggle = { speedMenuExpanded = it },
                        onSpeedChange = onSpeedChange,
                        sleepMenuExpanded = sleepMenuExpanded,
                        onSleepMenuToggle = { sleepMenuExpanded = it },
                        onStartSleepTimer = onStartSleepTimer,
                        onCancelSleepTimer = onCancelSleepTimer,
                        onOpenEqualizer = onOpenEqualizer,
                        onOpenQueue = onOpenQueue,
                        onOpenAddToPlaylist = { onOpenAddToPlaylist(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingControlsColumn(
    song: SongEntity,
    state: PlaybackUiState,
    displayPositionMs: Long,
    safeDurationMs: Long,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    speedMenuExpanded: Boolean,
    onSpeedMenuToggle: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    sleepMenuExpanded: Boolean,
    onSleepMenuToggle: (Boolean) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
) {
    val accent = LocalSonoraAccent.current

    // Title, Artist, Format Badge, Favorite
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${song.artist} • ${song.album}",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.6.dp, accent.accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = FormatUtils.formatAudioSpec(song.fileExtension, song.bitrateBps, song.sampleRateHz),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.accent,
                )
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("now_playing_favorite"),
        ) {
            Icon(
                imageVector = if (song.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(R.string.action_favorite),
                tint = if (song.isFavorite) accent.accent else Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // Seek Bar
    Slider(
        value = displayPositionMs.toFloat().coerceIn(0f, safeDurationMs.toFloat()),
        onValueChange = onScrubChange,
        onValueChangeFinished = onScrubFinished,
        valueRange = 0f..safeDurationMs.toFloat(),
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = accent.accent,
            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("now_playing_seekbar"),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = FormatUtils.formatDuration(displayPositionMs),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = Color.White.copy(alpha = 0.72f),
        )
        Text(
            text = FormatUtils.formatDuration(state.durationMs),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = Color.White.copy(alpha = 0.72f),
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Transport Controls
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier.testTag("now_playing_shuffle"),
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.action_shuffle),
                tint = if (state.shuffleEnabled) accent.accent else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp),
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(56.dp)
                .testTag("now_playing_previous"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.action_previous),
                tint = Color.White,
                modifier = Modifier.size(38.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .shadow(16.dp, CircleShape, ambientColor = accent.accent, spotColor = accent.accent)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(accent.accent, accent.secondary)))
                .clickable(onClick = onTogglePlayPause)
                .testTag("now_playing_play_pause"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (state.isPlaying) stringResource(R.string.action_pause) else stringResource(R.string.action_play),
                tint = Color(0xFF05130B),
                modifier = Modifier.size(40.dp),
            )
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(56.dp)
                .testTag("now_playing_next"),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.action_next),
                tint = Color.White,
                modifier = Modifier.size(38.dp),
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier.testTag("now_playing_repeat"),
        ) {
            val icon = if (state.repeatMode == RepeatModeOption.ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            }
            Icon(
                imageVector = icon,
                contentDescription = "Repeat: ${state.repeatMode.name}",
                tint = if (state.repeatMode != RepeatModeOption.OFF) accent.accent else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(24.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Volume Control Slider
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeDown,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
        Slider(
            value = state.volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White.copy(alpha = 0.85f),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp),
        )
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Utility Row: EQ, Speed, Sleep Timer, Add to Playlist, Queue
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UtilityIconChip(
            icon = Icons.Filled.Equalizer,
            label = "EQ",
            onClick = onOpenEqualizer,
        )

        Box {
            UtilityIconChip(
                icon = Icons.Filled.Speed,
                label = "${String.format("%.1f", state.playbackSpeed)}x",
                highlighted = state.playbackSpeed != 1.0f,
                onClick = { onSpeedMenuToggle(true) },
            )
            DropdownMenu(
                expanded = speedMenuExpanded,
                onDismissRequest = { onSpeedMenuToggle(false) },
            ) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                    DropdownMenuItem(
                        text = { Text("${sp}x") },
                        onClick = {
                            onSpeedChange(sp)
                            onSpeedMenuToggle(false)
                        },
                    )
                }
            }
        }

        Box {
            val sleepActive = state.sleepTimerRemainingMs > 0L
            UtilityIconChip(
                icon = Icons.Filled.Bedtime,
                label = if (sleepActive) FormatUtils.formatDuration(state.sleepTimerRemainingMs) else "Sleep",
                highlighted = sleepActive,
                onClick = { onSleepMenuToggle(true) },
            )
            DropdownMenu(
                expanded = sleepMenuExpanded,
                onDismissRequest = { onSleepMenuToggle(false) },
            ) {
                listOf(5, 15, 30, 45, 60).forEach { mins ->
                    DropdownMenuItem(
                        text = { Text("$mins minutes") },
                        onClick = {
                            onStartSleepTimer(mins)
                            onSleepMenuToggle(false)
                        },
                    )
                }
                if (sleepActive) {
                    DropdownMenuItem(
                        text = { Text("Turn Off Timer", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            onCancelSleepTimer()
                            onSleepMenuToggle(false)
                        },
                    )
                }
            }
        }

        UtilityIconChip(
            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
            label = "Save",
            onClick = onOpenAddToPlaylist,
        )

        UtilityIconChip(
            icon = Icons.AutoMirrored.Filled.QueueMusic,
            label = "Queue",
            onClick = onOpenQueue,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun UtilityIconChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = LocalSonoraAccent.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlighted) accent.accent else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) accent.accent else Color.White.copy(alpha = 0.72f),
        )
    }
}
