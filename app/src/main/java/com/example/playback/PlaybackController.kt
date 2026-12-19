package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.db.RepeatModeOption
import com.example.data.db.SongEntity
import com.example.data.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentSong: SongEntity? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<SongEntity> = emptyList(),
    val currentIndex: Int = -1,
    val queueSourceLabel: String = "SONORA",
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val sleepTimerRemainingMs: Long = 0L,
    val errorMessage: String? = null,
)

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queueManager = QueueManager()

    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private var originalQueue: List<SongEntity> = emptyList()
    private val songsById = mutableMapOf<Long, SongEntity>()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        connectToService()
        observeBridge()
    }

    private fun observeBridge() {
        scope.launch {
            SonoraServiceBridge.sleepTimerRemainingMs.collect { remaining ->
                _state.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
        }
    }

    private fun connectToService() {
        val token = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                try {
                    val mediaController = future.get()
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    _state.update { it.copy(isConnected = true) }
                    restorePersistedStateIfEmpty(mediaController)
                    syncFromPlayer(mediaController)
                    startProgressPoller()
                } catch (e: Exception) {
                    _state.update { it.copy(errorMessage = "Audio engine unavailable: ${e.message}") }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun restorePersistedStateIfEmpty(mc: MediaController) {
        scope.launch {
            val saved = repository.preferences.currentSettings()
            _state.update {
                it.copy(
                    shuffleEnabled = saved.shuffleEnabled,
                    repeatMode = saved.repeatMode,
                    playbackSpeed = saved.playbackSpeed,
                    volume = saved.volumeLevel,
                )
            }

            if (mc.mediaItemCount == 0) {
                val persistedQueue = repository.getPersistedQueueSongs()
                if (persistedQueue.isNotEmpty()) {
                    originalQueue = persistedQueue
                    persistedQueue.forEach { songsById[it.id] = it }
                    val targetIndex = persistedQueue.indexOfFirst { it.id == saved.lastSongId }
                        .takeIf { it >= 0 } ?: 0
                    val targetPos = if (persistedQueue[targetIndex].id == saved.lastSongId) {
                        saved.lastPositionMs
                    } else {
                        0L
                    }
                    mc.setMediaItems(
                        persistedQueue.map { it.toMediaItem() },
                        targetIndex,
                        targetPos,
                    )
                    mc.prepare()
                    mc.playWhenReady = false
                    mc.repeatMode = saved.repeatMode.toMedia3Repeat()
                    mc.setPlaybackSpeed(saved.playbackSpeed)
                    _state.update {
                        it.copy(
                            queue = persistedQueue,
                            currentIndex = targetIndex,
                            currentSong = persistedQueue[targetIndex],
                            positionMs = targetPos,
                            durationMs = persistedQueue[targetIndex].durationMs,
                        )
                    }
                }
            } else {
                syncFromPlayer(mc)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            controller?.let { syncFromPlayer(it) }
        }
    }

    private fun syncFromPlayer(mc: MediaController) {
        val currentQueue = buildList {
            for (i in 0 until mc.mediaItemCount) {
                val item = mc.getMediaItemAt(i)
                val id = item.mediaId.toLongOrNull() ?: continue
                val cached = songsById[id]
                if (cached != null) {
                    add(cached)
                } else {
                    val extras = item.mediaMetadata.extras
                    add(
                        SongEntity(
                            id = id,
                            contentUri = item.localConfiguration?.uri?.toString().orEmpty(),
                            title = item.mediaMetadata.title?.toString().orEmpty().ifEmpty { "Track" },
                            artist = item.mediaMetadata.artist?.toString().orEmpty().ifEmpty { "Unknown Artist" },
                            album = item.mediaMetadata.albumTitle?.toString().orEmpty().ifEmpty { "Unknown Album" },
                            artworkUri = item.mediaMetadata.artworkUri?.toString(),
                            durationMs = extras?.getLong("durationMs") ?: 0L,
                            fileExtension = extras?.getString("ext") ?: "MP3",
                            bitrateBps = extras?.getInt("bitrateBps") ?: 0,
                            sampleRateHz = extras?.getInt("sampleRateHz") ?: 0,
                        )
                    )
                }
            }
        }

        val idx = mc.currentMediaItemIndex.takeIf { it in currentQueue.indices } ?: -1
        val currentSong = if (idx >= 0) currentQueue[idx] else null
        val duration = mc.duration.takeIf { it > 0L } ?: currentSong?.durationMs ?: 0L

        if (currentSong != null) {
            queueManager.recordPlayed(currentSong.id)
        }

        _state.update {
            it.copy(
                currentSong = currentSong,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                queue = currentQueue,
                currentIndex = idx,
                repeatMode = mc.repeatMode.toRepeatOption(),
                playbackSpeed = mc.playbackParameters.speed,
            )
        }
    }

    private fun startProgressPoller() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                delay(300L)
                val mc = controller ?: continue
                if (mc.isPlaying || mc.playbackState == Player.STATE_READY) {
                    val duration = mc.duration.takeIf { it > 0L } ?: _state.value.currentSong?.durationMs ?: 0L
                    _state.update {
                        it.copy(
                            positionMs = mc.currentPosition.coerceAtLeast(0L),
                            durationMs = duration,
                            isPlaying = mc.isPlaying,
                        )
                    }
                }
            }
        }
    }

    fun updateSongCache(songs: List<SongEntity>) {
        songs.forEach { songsById[it.id] = it }
        _state.update { current ->
            val updatedSong = current.currentSong?.let { songsById[it.id] ?: it }
            val updatedQueue = current.queue.map { songsById[it.id] ?: it }
            current.copy(currentSong = updatedSong, queue = updatedQueue)
        }
    }

    fun playSongList(
        songs: List<SongEntity>,
        startIndex: Int = 0,
        sourceLabel: String = "Your Library",
        startShuffled: Boolean? = null,
    ) {
        if (songs.isEmpty()) return
        val mc = controller ?: return
        songs.forEach { songsById[it.id] = it }
        originalQueue = songs.toList()

        val shouldShuffle = startShuffled ?: _state.value.shuffleEnabled
        val targetStartSong = songs[startIndex.coerceIn(0, songs.lastIndex)]

        val playbackQueue = if (shouldShuffle) {
            val shuffledIds = queueManager.buildSmartShuffledOrder(
                songIds = songs.map { it.id },
                currentSongId = if (startShuffled == true) null else targetStartSong.id,
            )
            shuffledIds.mapNotNull { songsById[it] }
        } else {
            songs
        }

        val finalStartIndex = if (shouldShuffle) {
            if (startShuffled == true) 0 else playbackQueue.indexOfFirst { it.id == targetStartSong.id }.coerceAtLeast(0)
        } else {
            startIndex.coerceIn(0, playbackQueue.lastIndex)
        }

        mc.setMediaItems(playbackQueue.map { it.toMediaItem() }, finalStartIndex, 0L)
        mc.prepare()
        mc.play()

        _state.update {
            it.copy(
                queueSourceLabel = sourceLabel,
                shuffleEnabled = shouldShuffle,
                currentSong = playbackQueue[finalStartIndex],
                queue = playbackQueue,
                currentIndex = finalStartIndex,
                errorMessage = null,
            )
        }

        scope.launch {
            repository.preferences.setShuffleEnabled(shouldShuffle)
            repository.saveQueue(playbackQueue.map { it.id })
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_ENDED) {
                mc.seekTo(0, 0L)
            }
            mc.prepare()
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        mc.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
        } else if (_state.value.queue.isNotEmpty() && _state.value.repeatMode == RepeatModeOption.ALL) {
            mc.seekTo(0, 0L)
        } else if (_state.value.queue.isNotEmpty()) {
            mc.seekTo(0, 0L)
            mc.pause()
        }
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
        } else {
            mc.seekTo(0L)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.seekTo(index, 0L)
            mc.prepare()
            mc.play()
        }
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        val newShuffle = !_state.value.shuffleEnabled
        val currentQueue = _state.value.queue
        val currentSong = _state.value.currentSong

        if (currentQueue.size > 1 && currentSong != null) {
            val currentIdx = mc.currentMediaItemIndex
            val reordered = if (newShuffle) {
                val ids = queueManager.buildSmartShuffledOrder(
                    songIds = currentQueue.map { it.id },
                    currentSongId = currentSong.id,
                )
                ids.mapNotNull { songsById[it] }
            } else {
                val base = originalQueue.ifEmpty { currentQueue }
                val baseIds = base.map { it.id }.toSet()
                val extras = currentQueue.filterNot { it.id in baseIds }
                base + extras
            }

            // Seamlessly rebuild around current item without interrupting playback
            val newCurrentIdx = reordered.indexOfFirst { it.id == currentSong.id }.coerceAtLeast(0)
            val before = reordered.subList(0, newCurrentIdx).map { it.toMediaItem() }
            val after = reordered.subList(newCurrentIdx + 1, reordered.size).map { it.toMediaItem() }

            if (currentIdx + 1 < mc.mediaItemCount) {
                mc.removeMediaItems(currentIdx + 1, mc.mediaItemCount)
            }
            if (currentIdx > 0) {
                mc.removeMediaItems(0, currentIdx)
            }
            if (before.isNotEmpty()) {
                mc.addMediaItems(0, before)
            }
            if (after.isNotEmpty()) {
                mc.addMediaItems(after)
            }

            scope.launch {
                repository.saveQueue(reordered.map { it.id })
            }
        }

        _state.update { it.copy(shuffleEnabled = newShuffle) }
        scope.launch { repository.preferences.setShuffleEnabled(newShuffle) }
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        val next = _state.value.repeatMode.next()
        mc.repeatMode = next.toMedia3Repeat()
        _state.update { it.copy(repeatMode = next) }
        scope.launch { repository.preferences.setRepeatMode(next) }
    }

    private fun readQueueIds(mc: MediaController): List<Long> = buildList {
        for (i in 0 until mc.mediaItemCount) {
            mc.getMediaItemAt(i).mediaId.toLongOrNull()?.let { add(it) }
        }
    }

    fun playNext(song: SongEntity) {
        val mc = controller ?: return
        songsById[song.id] = song
        if (mc.mediaItemCount == 0) {
            playSongList(listOf(song), 0, "Play Next")
            return
        }
        val insertIdx = (mc.currentMediaItemIndex + 1).coerceIn(0, mc.mediaItemCount)
        mc.addMediaItem(insertIdx, song.toMediaItem())
        val updatedIds = readQueueIds(mc)
        scope.launch {
            repository.saveQueue(updatedIds)
        }
    }

    fun addToQueue(song: SongEntity) {
        val mc = controller ?: return
        songsById[song.id] = song
        if (mc.mediaItemCount == 0) {
            playSongList(listOf(song), 0, "Play Queue")
            return
        }
        mc.addMediaItem(song.toMediaItem())
        val updatedIds = readQueueIds(mc)
        scope.launch {
            repository.saveQueue(updatedIds)
        }
    }

    fun removeFromQueue(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.removeMediaItem(index)
            val updatedIds = readQueueIds(mc)
            scope.launch {
                repository.saveQueue(updatedIds)
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        if (fromIndex in 0 until mc.mediaItemCount && toIndex in 0 until mc.mediaItemCount && fromIndex != toIndex) {
            mc.moveMediaItem(fromIndex, toIndex)
            val updatedIds = readQueueIds(mc)
            scope.launch {
                repository.saveQueue(updatedIds)
            }
        }
    }

    fun clearQueue() {
        val mc = controller ?: return
        mc.clearMediaItems()
        originalQueue = emptyList()
        _state.update {
            it.copy(
                currentSong = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                queue = emptyList(),
                currentIndex = -1,
            )
        }
        scope.launch { repository.saveQueue(emptyList()) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { repository.preferences.setPlaybackSpeed(clamped) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        SonoraServiceBridge.onSetTargetVolume?.invoke(clamped)
        controller?.volume = clamped
        _state.update { it.copy(volume = clamped) }
        scope.launch { repository.preferences.setVolumeLevel(clamped) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        SonoraServiceBridge.onSetCrossfadeSeconds?.invoke(clamped)
        scope.launch { repository.preferences.setCrossfadeSeconds(clamped) }
    }

    fun applyEqualizer(
        enabled: Boolean,
        presetName: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
    ) {
        SonoraServiceBridge.onApplyEqualizer?.invoke(enabled, bandLevelsMb, bassBoostStrength, virtualizerStrength)
        scope.launch {
            repository.preferences.setEqualizer(
                enabled = enabled,
                presetName = presetName,
                bandLevelsMb = bandLevelsMb,
                bassBoostStrength = bassBoostStrength,
                virtualizerStrength = virtualizerStrength,
            )
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        val ms = minutes * 60_000L
        SonoraServiceBridge.onStartSleepTimer?.invoke(ms)
    }

    fun cancelSleepTimer() {
        SonoraServiceBridge.onCancelSleepTimer?.invoke()
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        progressJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
        scope.coroutineContext[Job]?.cancel()
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("durationMs", durationMs)
            putString("ext", fileExtension)
            putInt("bitrateBps", bitrateBps)
            putInt("sampleRateHz", sampleRateHz)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun RepeatModeOption.toMedia3Repeat(): Int = when (this) {
        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
    }

    private fun Int.toRepeatOption(): RepeatModeOption = when (this) {
        Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
        Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
        else -> RepeatModeOption.OFF
    }
}
