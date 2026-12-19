package com.example

import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun formatDuration_handlesMinutesAndHours() {
        assertEquals("0:00", FormatUtils.formatDuration(-500L))
        assertEquals("3:45", FormatUtils.formatDuration(225_000L))
        assertEquals("1:05:09", FormatUtils.formatDuration(3_909_000L))
    }

    @Test
    fun formatAudioSpec_buildsExpectedLabel() {
        assertEquals("FLAC • 1411 kbps • 44.1 kHz", FormatUtils.formatAudioSpec("flac", 1_411_200, 44_100))
        assertEquals("MP3 • 320 kbps", FormatUtils.formatAudioSpec("MP3", 320_000, 0))
        assertEquals("WAV", FormatUtils.inferExtension("studio_master.wav", null))
        assertEquals("M4A", FormatUtils.inferExtension(null, "audio/mp4"))
    }

    @Test
    fun formatFileSize_formatsHumanReadableUnits() {
        assertEquals("4.5 MB", FormatUtils.formatFileSize((4.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", FormatUtils.formatFileSize((1.25 * 1024 * 1024 * 1024).toLong()))
    }
}
