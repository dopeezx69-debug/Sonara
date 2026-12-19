package com.example.util

import java.util.Locale

object FormatUtils {

    fun formatDuration(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatTotalDurationHuman(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            totalMinutes > 0L -> "${totalMinutes} min"
            else -> "< 1 min"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun formatAudioSpec(ext: String, bitrateBps: Int, sampleRateHz: Int): String {
        val parts = mutableListOf<String>()
        if (ext.isNotBlank()) parts.add(ext.uppercase(Locale.US))
        if (bitrateBps > 0) parts.add("${bitrateBps / 1000} kbps")
        if (sampleRateHz > 0) {
            val khz = sampleRateHz / 1000.0
            val formatted = if (khz % 1.0 == 0.0) {
                "${khz.toInt()} kHz"
            } else {
                String.format(Locale.US, "%.1f kHz", khz)
            }
            parts.add(formatted)
        }
        return parts.joinToString(" • ").ifEmpty { "LOCAL AUDIO" }
    }

    fun inferExtension(displayName: String?, mimeType: String?): String {
        val extFromName = displayName
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.uppercase(Locale.US)
            ?.takeIf { it in SUPPORTED_EXTENSIONS }
        if (extFromName != null) return extFromName

        return when (mimeType?.lowercase(Locale.US)) {
            "audio/mpeg", "audio/mp3" -> "MP3"
            "audio/flac", "audio/x-flac" -> "FLAC"
            "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
            "audio/aac", "audio/x-aac" -> "AAC"
            "audio/mp4", "audio/m4a", "audio/x-m4a" -> "M4A"
            "audio/ogg", "audio/opus", "application/ogg" -> "OGG"
            else -> "AUDIO"
        }
    }

    val SUPPORTED_EXTENSIONS = setOf("MP3", "WAV", "FLAC", "AAC", "M4A", "OGG", "OPUS")

    val SUPPORTED_MIME_TYPES = arrayOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/flac",
        "audio/x-flac",
        "audio/aac",
        "audio/x-aac",
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/ogg",
        "audio/opus",
        "audio/*",
    )
}
