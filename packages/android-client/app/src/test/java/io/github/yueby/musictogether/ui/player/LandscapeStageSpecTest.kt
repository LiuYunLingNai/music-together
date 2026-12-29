package io.github.yueby.musictogether.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeStageSpecTest {
    @Test
    fun columnsFitSharedAxisAcrossWindowSizes() {
        for ((width, height) in listOf(640 to 360, 800 to 360, 900 to 260, 1024 to 600, 1280 to 800, 1920 to 800)) {
            val spec = landscapeStageSpec(width.dp, height.dp)
            assertTrue(spec.contentWidth <= minOf(width.dp, 1280.dp))
            assertTrue(spec.contentWidth >= 0.dp && spec.leftWidth >= 0.dp && spec.lyricsWidth >= 0.dp)
            assertEquals(spec.contentWidth.value, (spec.leftWidth + spec.columnGap + spec.lyricsWidth).value, 0.01f)
            assertTrue(spec.horizontalInset * 2 + spec.contentWidth <= width.dp + 0.01.dp)
        }
    }

    @Test
    fun landscapeStageBalancesInsetsAndKeepsSpaceForMetadata() {
        for ((width, height) in listOf(1080 to 530, 1024 to 600, 1280 to 740)) {
            val spec = landscapeStageSpec(width.dp, height.dp)
            assertEquals(spec.horizontalInset.value, spec.verticalInset.value, 0.01f)
            assertTrue(spec.moduleGap >= 18.dp)
        }
        assertTrue(landscapeStageSpec(740.dp, 260.dp).verticalInset < 16.dp)
    }

    @Test
    fun leftColumnStaysOnOneAxisAndNeverJumpsWithHeight() {
        val widths = (240..900).map { landscapeStageSpec(1024.dp, it.dp).leftWidth }
        assertTrue(widths.all { it >= 0.dp })
        assertTrue(widths.zipWithNext().all { (before, after) -> after >= before && after - before < 1.dp })
    }

    @Test
    fun resizeThroughZeroKeepsGeometryNonnegative() {
        for (width in 0..1200 step 13) {
            for (height in 0..500 step 37) {
                val spec = landscapeStageSpec(width.dp, height.dp)
                assertTrue(spec.contentWidth >= 0.dp && spec.leftWidth >= 0.dp && spec.lyricsWidth >= 0.dp)
                assertTrue(spec.columnGap >= 0.dp && spec.moduleGap >= 0.dp && spec.verticalInset >= 0.dp)
            }
        }
    }

    @Test
    fun coverAndMetadataShareTheSpaceFreedByTransport() {
        assertEquals(354.dp, landscapeContentWidth(360.dp, 412.dp, 10.dp, 1f, 1f))
        assertEquals(240.dp, landscapeContentWidth(360.dp, 180.dp, 8.dp, 1.6f, 1f))
        assertEquals(172.dp, landscapeContentWidth(172.dp, 160.dp, 6.dp, 1f, 1f))
        assertEquals(0.dp, landscapeContentWidth(0.dp, 0.dp, 6.dp, 1f, 1f))
        for (width in listOf(480, 568, 640, 844)) {
            assertTrue(landscapeStageSpec(width.dp, 320.dp).leftWidth >= 240.dp)
        }
    }

    @Test
    fun coverSeamStaysShortAndSkipsTinyClips() {
        assertEquals(0L, coverSeamDurationMs(-1))
        assertEquals(0L, coverSeamDurationMs(999))
        assertEquals(200L, coverSeamDurationMs(1_000))
        assertEquals(400L, coverSeamDurationMs(9_000))
    }

    @Test
    fun classicCoverRadiusTracksArtworkAndViewportDuringResize() {
        assertEquals(8f, classicCoverRadius(400.dp, 800.dp).value, 0.001f)
        assertEquals(5.6f, classicCoverRadius(72.dp, 800.dp).value, 0.001f)
        assertEquals(2.dp, classicCoverRadius(4.dp, 900.dp))
        assertEquals(0.dp, classicCoverRadius(0.dp, 800.dp))
    }

    @Test
    fun artworkIsSquareAndNonnegative() {
        assertEquals(172.dp, squareCoverSide(320.dp, 172.dp))
        assertEquals(0.dp, squareCoverSide(160.dp, (-1).dp))
    }

    @Test
    fun lyricAnchorStaysInUpperReadingBand() {
        assertNull(landscapeLyricAlign(80f, 20f, 0f))
        assertEquals(0.37f, landscapeLyricAlign(94f, 20f, 200f)!!, 0.001f)
        assertEquals(0.39f, landscapeLyricAlign(120f, 20f, 200f)!!, 0.001f)
        assertEquals(0.35f, landscapeLyricAlign(10f, 20f, 200f)!!, 0.001f)
        assertEquals(0.39f, landscapeLyricAlign(300f, 20f, 200f)!!, 0.001f)
    }
}
