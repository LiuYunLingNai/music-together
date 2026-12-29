package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadableLayoutTest {
    @Test
    fun readableContentWidth_keepsNarrowUncapped() {
        assertEquals(360.dp, readableContentWidth(360.dp))
        assertEquals(640.dp, readableContentWidth(640.dp))
    }

    @Test
    fun readableContentWidth_capsWideLandscape() {
        assertEquals(640.dp, readableContentWidth(1024.dp))
        assertEquals(640.dp, readableContentWidth(1280.dp))
        assertEquals(600.dp, readableContentWidth(800.dp, maxWidth = 600.dp))
    }

    @Test
    fun readableContentWidth_handlesNonPositiveInputs() {
        assertEquals(0.dp, readableContentWidth(0.dp))
        assertEquals(0.dp, readableContentWidth((-100).dp))
        assertEquals(500.dp, readableContentWidth(500.dp, maxWidth = 0.dp))
    }

    @Test
    fun dialogMaxContentHeight_scalesWithContainerHeight() {
        assertEquals(0.dp, appDialogMaxContentHeight(0.dp))
        assertEquals(0.dp, appDialogMaxContentHeight((-10).dp))
        assertEquals(240.dp, appDialogMaxContentHeight(300.dp))
        assertEquals(640.dp, appDialogMaxContentHeight(800.dp))
        assertTrue(appDialogMaxContentHeight(320.dp) > appDialogMaxContentHeight(240.dp))
    }

    @Test
    fun sheetMaxHeight_scalesWithContainerHeight() {
        assertEquals(0.dp, appSheetMaxHeight(0.dp))
        assertEquals(0.dp, appSheetMaxHeight((-10).dp))
        assertEquals(288.dp, appSheetMaxHeight(360.dp))
        assertEquals(640.dp, appSheetMaxHeight(800.dp))
    }
}
