package io.github.yueby.musictogether.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.TrackLikeState
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.model.ConnectionStatus
import io.github.yueby.musictogether.model.LyricLine
import io.github.yueby.musictogether.model.LyricWord
import io.github.yueby.musictogether.model.LyricsState
import io.github.yueby.musictogether.model.PlayState
import io.github.yueby.musictogether.model.PlayerDisplaySettings
import io.github.yueby.musictogether.model.RoomListItem
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.ThemeMode
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.player.PlayerUiState
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import io.github.yueby.musictogether.ui.designsystem.AppScaffold
import io.github.yueby.musictogether.ui.designsystem.AppSectionHeader
import io.github.yueby.musictogether.ui.designsystem.AppTabPage
import io.github.yueby.musictogether.ui.designsystem.LocalAppPageBackground
import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import io.github.yueby.musictogether.ui.designsystem.MusicTogetherTheme
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import io.github.yueby.musictogether.ui.player.ClassicLandscapeStage
import io.github.yueby.musictogether.ui.player.MinimizedPlayerBar
import io.github.yueby.musictogether.ui.player.PlayerBackdrop
import io.github.yueby.musictogether.ui.player.StageControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.blur.layerBackdrop
import java.io.ByteArrayOutputStream

class RoomLayoutTest {
    @get:Rule val rule = createComposeRule()

    private var details by mutableFloatStateOf(1f)
    private var panel by mutableStateOf(false)
    private val track = Track("local", "After the Rain", listOf("Studio North"), "", 240.0, cover(), "netease", "", "", audioQuality = "lossless")
    private val room = RoomState(
        id = "A", name = "夜间电台", creatorId = "", hostId = "", hasPassword = false, permanent = false,
        audioQuality = "lossless", users = emptyList(), queue = List(79) { if (it == 0) track else track.copy(id = "$it", title = "本地曲目 $it") },
        currentTrack = track, playState = PlayState(isPlaying = true), playMode = "sequential",
    )
    private val player = PlayerUiState(track, playing = true, positionSeconds = 90.0, intendedPlaying = true)
    private val lyrics = LyricsState(track.id, List(9) { i ->
        val start = 68_000L + i * 5_000L
        LyricLine(listOf(LyricWord("Layout sample line ${i + 1}", start, start + 5_000)), "译文排版示例 ${i + 1}", startTimeMs = start, endTimeMs = start + 5_000)
    })
    private val controls = StageControls({ true }, { _, _ -> }, {}, {}, {}, {}, {})

