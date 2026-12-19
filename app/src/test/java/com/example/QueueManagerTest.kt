package com.example

import com.example.data.db.RepeatModeOption
import com.example.playback.QueueManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueManagerTest {

    @Test
    fun smartShuffle_keepsCurrentSongFirst_andAvoidsRecentSongsInFront() {
        val manager = QueueManager(Random(42))
        val songs = (1L..10L).toList()

        // Mark 2, 3, 4 as recently played
        manager.recordPlayed(2L)
        manager.recordPlayed(3L)
        manager.recordPlayed(4L)

        val shuffled = manager.buildSmartShuffledOrder(
            songIds = songs,
            currentSongId = 1L,
            maxHistoryWindow = 3,
        )

        assertEquals(10, shuffled.size)
        assertEquals(1L, shuffled.first())
        assertEquals(songs.toSet(), shuffled.toSet())
        // Fresh tracks (5..10) must come before recent tracks (2, 3, 4)
        val tail = shuffled.takeLast(3).toSet()
        assertEquals(setOf(2L, 3L, 4L), tail)
    }

    @Test
    fun nextIndex_respectsRepeatModes() {
        val manager = QueueManager()
        assertEquals(1, manager.nextIndex(0, 3, RepeatModeOption.OFF))
        assertNull(manager.nextIndex(2, 3, RepeatModeOption.OFF))
        assertEquals(0, manager.nextIndex(2, 3, RepeatModeOption.ALL))
        assertEquals(2, manager.nextIndex(2, 3, RepeatModeOption.ONE))
        assertNull(manager.nextIndex(0, 0, RepeatModeOption.ALL))
    }

    @Test
    fun previousIndex_restartsAfterThreshold_andWrapsWhenRepeatAll() {
        val manager = QueueManager()
        assertEquals(2, manager.previousIndex(2, 4, positionMs = 5_000L, repeatMode = RepeatModeOption.OFF))
        assertEquals(1, manager.previousIndex(2, 4, positionMs = 1_000L, repeatMode = RepeatModeOption.OFF))
        assertEquals(0, manager.previousIndex(0, 4, positionMs = 1_000L, repeatMode = RepeatModeOption.OFF))
        assertEquals(3, manager.previousIndex(0, 4, positionMs = 1_000L, repeatMode = RepeatModeOption.ALL))
        assertEquals(1, manager.previousIndex(1, 4, positionMs = 500L, repeatMode = RepeatModeOption.ONE))
    }

    @Test
    fun moveItem_andInsertPlayNext_preserveIntegrity() {
        val manager = QueueManager()
        val list = listOf("A", "B", "C", "D")
        assertEquals(listOf("A", "C", "B", "D"), manager.moveItem(list, 2, 1))
        assertEquals(listOf("A", "B", "X", "C", "D"), manager.insertPlayNext(list, 1, "X"))
        assertEquals(listOf("X"), manager.insertPlayNext(emptyList(), -1, "X"))
    }
}
