package io.github.yueby.musictogether.lyrics

import io.github.yueby.musictogether.model.LyricLine
import io.github.yueby.musictogether.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricPhraseTokenizerTest {
    @Test
    fun usesExplicitWordTimingsWhenAvailable() {
        val line = LyricLine(
            words = listOf(
                LyricWord("Hello", 0, 900),
                LyricWord("World", 900, 2_000),
            ),
            startTimeMs = 0,
            endTimeMs = 2_000,
        )
        assertEquals("Hello", LyricPhraseTokenizer.activePhraseAt(line, 400))
        assertEquals("World", LyricPhraseTokenizer.activePhraseAt(line, 1_200))
    }

    @Test
    fun interpolatesPlainLineIntoWordSlices() {
        val line = LyricLine(
            words = listOf(LyricWord("Music together tonight", 1_000, 5_000)),
            startTimeMs = 1_000,
            endTimeMs = 5_000,
        )
        val slices = LyricPhraseTokenizer.tokenize(line)
        assertTrue(slices.size >= 3)
        assertEquals(1_000L, slices.first().startTimeMs)
        assertEquals(5_000L, slices.last().endTimeMs)
        assertEquals("Music", LyricPhraseTokenizer.activePhraseAt(line, 1_100))
    }
}
