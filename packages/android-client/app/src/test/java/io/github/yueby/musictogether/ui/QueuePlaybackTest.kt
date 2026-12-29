package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.player.PlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class QueuePlaybackTest {
    private val track = Track("a", "A", emptyList(), "", 180.0, "", "netease", "1", "1")

    @Test
    fun indicatorOnlyReportsPlaybackForMatchingRoomTrack() {
        val playing = PlayerUiState(track = track, playing = true, intendedPlaying = true)
        assertEquals(QueuePlayback.Playing, playing.queuePlayback("a"))
        assertEquals(QueuePlayback.Waiting, playing.queuePlayback("b"))
        assertEquals(QueuePlayback.Waiting, playing.copy(localPlayback = true).queuePlayback("a"))
        assertEquals(QueuePlayback.Waiting, playing.copy(playing = false).queuePlayback("a"))
        assertEquals(QueuePlayback.Paused, playing.copy(playing = false, intendedPlaying = false).queuePlayback("a"))
        assertEquals(QueuePlayback.Error, playing.copy(playing = false, error = "failed").queuePlayback("a"))
    }

    @Test
    fun queueMovePreservesEveryEntryAndHandlesBoundaries() {
        val original = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), original.moveQueueItem(1, 0))
        assertEquals(listOf("a", "c", "b"), original.moveQueueItem(1, 2))
        assertSame(original, original.moveQueueItem(0, -1))
        assertSame(original, original.moveQueueItem(2, 3))
    }

    @Test
    fun queueBarsUseBandsFromTheSpectrumAndStayVisibleAtSilence() {
        val bins = FloatArray(32) { if (it < 8) 255f else 0f }
        assertEquals(1f, queueBarLevel(bins, 0), 0.001f)
        assertEquals(1f, queueBarLevel(bins, 1), 0.001f)
        assertEquals(0.12f, queueBarLevel(bins, 3), 0.001f)
        assertEquals(0.95f, queueBarLevel(floatArrayOf(), 1), 0.001f)
    }
}
