package io.github.yueby.musictogether.lyrics

import io.github.yueby.musictogether.model.LyricLine
import io.github.yueby.musictogether.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricOverlayMergerTest {
    @Test
    fun overlaysWordTimingAndTranslationWhenOffsetMatches() {
        val primary = listOf(
            LyricLine(
                words = listOf(LyricWord("你好，世界！", 1_000, 4_000)),
                startTimeMs = 1_000,
                endTimeMs = 4_000,
            ),
            LyricLine(
                words = listOf(LyricWord("晚安月亮", 5_000, 8_000)),
                startTimeMs = 5_000,
                endTimeMs = 8_000,
            ),
        )
        val donor = listOf(
            LyricLine(
                words = listOf(
                    LyricWord("你好，", 1_500, 2_800),
                    LyricWord("世界！", 2_800, 4_500),
                ),
                translatedLyric = "Hello world",
                startTimeMs = 1_500,
                endTimeMs = 4_500,
            ),
            LyricLine(
                words = listOf(LyricWord("晚安月亮", 5_500, 8_500)),
                translatedLyric = "Goodnight moon",
                romanLyric = "wan an yue liang",
                startTimeMs = 5_500,
                endTimeMs = 8_500,
            ),
        )

        val match = LyricOverlayMerger.evaluateMatch(primary, donor)
        assertTrue(match.accepted)
        assertEquals(500L, match.medianOffsetMs)

        val merged = LyricOverlayMerger.overlay(primary, donor)
        assertEquals("你好，世界！", merged[0].text)
        assertEquals(1_000L, merged[0].startTimeMs)
        assertEquals("Hello world", merged[0].translatedLyric)
        assertEquals(2, merged[0].words.size)
        assertEquals(1_000L, merged[0].words[0].startTimeMs)
        assertEquals(4_000L, merged[0].words[1].endTimeMs)
        assertEquals("wan an yue liang", merged[1].romanLyric)
    }

    @Test
    fun rejectsUnrelatedDonorLyrics() {
        val primary = listOf(
            LyricLine(words = listOf(LyricWord("第一句歌词", 1_000, 4_000)), startTimeMs = 1_000, endTimeMs = 4_000),
            LyricLine(words = listOf(LyricWord("第二句歌词", 5_000, 8_000)), startTimeMs = 5_000, endTimeMs = 8_000),
        )
        val donor = listOf(
            LyricLine(
                words = listOf(LyricWord("完全不同的歌", 1_000, 4_000)),
                translatedLyric = "Different song",
                startTimeMs = 1_000,
                endTimeMs = 4_000,
            ),
        )

        val match = LyricOverlayMerger.evaluateMatch(primary, donor)
        assertFalse(match.accepted)
        assertEquals(primary, LyricOverlayMerger.overlay(primary, donor))
    }

    @Test
    fun rejectsLargeGlobalOffset() {
        val primary = listOf(
            LyricLine(words = listOf(LyricWord("同一首歌", 1_000, 4_000)), startTimeMs = 1_000, endTimeMs = 4_000),
        )
        val donor = listOf(
            LyricLine(
                words = listOf(LyricWord("同一首歌", 9_000, 12_000)),
                translatedLyric = "Same song",
                startTimeMs = 9_000,
                endTimeMs = 12_000,
            ),
        )

        assertFalse(LyricOverlayMerger.evaluateMatch(primary, donor).accepted)
    }
}
