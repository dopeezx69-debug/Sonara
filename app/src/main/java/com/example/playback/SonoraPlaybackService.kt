package com.example.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.SonoraApplication
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Shared in-process telemetry bridge between SonoraPlaybackService and UI ViewModel
 * for features outside standard Media3 commands (sleep timer, DSP EQ, crossfade, play counts).
 */
object SonoraServiceBridge {
    private val _sleepTimerRemainingMs = MutableStateFlow(0L)
    val sleepTimerRemainingMs: StateFlow<Long> = _sleepTimerRemainingMs.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _eqSupported = MutableStateFlow(false)
    val eqSupported: StateFlow<Boolean> = _eqSupported.asStateFlow()

    private val _eqMinBandMb = MutableStateFlow(-1500)
    val eqMinBandMb: StateFlow<Int> = _eqMinBandMb.asStateFlow()

    private val _eqMaxBandMb = MutableStateFlow(1500)
    val eqMaxBandMb: StateFlow<Int> = _eqMaxBandMb.asStateFlow()

    private val _eqBandLabels = MutableStateFlow(listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"))
    val eqBandLabels: StateFlow<List<String>> = _eqBandLabels.asStateFlow()

    internal fun updateSleepRemaining(ms: Long) {
        _sleepTimerRemainingMs.value = ms.coerceAtLeast(0L)
    }

    internal fun updateEffectsInfo(
        sessionId: Int,
        supported: Boolean,
        minMb: Int,
        maxMb: Int,
        labels: List<String>,
    ) {
        _audioSessionId.value = sessionId
        _eqSupported.value = supported
        _eqMinBandMb.value = minMb
        _eqMaxBandMb.value = maxMb
        _eqBandLabels.value = labels
    }

    @Volatile
    internal var onStartSleepTimer: ((Long) -> Unit)? = null

    @Volatile
    internal var onCancelSleepTimer: (() -> Unit)? = null

    @Volatile
    internal var onApplyEqualizer: ((Boolean, List<Int>, Int, Int) -> Unit)? = null

    @Volatile
    internal var onSetCrossfadeSeconds: ((Int) -> Unit)? = null

    @Volatile
    internal var onSetTargetVolume: ((Float) -> Unit)? = null
}

@OptIn(UnstableApi::class)
class SonoraPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val effectsController = AudioEffectsController()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var sleepTimerJob: Job? = null
    private var monitorJob: Job? = null
    private var sleepEndTimeMs: Long = 0L

    private var targetVolume: Float = 1.0f
    private var crossfadeSeconds: Int = 0
    private var isCrossfading: Boolean = false
    private var lastRecordedPlaySongId: Long = -1L
    private var accumulatedPlayMs: Long = 0L
    private var lastMediaId: String? = null
    private var lastSaveTimestampMs: Long = 0L

