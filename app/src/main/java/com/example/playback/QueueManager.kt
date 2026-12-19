package com.example.playback

import com.example.data.db.RepeatModeOption
import kotlin.random.Random

/**
 * Pure, deterministic, history-aware queue & shuffle helper.
 * Ensures shuffle never unnecessarily repeats recently played IDs until the full cycle is played.
 */
class QueueManager(
    private val random: Random = Random.Default,
) {
    private val recentlyPlayedIds = ArrayDeque<Long>()

    fun buildSmartShuffledOrder(
        songIds: List<Long>,
        currentSongId: Long? = null,
        maxHistoryWindow: Int = (songIds.size / 2).coerceAtLeast(1),
    ): List<Long> {
        if (songIds.size <= 1) return songIds.toList()

        val remaining = if (currentSongId != null && currentSongId in songIds) {
            songIds.filterNot { it == currentSongId }
        } else {
            songIds.toList()
        }

        val recentSet = recentlyPlayedIds.toList().takeLast(maxHistoryWindow).toSet()
        val freshPool = remaining.filterNot { it in recentSet }.toMutableList()
        val recentPool = remaining.filter { it in recentSet }.toMutableList()

        freshPool.shuffle(random)
        recentPool.shuffle(random)

        val ordered = mutableListOf<Long>()
        if (currentSongId != null && currentSongId in songIds) {
            ordered.add(currentSongId)
        }
        ordered.addAll(freshPool)
        ordered.addAll(recentPool)
        return ordered
    }

    fun recordPlayed(songId: Long, maxSize: Int = 50) {
        recentlyPlayedIds.remove(songId)
        recentlyPlayedIds.addLast(songId)
        while (recentlyPlayedIds.size > maxSize) {
            recentlyPlayedIds.removeFirst()
        }
    }

    fun recentHistory(): List<Long> = recentlyPlayedIds.toList()

    fun clearHistory() = recentlyPlayedIds.clear()

    fun nextIndex(
        currentIndex: Int,
        queueSize: Int,
        repeatMode: RepeatModeOption,
    ): Int? {
        if (queueSize <= 0) return null
        return when (repeatMode) {
            RepeatModeOption.ONE -> currentIndex.coerceIn(0, queueSize - 1)
            RepeatModeOption.ALL -> (currentIndex + 1) % queueSize
            RepeatModeOption.OFF -> if (currentIndex + 1 < queueSize) currentIndex + 1 else null
        }
    }

    fun previousIndex(
        currentIndex: Int,
        queueSize: Int,
        positionMs: Long,
        repeatMode: RepeatModeOption,
        restartThresholdMs: Long = 3_000L,
    ): Int? {
        if (queueSize <= 0) return null
        if (positionMs > restartThresholdMs) return currentIndex.coerceIn(0, queueSize - 1)
        return when (repeatMode) {
            RepeatModeOption.ONE -> currentIndex.coerceIn(0, queueSize - 1)
            RepeatModeOption.ALL -> if (currentIndex - 1 >= 0) currentIndex - 1 else queueSize - 1
            RepeatModeOption.OFF -> if (currentIndex - 1 >= 0) currentIndex - 1 else 0
        }
    }

    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    fun <T> insertPlayNext(items: List<T>, currentIndex: Int, newItem: T): List<T> {
        if (items.isEmpty()) return listOf(newItem)
        val insertAt = (currentIndex + 1).coerceIn(0, items.size)
        val mutable = items.toMutableList()
        mutable.add(insertAt, newItem)
        return mutable
    }
}
