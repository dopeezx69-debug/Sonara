package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer

data class EqualizerPresetSpec(
    val name: String,
    val bandsMb: List<Int>,
    val bassBoost: Int,
    val virtualizer: Int,
)

data class EqualizerState(
    val isSupported: Boolean = false,
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bandLabels: List<String> = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz"),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
)

object SonoraEqPresets {
    val ALL: List<EqualizerPresetSpec> = listOf(
        EqualizerPresetSpec("Flat", listOf(0, 0, 0, 0, 0), 0, 0),
        EqualizerPresetSpec("Bass Boost", listOf(750, 450, 0, -100, 100), 650, 200),
        EqualizerPresetSpec("Treble Boost", listOf(-100, 0, 150, 550, 850), 100, 300),
        EqualizerPresetSpec("Vocal", listOf(-250, 150, 600, 400, -100), 0, 150),
        EqualizerPresetSpec("Electronic", listOf(650, 300, -150, 350, 600), 550, 450),
        EqualizerPresetSpec("Rock", listOf(550, 250, -200, 350, 650), 400, 250),
        EqualizerPresetSpec("Acoustic", listOf(300, 200, 150, 300, 250), 200, 200),
        EqualizerPresetSpec("Late Night", listOf(400, 150, 0, -250, -400), 350, 100),
    )
}

/**
 * Safely manages Android AudioEffect Equalizer, BassBoost, and Virtualizer on ExoPlayer's session ID.
 * Gracefully degrades on virtualized emulators or devices lacking hardware audio effects.
 */
class AudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = 0

    var isSupported: Boolean = false
        private set
    var minBandMb: Int = -1500
        private set
    var maxBandMb: Int = 1500
        private set
    var bandLabels: List<String> = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
        private set

    fun attachToSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        release()
        currentSessionId = sessionId

        try {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            if (range != null && range.size >= 2) {
                minBandMb = range[0].toInt()
                maxBandMb = range[1].toInt()
            }
            val count = eq.numberOfBands.toInt().coerceAtLeast(0)
            if (count > 0) {
                bandLabels = (0 until minOf(count, 5)).map { idx ->
                    val hz = eq.getCenterFreq(idx.toShort()) / 1000
                    if (hz >= 1000) {
                        val khz = hz / 1000f
                        if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
                    } else {
                        "$hz Hz"
                    }
                }
            }
            equalizer = eq
            isSupported = true
        } catch (_: Exception) {
            equalizer = null
            isSupported = false
        }

        try {
            bassBoost = BassBoost(0, sessionId)
        } catch (_: Exception) {
            bassBoost = null
        }

        try {
            @Suppress("DEPRECATION")
            virtualizer = Virtualizer(0, sessionId)
        } catch (_: Exception) {
            virtualizer = null
        }
    }

    fun applySettings(
        enabled: Boolean,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
    ) {
        try {
            equalizer?.let { eq ->
                eq.enabled = enabled
                val count = minOf(eq.numberOfBands.toInt(), bandLevelsMb.size)
                for (i in 0 until count) {
                    val clamped = bandLevelsMb[i].coerceIn(minBandMb, maxBandMb).toShort()
                    eq.setBandLevel(i.toShort(), clamped)
                }
            }
        } catch (_: Exception) {
        }

        try {
            bassBoost?.let { bb ->
                bb.enabled = enabled && bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Exception) {
        }

        try {
            @Suppress("DEPRECATION")
            virtualizer?.let { vz ->
                vz.enabled = enabled && virtualizerStrength > 0
                if (vz.strengthSupported) {
                    vz.setStrength(virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        try {
            virtualizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}
