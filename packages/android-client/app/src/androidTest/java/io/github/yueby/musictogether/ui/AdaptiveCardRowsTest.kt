package io.github.yueby.musictogether.ui

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.layout.FirstBaseline
import io.github.yueby.musictogether.model.RoomListItem
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdaptiveCardRowsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun roomCardsShareTitleAndSubtitleBaselines() {
        val rooms = listOf(
            RoomListItem("A", "朋友的小房间", true, false, 2, "一首很长很长的歌名".repeat(4), "歌手"),
            RoomListItem("B", "hiphop", false, false, 0, null, null),
        )
        composeRule.setContent {
            MiuixTheme {
                LazyColumn {
                    adaptiveCardRows(rooms, 2, "public", { it.id }, equalizeHeight = false) { room ->
                        AppGroupCard(Modifier.fillMaxWidth().testTag(room.id)) {
                            PublicRoomRow(room, room.id == "A", false, true) {}
                        }
                    }
                }
            }
        }
        fun baseline(text: String): Float {
            val node = composeRule.onNodeWithText(text, substring = true, useUnmergedTree = true)
            return (node.getUnclippedBoundsInRoot().top + node.getAlignmentLinePosition(FirstBaseline)).value
        }
        assertEquals(baseline("朋友的小房间"), baseline("hiphop"), 0.5f)
        assertEquals(baseline("房间号 A"), baseline("房间号 B"), 0.5f)
        val cards = rooms.map { composeRule.onNodeWithTag(it.id).getUnclippedBoundsInRoot() }
        val lock = composeRule.onNodeWithContentDescription("需要密码", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals((cards[0].top + cards[0].bottom).value / 2f, (lock.top + lock.bottom).value / 2f, 0.5f)
        assertEquals(cards[0].bottom - cards[0].top, cards[1].bottom - cards[1].top)
        cards.forEachIndexed { index, card ->
            val room = rooms[index]
            val title = composeRule.onNodeWithText(room.name, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val summary = composeRule.onNodeWithText("房间号 ${room.id}", substring = true, useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertEquals((title.top - card.top).value, (card.bottom - summary.bottom).value, 5f)
            assertTrue(card.bottom - card.top in 68.dp..82.dp)
        }
    }

    @Test
    fun wideRailCentersFourEntriesInCompactBounds() {
        composeRule.setContent {
            MiuixTheme {
                Box(Modifier.requiredSize(320.dp, 500.dp).testTag("viewport")) {
                    LobbyWideNavigationRail(
                        selectedTab = LobbyTab.Together,
                        onTabSelected = {},
                        backdrop = null,
                        modifier = Modifier.align(Alignment.CenterStart).testTag("rail"),
                    )
                }
            }
        }
        val viewport = composeRule.onNodeWithTag("viewport").getUnclippedBoundsInRoot()
        val rail = composeRule.onNodeWithTag("rail").getUnclippedBoundsInRoot()
        assertTrue(rail.bottom - rail.top < viewport.bottom - viewport.top - 120.dp)
        assertEquals((rail.top - viewport.top).value, (viewport.bottom - rail.bottom).value, 1f)
        val first = composeRule.onNodeWithText("一起听", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val last = composeRule.onNodeWithText("我的", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals((first.top - rail.top).value, (rail.bottom - last.bottom).value, 1f)
    }

    @Test
    fun miuixCardBackgroundFillsRowAndOddItemKeepsColumnWidth() {
        composeRule.setContent {
            MiuixTheme {
                LazyColumn {
                    adaptiveCardRows(
                        items = listOf(1, 2, 3), columns = 2, keyPrefix = "rooms", itemKey = { it },
                    ) { index ->
                        AppGroupCard(Modifier.testTag("room-$index")) {
                            BasicComponent(
                                title = "房间 $index",
                                summary = if (index == 2) "在线成员\n房间信息\n正在播放" else "在线成员",
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }
        fun card(index: Int) = composeRule.onNodeWithTag("room-$index").fetchSemanticsNode().boundsInRoot
        val first = card(1)
        val second = card(2)
        val last = card(3)
        assertEquals(first.bottom, second.bottom, 0.5f)
        assertTrue(first.height > last.height)
        assertEquals(first.width, last.width, 0.5f)
        assertEquals(first.left, last.left, 0.5f)
    }

    @Test
    fun cardsInOneRowHaveEqualHeight() {
        composeRule.setContent {
            LazyColumn {
                adaptiveCardRows(
                    items = listOf(1, 2),
                    columns = 2,
                    keyPrefix = "test",
                    itemKey = { it },
                    horizontalPadding = 0.dp,
                    horizontalSpacing = 12.dp,
                    verticalSpacing = 0.dp,
                ) { item ->
                    Box(
                        Modifier
                            .height(if (item == 1) 64.dp else 120.dp)
                            .testTag("card-$item"),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val first = composeRule.onNodeWithTag("card-1").fetchSemanticsNode().boundsInRoot.height
        val second = composeRule.onNodeWithTag("card-2").fetchSemanticsNode().boundsInRoot.height
        assertEquals(first, second, 0.5f)
    }
}