    @Test fun expandedAndIdleShareOneStage() {
        rule.mainClock.autoAdvance = false
        landscape(ThemeMode.Dark) { RoomStage(it) }
        rule.mainClock.advanceTimeBy(1200)
        fun stageBounds() = rule.onNodeWithTag("stage").fetchSemanticsNode().boundsInRoot
        val expanded = stageBounds()
        val queue = rule.onNodeWithContentDescription("打开播放队列，共 79 首").assertIsDisplayed()
        val button = queue.fetchSemanticsNode().boundsInRoot
        assertTrue(button.right < expanded.right && button.bottom < expanded.bottom)
        val icon = queue.captureToImage().toPixelMap()
        val badge = buildList {
            for (y in 0 until icon.height / 3) for (x in icon.width / 2 until icon.width) {
                val pixel = icon[x, y]
                if (pixel.red > 0.8f && pixel.green > 0.8f && pixel.blue > 0.8f) add(x to y)
            }
        }
        assertTrue("Missing queue badge", badge.isNotEmpty())
        assertTrue("Clipped queue badge", badge.minOf { it.second } > 0 && badge.maxOf { it.first } < icon.width - 1)
        rule.onNodeWithText(track.title, useUnmergedTree = true).assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.mainClock.advanceTimeBy(50)
            rule.onAllNodes(hasContentDescription(track.title), useUnmergedTree = true)
                .fetchSemanticsNodes().size == 1
        }
        val cover = rule.onNodeWithContentDescription(track.title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = rule.onNodeWithText(track.title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(cover.left, title.left, 1f)
        assertTrue(title.top > cover.bottom)
        val mode = rule.onNodeWithContentDescription("顺序播放").assertIsDisplayed()
        val modeBounds = mode.fetchSemanticsNode().boundsInRoot
        assertTrue(modeBounds.width >= button.width - 1f)
        val pixels = mode.captureToImage().toPixelMap()
        val firstPaint = (0 until pixels.width).first { x ->
            (0 until pixels.height).any { y -> pixels[x, y].green > 0.68f && pixels[x, y].blue > 0.65f }
        }
        assertEquals(cover.left, modeBounds.left + firstPaint, modeBounds.width / 16f)
        val stage = rule.onNodeWithTag("stage").captureToImage().toPixelMap()
        val lines = (stage.height / 8 until stage.height * 3 / 4).filter { y ->
            (stage.width / 2 until stage.width * 4 / 5 step 3).any { x ->
                val color = stage[x, y]
                color.green > 0.80f && color.blue > 0.73f
            }
        }
        assertTrue("Missing active lyric", lines.isNotEmpty())
        val activeY = expanded.top + (lines.first() + lines.last()) / 2f
        assertTrue("Lyric $activeY, cover $cover", kotlin.math.abs(activeY - cover.center.y) < cover.height * 0.10f)
        assertEquals(cover.left - expanded.left, cover.top - expanded.top, 2f)
        assertEquals(cover.left - expanded.left, expanded.bottom - button.bottom, 2f)
        rule.runOnIdle { details = 0.5f }
        rule.mainClock.advanceTimeBy(300)
        val halfway = stageBounds()
        rule.runOnIdle { details = 0f }
        rule.mainClock.advanceTimeBy(300)
        val idle = stageBounds()
        assertTrue(expanded.top > halfway.top && halfway.top > idle.top)
        assertEquals((expanded.top + idle.top) / 2, halfway.top, 1f)
        assertEquals(expanded.bottom, idle.bottom, 0f)
        queue.assertDoesNotExist()
        rule.onNodeWithContentDescription(player.controlDescription).assertIsDisplayed()
        rule.runOnIdle { details = 1f }
        rule.mainClock.advanceTimeBy(300)
        queue.performClick()
        rule.waitUntil(5_000) {
            rule.mainClock.advanceTimeBy(100)
            rule.onAllNodes(hasText("播放队列")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.mainClock.advanceTimeBy(700)
        checkPanel()
    }

    @Test fun darkLobbyQueue() = lobby(ThemeMode.Dark, BottomBarStyle.Floating)
    @Test fun lightLobbyQueue() = lobby(ThemeMode.Light, BottomBarStyle.Glass)

    @Test fun portraitLobbyKeepsNavigationBelowCards() {
        viewport(400, 800, ThemeMode.Dark, BottomBarStyle.Floating) {
            val dock = rememberAppBlurBackdrop(true)
            Box(Modifier.fillMaxSize().then(if (dock == null) Modifier else Modifier.layerBackdrop(dock))) { LobbyCards(1) }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                LobbyBottomNavigation(LobbyTab.Together, {}, blurBackdrop = dock)
            }
        }
        val card = rule.onNodeWithText("hiphop").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val tab = rule.onNodeWithText("我的").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(card.bottom < tab.top)
    }

    private fun lobby(mode: ThemeMode, style: BottomBarStyle) {
        landscape(mode, style) { padding ->
            LobbyTabLayout(padding, true, { backdrop, collapse ->
                MinimizedPlayerBar(track, player, {}, {}, { panel = true }, blurBackdrop = backdrop, lyrics = lyrics, collapse = collapse)
            }) { _, bottom -> LobbyCards(2, bottom) }
        }
        rule.onNodeWithText("hiphop").assertIsDisplayed()
        rule.onNodeWithContentDescription("打开播放列表").performClick()
        checkPanel()
    }

    @Test fun wideChromeFollowsScrollingOnAllTabs() {
        scrollableLobby(withPlayer = true)
        val mini = rule.onNodeWithContentDescription("打开播放列表")
        val play = rule.onNodeWithContentDescription(player.controlDescription)
        for (tab in LobbyTab.entries) {
            val entry = rule.onNodeWithContentDescription(tab.label)
            entry.performClick().assertIsSelected()
            val page = rule.onNodeWithTag(tab.name)
            val bounds = page.fetchSemanticsNode().boundsInRoot
            val expanded = entry.fetchSemanticsNode().boundsInRoot
            val fullEnd = mini.fetchSemanticsNode().boundsInRoot.center.x
            page.performTouchInput { swipeUp() }
            val compact = entry.fetchSemanticsNode().boundsInRoot
            assertTrue("$tab: $compact vs $expanded", compact.width < expanded.width * 0.55f)
            assertEquals(bounds.left, page.fetchSemanticsNode().boundsInRoot.left, 1f)
            assertTrue(mini.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center.x < fullEnd)
            play.assertIsDisplayed()
            rule.onNodeWithContentDescription(track.title, useUnmergedTree = true).assertIsDisplayed()
            page.performTouchInput { swipeDown() }
            assertEquals(expanded.width, entry.fetchSemanticsNode().boundsInRoot.width, 1f)
        }
    }

    @Test fun railDragsBothWaysAndResetsWithoutPlayer() {
        scrollableLobby(withPlayer = false)
        val first = rule.onNodeWithContentDescription("一起听")
        val last = rule.onNodeWithContentDescription("我的")
        val height = first.fetchSemanticsNode().boundsInRoot.height
        val width = first.fetchSemanticsNode().boundsInRoot.width
        val library = rule.onNodeWithContentDescription("媒体库")
        val resting = library.captureToImage().toPixelMap()
        first.performTouchInput { down(center) }
        repeat(8) {
            first.performTouchInput { moveBy(Offset(0f, height / 4f), 20) }
            rule.mainClock.advanceTimeByFrame()
        }
        rule.mainClock.advanceTimeBy(300)
        first.assertIsSelected()
        val moving = library.captureToImage().toPixelMap()
        val x = moving.width * 4 / 5
        val y = moving.height / 2
        assertTrue("Indicator did not reach the third row", moving[x, y] != resting[x, y])
        first.performTouchInput { cancel() }
        first.assertIsSelected()
        assertEquals(resting[x, y], library.captureToImage().toPixelMap()[x, y])
        first.performTouchInput { swipe(center, center + Offset(0f, height * 3), 460) }
        last.assertIsSelected()
        rule.onNodeWithTag(LobbyTab.Me.name).performTouchInput { swipeUp() }
        assertTrue(last.fetchSemanticsNode().boundsInRoot.width < width)
        last.performTouchInput { swipe(center, center - Offset(0f, height * 3), 460) }
        first.assertIsSelected()
        assertEquals(width, first.fetchSemanticsNode().boundsInRoot.width, 1f)
        rule.onNodeWithTag(LobbyTab.Together.name).performTouchInput { swipeUp() }
        first.performTouchInput { down(center); up() }
        assertEquals(width, first.fetchSemanticsNode().boundsInRoot.width, 1f)
    }

    private fun scrollableLobby(withPlayer: Boolean) {
        landscape(ThemeMode.Dark) { padding ->
            LobbyTabLayout(padding, true, if (withPlayer) { backdrop, collapse ->
                MinimizedPlayerBar(track, player, {}, {}, { panel = true }, blurBackdrop = backdrop, lyrics = lyrics, collapse = collapse)
            } else null) { tab, bottom ->
                AppTabPage(tab.label, bottom) { insets ->
                    LazyColumn(Modifier.fillMaxSize().testTag(tab.name), contentPadding = insets) {
                        items(35) { i ->
                            val item = RoomListItem("$i", "${tab.label} · ${i + 1}", i % 2 == 0, false, 2, track.title, "Studio North")
                            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                                PublicRoomRow(item, false, false, true) {}
                            }
                        }
                    }
                }
            }
        }
    }

    private fun landscape(
        mode: ThemeMode,
        style: BottomBarStyle = BottomBarStyle.Floating,
        body: @Composable (PaddingValues) -> Unit,
    ) = viewport(1080, 608, mode, style, body)

    private fun viewport(
        width: Int,
        height: Int,
        mode: ThemeMode,
        style: BottomBarStyle,
        body: @Composable (PaddingValues) -> Unit,
    ) {
        rule.setContent {
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val density = minOf(constraints.maxWidth.toFloat() / width, constraints.maxHeight.toFloat() / height)
                CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
                    Box(Modifier.requiredSize(width.dp, height.dp)) { TestTheme(mode, style, body) }
                }
            }
        }
    }

    @Composable
    private fun TestTheme(mode: ThemeMode, style: BottomBarStyle, body: @Composable (PaddingValues) -> Unit) {
        MusicTogetherTheme(mode, true, false, true, true, style, true, PlayerDisplaySettings()) {
            AppScaffold { padding ->
                val backdrop = rememberAppBlurBackdrop(true)
                Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .background(LocalAppPageBackground.current)) { body(padding) }
                if (panel) CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
                    RoomPanelOverlay(true, { panel = false }, {}, RoomPanel.Queue) {
                        val state = rememberLazyListState()
                        Column(Modifier.fillMaxSize()) {
                            QueuePanelHeader(room, true, state, { panel = false }) {}
                            LazyColumn(state = state) {
                                items(room.queue.size) { index ->
                                    QueueTrackRow(room.queue[index], index == 0, {}, null, null, false, true, true,
                                        onPlay = {}, onPin = {}, onRemove = {}, onDownload = {}, onReselectMetadata = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun RoomStage(padding: PaddingValues) {
        Box(Modifier.fillMaxSize().background(Color(0xFF080A0F))) {
            LandscapeRoomFrame(padding, details, header = {
                RoomHeader(room, landscapeHeaderPadding(padding), false, {}, ConnectionStatus.Connected, 46, {}, {}, {}, {}, {}, {})
            }) {
                BoxWithConstraints(Modifier.fillMaxSize().testTag("stage")) {
                    PlayerBackdrop(track.cover, null, true, false, minOf(maxWidth, maxHeight), Modifier.fillMaxSize())
                    ClassicLandscapeStage(track, room, lyrics, 0, null, null, details, player, controls, {}, { panel = true },
                        { _, _ -> }, TrackLikeState("local", false, false), {}, null, false)
                }
            }
        }
    }

    @Composable
    private fun LobbyCards(columns: Int, bottom: Dp = 100.dp) {
        AppTabPage("一起听", bottom) { padding ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                item {
                    AppSectionHeader("正在收听")
                    NowListeningCard(room) {}
                    AppSectionHeader("本地布局测试")
                }
                val rooms = listOf(
                    RoomListItem("A", "夜间电台", false, false, 2, track.title, "Studio North"),
                    RoomListItem("B", "hiphop", true, false, 0, "清晨的车站", "本地歌手"),
                )
                adaptiveCardRows(rooms, columns, "rooms", { it.id }, equalizeHeight = false) { item ->
                    AppGroupCard(Modifier.fillMaxWidth()) { PublicRoomRow(item, item.id == room.id, false, true) {} }
                }
            }
        }
    }

    private fun checkPanel() {
        rule.onNodeWithText("播放队列").assertIsDisplayed()
        rule.onNodeWithText("本地曲目 1", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("关闭播放队列").performClick()
        if (!rule.mainClock.autoAdvance) rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithText("播放队列").assertDoesNotExist()
    }

    private fun cover(): String {
        val bitmap = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 200f, 360f, 0xffffebbc.toInt(), 0xff91511a.toInt(), Shader.TileMode.CLAMP)
        }
        canvas.drawPaint(paint)
        canvas.drawCircle(200f, 144f, 98f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xfffce6c8.toInt() })
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)
        bitmap.recycle()
        return "data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
    }
}
