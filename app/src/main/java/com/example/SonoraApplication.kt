package com.example

import android.app.Application
import com.example.data.db.SonoraDatabase
import com.example.data.prefs.SonoraPreferences
import com.example.data.repository.MusicRepository
import com.example.data.scanner.LocalMusicScanner
import com.example.playback.PlaybackController

class SonoraApplication : Application() {

    val database: SonoraDatabase by lazy { SonoraDatabase.getInstance(this) }
    val preferences: SonoraPreferences by lazy { SonoraPreferences(this) }
    val scanner: LocalMusicScanner by lazy { LocalMusicScanner(this) }
    val repository: MusicRepository by lazy {
        MusicRepository(
            dao = database.sonoraDao(),
            preferences = preferences,
            scanner = scanner,
        )
    }
    val playbackController: PlaybackController by lazy {
        PlaybackController(
            context = applicationContext,
            repository = repository,
        )
    }
}
