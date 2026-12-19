package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.db.LibrarySortOption
import com.example.data.db.LibraryTabOption
import com.example.data.db.RepeatModeOption
import com.example.ui.theme.AccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_settings",
)

data class SonoraSettings(
    val accentPreset: AccentPreset = AccentPreset.EMERALD,
    val amoledTrueBlack: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val gaplessEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val librarySort: LibrarySortOption = LibrarySortOption.RECENT,
    val libraryTab: LibraryTabOption = LibraryTabOption.SONGS,
    val hasAttemptedInitialScan: Boolean = false,
    val volumeLevel: Float = 1.0f,
)

class SonoraPreferences(private val context: Context) {

    private object Keys {
        val ACCENT = stringPreferencesKey("accent_preset")
        val AMOLED = booleanPreferencesKey("amoled_true_black")
        val CROSSFADE = intPreferencesKey("crossfade_seconds")
        val GAPLESS = booleanPreferencesKey("gapless_enabled")
        val SPEED = floatPreferencesKey("playback_speed")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset_name")
        val EQ_BANDS = stringPreferencesKey("eq_band_levels_mb")
        val BASS_BOOST = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER = intPreferencesKey("virtualizer_strength")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT = stringPreferencesKey("repeat_mode")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POS_MS = longPreferencesKey("last_position_ms")
        val LIB_SORT = stringPreferencesKey("library_sort")
        val LIB_TAB = stringPreferencesKey("library_tab")
        val INITIAL_SCAN = booleanPreferencesKey("has_attempted_initial_scan")
        val VOLUME = floatPreferencesKey("volume_level")
    }

    val settingsFlow: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        val bandsRaw = prefs[Keys.EQ_BANDS]
        val bands = bandsRaw
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0, 0, 0, 0, 0)

        SonoraSettings(
            accentPreset = AccentPreset.fromKey(prefs[Keys.ACCENT]),
            amoledTrueBlack = prefs[Keys.AMOLED] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE] ?: 0).coerceIn(0, 12),
            gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
            playbackSpeed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetName = prefs[Keys.EQ_PRESET] ?: "Flat",
            eqBandLevelsMb = bands,
            bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
            virtualizerStrength = (prefs[Keys.VIRTUALIZER] ?: 0).coerceIn(0, 1000),
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = RepeatModeOption.fromKey(prefs[Keys.REPEAT]),
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
            lastPositionMs = (prefs[Keys.LAST_POS_MS] ?: 0L).coerceAtLeast(0L),
            librarySort = LibrarySortOption.fromKey(prefs[Keys.LIB_SORT]),
            libraryTab = LibraryTabOption.fromKey(prefs[Keys.LIB_TAB]),
            hasAttemptedInitialScan = prefs[Keys.INITIAL_SCAN] ?: false,
            volumeLevel = (prefs[Keys.VOLUME] ?: 1.0f).coerceIn(0f, 1f),
        )
    }

    suspend fun currentSettings(): SonoraSettings = settingsFlow.first()

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.sonoraDataStore.edit { it[Keys.ACCENT] = preset.key }
    }

    suspend fun setAmoledTrueBlack(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.AMOLED] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.sonoraDataStore.edit { it[Keys.CROSSFADE] = seconds.coerceIn(0, 12) }
    }

    suspend fun setGaplessEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.sonoraDataStore.edit { it[Keys.SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setEqualizer(
        enabled: Boolean,
        presetName: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
    ) {
        context.sonoraDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = presetName
            it[Keys.EQ_BANDS] = bandLevelsMb.joinToString(",")
            it[Keys.BASS_BOOST] = bassBoostStrength.coerceIn(0, 1000)
            it[Keys.VIRTUALIZER] = virtualizerStrength.coerceIn(0, 1000)
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.sonoraDataStore.edit { it[Keys.REPEAT] = mode.key }
    }

    suspend fun savePlaybackPosition(songId: Long, positionMs: Long) {
        context.sonoraDataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POS_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun setVolumeLevel(volume: Float) {
        context.sonoraDataStore.edit { it[Keys.VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setLibrarySort(sort: LibrarySortOption) {
        context.sonoraDataStore.edit { it[Keys.LIB_SORT] = sort.key }
    }

    suspend fun setLibraryTab(tab: LibraryTabOption) {
        context.sonoraDataStore.edit { it[Keys.LIB_TAB] = tab.key }
    }

    suspend fun setInitialScanAttempted() {
        context.sonoraDataStore.edit { it[Keys.INITIAL_SCAN] = true }
    }
}
