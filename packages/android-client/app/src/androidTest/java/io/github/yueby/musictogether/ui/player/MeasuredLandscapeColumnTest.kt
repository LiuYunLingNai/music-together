package io.github.yueby.musictogether.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import io.github.yueby.musictogether.model.Track
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MeasuredLandscapeColumnTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun screenshotProportionsKeepAllThreeEdgesAligned() = checkColumn(360, 412, 1f)
    @Test fun regularColumnSharesOneAxis() = checkColumn(360, 640, 1f)
    @Test fun phoneLandscapeSharesOneAxis() = checkColumn(300, 360, 1f)
    @Test fun shortLandscapeSharesOneAxis() = checkColumn(280, 300, 1f)
    @Test fun largeFontSharesOneAxis() = checkColumn(360, 640, 1.6f)

    @Test fun longSongInfoUsesTheMeasuredWidthAtLargeFont() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1.7f)) {
                MiuixTheme {
                    MeasuredLandscapeColumn(
                        gap = 8.dp,
                        modifier = Modifier.size(330.dp, 360.dp),
                        artwork = { Box(Modifier.testTag("cover")) },
                        info = {
                            Box(Modifier.testTag("song-info")) {
                                MobileSongInfo(
                                    track = Track("test", "A long title with several words", listOf("Artist A", "Artist B"),
                                        "", 0.0, "", "local", "", ""),
                                    error = null,
                                    onOpenChat = {},
                                )
                            }
                        },
                    )
                }
            }
        }
        fun bounds(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val cover = bounds("cover")
        val info = bounds("song-info")
        assertTrue("Cover $cover, info $info", cover.width >= 240f && cover.height > 0f)
        assertEquals(cover.left, info.left, 0.5f)
        assertEquals(cover.right, info.right, 0.5f)
        assertTrue(cover.bottom <= info.top)
    }

    private fun checkColumn(width: Int, height: Int, fontScale: Float) {
        val starts = IntArray(2)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                MeasuredLandscapeColumn(
                    gap = 8.dp,
                    modifier = Modifier.size(width.dp, height.dp).testTag("root"),
                    artwork = {
                        DisposableEffect(Unit) { starts[0]++; onDispose {} }
                        Box(Modifier.testTag("art"))
                    },
                    info = {
                        DisposableEffect(Unit) { starts[1]++; onDispose {} }
                        Box(Modifier.height(if (fontScale > 1f) 76.dp else 48.dp).testTag("info"))
                    },
                )
            }
        }
        fun bounds(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val root = bounds("root")
        val art = bounds("art")
        val info = bounds("info")
        assertTrue(starts.all { it == 1 })
        assertTrue(art.height > 0f && art.height <= art.width)
        if (root.height >= 360f) assertEquals(art.width, art.height, 0.5f)
        assertTrue(info.width >= 240f)
        assertEquals(art.left, info.left, 0.5f)
        assertEquals(art.right, info.right, 0.5f)
        assertEquals(root.left, art.left, 0.5f)
        assertTrue(art.bottom <= info.top && info.bottom <= root.bottom)
        for (slot in listOf(art, info)) {
            assertTrue(slot.left >= root.left && slot.top >= root.top)
            assertTrue(slot.right <= root.right && slot.bottom <= root.bottom)
        }
    }

    @Test fun landscapeControls_keepPlayAndExpandRailWhenIdle() {
        var details by mutableFloatStateOf(1f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                Box(Modifier.size(800.dp, 100.dp)) {
                    LandscapeControlRow(
                        details = details,
                        leading = { Box(Modifier.size(96.dp, 48.dp).testTag("mode-prev")) },
                        play = { Box(Modifier.size(48.dp).testTag("play")) },
                        next = { Box(Modifier.size(48.dp).testTag("next")) },
                        progress = {
                            Column {
                                Spacer(Modifier.height(20.dp * details))
                                Box(Modifier.fillMaxWidth().height(48.dp).progressCenterLine().testTag("rail"))
                            }
                        },
                        trailing = { Box(Modifier.size(96.dp, 48.dp).testTag("like-queue")) },
                    )
                }
            }
        }
        fun bounds(tag: String) = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val full = bounds("rail")
        assertEquals(full.center.y, bounds("play").center.y, 0.5f)
        assertTrue(bounds("next").right <= full.left && bounds("like-queue").left >= full.right)
        composeRule.runOnIdle { details = 0.5f }
        val partial = bounds("rail")
        assertEquals(partial.center.y, bounds("play").center.y, 0.5f)
        composeRule.runOnIdle { details = 0f }
        val idle = bounds("rail")
        assertEquals(idle.center.y, bounds("play").center.y, 0.5f)
        assertTrue(idle.width > partial.width && partial.width > full.width)
        assertTrue(bounds("play").right <= idle.left)
        composeRule.onNodeWithTag("play").assertIsDisplayed()
        composeRule.onNodeWithTag("like-queue").assertDoesNotExist()
        composeRule.onNodeWithTag("mode-prev").assertDoesNotExist()
    }
}