    companion object {
        const val CHANNEL_ID = "sonora_playback_channel"
        const val NOTIFICATION_ID = 1001
        const val CMD_SHUFFLE_TOGGLE = "com.example.sonora.CMD_SHUFFLE_TOGGLE"
        const val CMD_REPEAT_CYCLE = "com.example.sonora.CMD_REPEAT_CYCLE"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val app = application as SonoraApplication
        val repo = app.repository

        // Load saved DSP & playback parameters
        serviceScope.launch {
            val saved = repo.preferences.currentSettings()
            targetVolume = saved.volumeLevel
            crossfadeSeconds = saved.crossfadeSeconds
            player.volume = targetVolume
            player.setPlaybackSpeed(saved.playbackSpeed)
            player.repeatMode = when (saved.repeatMode) {
                com.example.data.db.RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
                com.example.data.db.RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
                com.example.data.db.RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            }
            attachAndApplyEffects(
                enabled = saved.eqEnabled,
                bands = saved.eqBandLevelsMb,
                bass = saved.bassBoostStrength,
                virt = saved.virtualizerStrength,
            )
        }

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(SessionCommand(CMD_SHUFFLE_TOGGLE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_REPEAT_CYCLE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .setCallback(callback)
            .build()

        // Configure native MediaStyle notification with Previous, Play/Pause, Next & Artwork
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setNotificationId(NOTIFICATION_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_stat_sonora)
            }
        setMediaNotificationProvider(notificationProvider)

        player.addListener(playerListener)
        bindServiceBridge()
        startMonitorLoop()
    }

    private fun bindServiceBridge() {
        SonoraServiceBridge.onStartSleepTimer = { durationMs ->
            startSleepTimer(durationMs)
        }
        SonoraServiceBridge.onCancelSleepTimer = {
            cancelSleepTimer()
        }
        SonoraServiceBridge.onApplyEqualizer = { enabled, bands, bass, virt ->
            attachAndApplyEffects(enabled, bands, bass, virt)
        }
        SonoraServiceBridge.onSetCrossfadeSeconds = { secs ->
            crossfadeSeconds = secs.coerceIn(0, 12)
        }
        SonoraServiceBridge.onSetTargetVolume = { vol ->
            targetVolume = vol.coerceIn(0f, 1f)
            if (!isCrossfading) {
                player.volume = targetVolume
            }
        }
    }

    private fun attachAndApplyEffects(
        enabled: Boolean,
        bands: List<Int>,
        bass: Int,
        virt: Int,
    ) {
        val sessionId = player.audioSessionId
        if (sessionId > 0) {
            effectsController.attachToSession(sessionId)
            effectsController.applySettings(enabled, bands, bass, virt)
            SonoraServiceBridge.updateEffectsInfo(
                sessionId = sessionId,
                supported = effectsController.isSupported,
                minMb = effectsController.minBandMb,
                maxMb = effectsController.maxBandMb,
                labels = effectsController.bandLabels,
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            val app = application as SonoraApplication
            serviceScope.launch {
                val saved = app.repository.preferences.currentSettings()
                attachAndApplyEffects(
                    enabled = saved.eqEnabled,
                    bands = saved.eqBandLevelsMb,
                    bass = saved.bassBoostStrength,
                    virt = saved.virtualizerStrength,
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            accumulatedPlayMs = 0L
            lastMediaId = mediaItem?.mediaId
            val songId = mediaItem?.mediaId?.toLongOrNull() ?: return
            val app = application as SonoraApplication
            serviceScope.launch {
                app.repository.touchLastPlayed(songId)
                app.repository.preferences.savePlaybackPosition(songId, player.currentPosition)
            }
            if (isCrossfading) {
                serviceScope.launch {
                    fadeVolume(from = 0.05f, to = targetVolume, durationMs = 700L)
                    isCrossfading = false
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                persistCurrentPosition()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Skip unreadable tracks gracefully if more exist
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(250L)
                if (player.isPlaying) {
                    accumulatedPlayMs += 250L
                    val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
                    if (currentId > 0L && accumulatedPlayMs >= 8_000L && lastRecordedPlaySongId != currentId) {
                        lastRecordedPlaySongId = currentId
                        val app = application as SonoraApplication
                        app.repository.recordPlay(currentId)
                    }

                    // Periodic persistence every 5s
                    val now = System.currentTimeMillis()
                    if (currentId > 0L && now - lastSaveTimestampMs >= 5_000L) {
                        lastSaveTimestampMs = now
                        persistCurrentPosition()
                    }

                    // Crossfade check
                    if (crossfadeSeconds > 0 && !isCrossfading &&
                        player.repeatMode != Player.REPEAT_MODE_ONE &&
                        player.hasNextMediaItem()
                    ) {
                        val duration = player.duration
                        val position = player.currentPosition
                        val fadeMs = crossfadeSeconds * 1000L
                        if (duration > fadeMs + 2000L && position >= duration - fadeMs) {
                            isCrossfading = true
                            serviceScope.launch {
                                val remainingFade = (duration - position).coerceIn(400L, fadeMs)
                                fadeVolume(from = targetVolume, to = 0.05f, durationMs = remainingFade)
                                if (player.isPlaying && player.hasNextMediaItem()) {
                                    player.seekToNextMediaItem()
                                    player.prepare()
                                    player.play()
                                } else {
                                    player.volume = targetVolume
                                    isCrossfading = false
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun fadeVolume(from: Float, to: Float, durationMs: Long) {
        val steps = 14
        val stepDelay = (durationMs / steps).coerceAtLeast(25L)
        for (i in 1..steps) {
            val fraction = i.toFloat() / steps
            player.volume = (from + (to - from) * fraction).coerceIn(0f, 1f)
            delay(stepDelay)
        }
    }

    private fun startSleepTimer(durationMs: Long) {
        sleepTimerJob?.cancel()
        if (durationMs <= 0L) {
            cancelSleepTimer()
            return
        }
        sleepEndTimeMs = System.currentTimeMillis() + durationMs
        SonoraServiceBridge.updateSleepRemaining(durationMs)

        sleepTimerJob = serviceScope.launch {
            while (isActive) {
                val remaining = (sleepEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                SonoraServiceBridge.updateSleepRemaining(remaining)
                if (remaining == 0L) {
                    player.pause()
                    player.volume = targetVolume
                    sleepEndTimeMs = 0L
                    break
                } else if (remaining <= 5_000L) {
                    val ratio = remaining / 5_000f
                    player.volume = (targetVolume * ratio).coerceIn(0f, 1f)
                }
                delay(500L)
            }
        }
    }

    private fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepEndTimeMs = 0L
        SonoraServiceBridge.updateSleepRemaining(0L)
        if (!isCrossfading) {
            player.volume = targetVolume
        }
    }

    private fun persistCurrentPosition() {
        val songId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val app = application as SonoraApplication
        serviceScope.launch {
            app.repository.preferences.savePlaybackPosition(songId, pos)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentPosition()
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistCurrentPosition()
        SonoraServiceBridge.onStartSleepTimer = null
        SonoraServiceBridge.onCancelSleepTimer = null
        SonoraServiceBridge.onApplyEqualizer = null
        SonoraServiceBridge.onSetCrossfadeSeconds = null
        SonoraServiceBridge.onSetTargetVolume = null
        monitorJob?.cancel()
        sleepTimerJob?.cancel()
        effectsController.release()
        mediaSession?.run {
            player.removeListener(playerListener)
            player.release()
            release()
            mediaSession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}
