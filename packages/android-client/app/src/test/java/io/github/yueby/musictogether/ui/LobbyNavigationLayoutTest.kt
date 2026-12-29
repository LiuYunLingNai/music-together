package io.github.yueby.musictogether.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyNavigationLayoutTest {
    @Test
    fun onlyRoomToolsUseSideWindowsWhenContentFits() {
        for (panel in RoomPanel.entries) {
            assertEquals(panel, roomPanelFor(panel.route, 900.dp, 420.dp))
            assertTrue(panel.widthFor(900.dp) in panel.minWidth..panel.maxWidth)
        }
        assertEquals(RoomPanel.Queue, roomPanelFor(AppRoute.Queue, 360.dp, 760.dp))
        assertEquals(null, roomPanelFor(AppRoute.Chat, 360.dp, 760.dp))
        assertEquals(null, roomPanelFor(AppRoute.Search, 600.dp, 340.dp))
        assertEquals(null, roomPanelFor(AppRoute.RoomInfo, 900.dp, 420.dp))
        assertTrue(RoomPanel.Search.widthFor(1120.dp) > RoomPanel.Queue.widthFor(1120.dp))
    }

    @Test
    fun floatingDock_reservesNavigationAccessoryAndGap() {
        assertEquals(100.dp, bottomDockContentHeight(floating = true, hasAccessory = false))
        assertEquals(172.dp, bottomDockContentHeight(floating = true, hasAccessory = true))
        assertEquals(
            96.dp,
            bottomDockContentHeight(
                floating = true,
                hasAccessory = false,
                navigationBarInset = 24.dp,
            ),
        )
    }

    @Test
    fun standardDock_reservesNavigationAccessoryAndGap() {
        assertEquals(80.dp, bottomDockContentHeight(floating = false, hasAccessory = false))
        assertEquals(152.dp, bottomDockContentHeight(floating = false, hasAccessory = true))
        assertEquals(
            104.dp,
            bottomDockContentHeight(
                floating = false,
                hasAccessory = false,
                scaffoldBottomInset = 24.dp,
            ),
        )
    }

    @Test
    fun wideNavigation_usesAvailableWidthAfterHorizontalInsets() {
        assertFalse(isWideLobbyNavigation(totalWidth = 839.dp))
        assertTrue(isWideLobbyNavigation(totalWidth = 840.dp))
        assertTrue(isWideLobbyNavigation(totalWidth = 880.dp, leftInset = 20.dp, rightInset = 20.dp))
        assertFalse(isWideLobbyNavigation(totalWidth = 880.dp, leftInset = 21.dp, rightInset = 20.dp))
        assertFalse(isWideLobbyNavigation(totalWidth = 900.dp, leftInset = 40.dp, rightInset = 24.dp))
    }

    @Test
    fun wideNavigation_contentStartClearsRailPanelAndMatchesRailSafeStart() {
        for (leftInset in listOf(0.dp, 16.dp, 36.dp)) {
            for (railWidth in listOf(144.dp, 160.dp, 176.dp)) {
                val start = wideLobbyContentStartPadding(leftInset, railWidth)
                val railPanelEnd = leftInset + LobbyNavigationDefaults.RailMargin + railWidth
                assertEquals(leftInset + railWidth + 24.dp, start)
                assertTrue(start > railPanelEnd)
            }
        }
    }

    @Test
    fun railExpandedWidth_staysWithinNarrowRangeAndRespectsFontScale() {
        assertEquals(144.dp, lobbyRailExpandedWidth(840.dp, 1f))
        assertEquals(144.dp, lobbyRailExpandedWidth(900.dp, 1f))
        assertEquals(160.dp, lobbyRailExpandedWidth(1200.dp, 1f))
        assertEquals(156.8f, lobbyRailExpandedWidth(840.dp, 1.6f).value, 0.01f)
    }

    @Test
    fun wideContentBottomPadding_avoidsFloatingAccessoryWithoutDoubleCountingInsets() {
        assertEquals(
            24.dp,
            wideContentBottomPadding(
                hasAccessory = false,
                navigationBarInset = 24.dp,
                scaffoldBottomInset = 16.dp,
            ),
        )
        assertEquals(
            16.dp,
            wideContentBottomPadding(
                hasAccessory = false,
                navigationBarInset = 0.dp,
                scaffoldBottomInset = 16.dp,
            ),
        )

        val accessoryBottom = wideAccessoryBottomPadding(
            navigationBarInset = 24.dp,
            scaffoldBottomInset = 16.dp,
        )
        assertEquals(32.dp, accessoryBottom)
        assertEquals(
            accessoryBottom + LobbyNavigationDefaults.AccessoryHeight,
            wideContentBottomPadding(
                hasAccessory = true,
                navigationBarInset = 24.dp,
                scaffoldBottomInset = 16.dp,
            ),
        )
    }
}
