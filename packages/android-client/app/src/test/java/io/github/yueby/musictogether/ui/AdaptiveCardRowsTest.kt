package io.github.yueby.musictogether.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveCardRowsTest {
    @Test
    fun narrowWidth_keepsSingleColumn() {
        assertEquals(1, adaptiveCardColumnCount(360.dp))
        assertEquals(1, adaptiveCardColumnCount(595.dp))
    }

    @Test
    fun sufficientWidth_addsIndependentColumns() {
        assertEquals(2, adaptiveCardColumnCount(596.dp))
        assertEquals(2, adaptiveCardColumnCount(840.dp))
        assertEquals(3, adaptiveCardColumnCount(888.dp))
        assertEquals(4, adaptiveCardColumnCount(1180.dp))
    }

    @Test
    fun customPaddingAndMinWidth_areRespected() {
        assertEquals(
            1,
            adaptiveCardColumnCount(
                availableWidth = 600.dp,
                minCardWidth = 320.dp,
                horizontalPadding = 24.dp,
                spacing = 12.dp,
            ),
        )
        assertEquals(
            2,
            adaptiveCardColumnCount(
                availableWidth = 600.dp,
                minCardWidth = 280.dp,
                horizontalPadding = 24.dp,
                spacing = 0.dp,
            ),
        )
    }

    @Test
    fun nonPositiveWidth_fallsBackToSingleColumn() {
        assertEquals(1, adaptiveCardColumnCount(0.dp))
        assertEquals(1, adaptiveCardColumnCount((-100).dp))
    }

    @Test
    fun roomColumns_portraitAndLargeFontStaySingle() {
        assertEquals(1, roomCardColumnCount(590.dp, 1050.dp, 1f))
        assertEquals(1, roomCardColumnCount(800.dp, 360.dp, 1.6f))
        assertEquals(1, roomCardColumnCount(1200.dp, 700.dp, 1.6f))
    }

    @Test
    fun roomColumns_landscapeWideContentUsesUpToTwoColumns() {
        assertEquals(1, roomCardColumnCount(800.dp, 360.dp, 1f))
        assertEquals(2, roomCardColumnCount(1200.dp, 700.dp, 1f))
    }
}