package io.github.yueby.musictogether.ui

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.test.assertHasClickAction
import io.github.yueby.musictogether.ui.designsystem.AppTextAction
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.ui.designsystem.AppListPage
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppChip
import io.github.yueby.musictogether.ui.designsystem.AppListItem
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalPageGlassEnabled
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.github.yueby.musictogether.ui.designsystem.AppDropdownPreference
import io.github.yueby.musictogether.ui.designsystem.AppScaffold

class PopupCompatibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anchorMenu_withoutBackdrop_keepsDisabledAndDestructiveActions() {
        var open by mutableStateOf(false)
        var selected = ""
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    AppAnchorMenu(
                        expanded = open,
                        onExpandedChange = { open = it },
                        icon = Lucide.Plus,
                        contentDescription = "打开操作",
                    ) {
                        add(AppMenuItem("不可用", Lucide.Plus, enabled = false) { selected = "disabled" })
                        add(AppMenuItem("删除", Lucide.Plus, destructive = true) { selected = "delete" })
                    }
                }
            }
        }
        composeRule.onNodeWithContentDescription("打开操作").performClick()
        composeRule.onNodeWithText("不可用")
            .assertIsNotEnabled()
            .performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals("", selected)
            assertEquals(true, open)
        }
        composeRule.onNodeWithText("删除").performClick()
        composeRule.runOnIdle {
            assertEquals("delete", selected)
            assertEquals(false, open)
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun anchorMenu_withBackdrop_usesFullPageGlassHost() = checkGlassMenu(dismissWithBack = false)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun anchorMenu_backDismissesOnlyTheMenu() = checkGlassMenu(dismissWithBack = true)

    @Test
    fun anchorSubmenu_withoutGlass_exposesActionsDirectly() = checkShareSubmenu(glass = false)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun anchorSubmenu_withGlass_backClosesOneLevelAtATime() = checkShareSubmenu(glass = true)

    private fun checkShareSubmenu(glass: Boolean) {
        var open by mutableStateOf(false)
        var copies = 0
        var pageBacks = 0
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    androidx.activity.compose.BackHandler { pageBacks++ }
                    val backdrop = if (glass) rememberLayerBackdrop(backgroundColor = androidx.compose.ui.graphics.Color.White) else null
                    Box(Modifier.fillMaxSize()) {
                        if (backdrop != null) Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                        CompositionLocalProvider(LocalPageGlassEnabled provides glass, LocalPageBackdrop provides backdrop) {
                            AppAnchorMenu(open, { open = it }, Lucide.Plus, "房间操作") {
                                add(AppMenuItem("分享房间", Lucide.Plus, submenu = listOf(
                                    AppMenuItem("分享卡片", Lucide.Plus) {},
                                    AppMenuItem("复制房间链接", Lucide.Plus) { copies++ },
                                )))
                                add(AppMenuItem("播放队列", Lucide.Plus) {})
                            }
                        }
                    }
                }
            }
        }
        val anchor = composeRule.onNodeWithContentDescription("房间操作")
        val share = composeRule.onNodeWithText("分享房间")
        val copy = composeRule.onNodeWithText("复制房间链接")
        anchor.performClick()
        if (glass) {
            copy.assertDoesNotExist()
            share.performClick()
            copy.assertExists()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            copy.assertDoesNotExist()
            share.assertExists()
            composeRule.runOnIdle { assertEquals(true, open) }
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            share.assertDoesNotExist()
            composeRule.runOnIdle {
                assertEquals(false, open)
                assertEquals(0, pageBacks)
                assertEquals(0, copies)
            }
            anchor.performClick()
            share.performClick()
        } else {
            share.assertDoesNotExist()
            composeRule.onNodeWithText("分享卡片").assertExists()
        }
        copy.performClick()
        composeRule.runOnIdle {
            assertEquals(false, open)
            assertEquals(1, copies)
            assertEquals(0, pageBacks)
        }
    }

    private fun checkGlassMenu(dismissWithBack: Boolean) {
        var pageBackCount = 0
        var open by mutableStateOf(false)
        var itemsBuilt = false
        var selections = 0
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    androidx.activity.compose.BackHandler { pageBackCount++ }
                    val backdrop = rememberLayerBackdrop(backgroundColor = androidx.compose.ui.graphics.Color.White)
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                        CompositionLocalProvider(LocalPageGlassEnabled provides true, LocalPageBackdrop provides backdrop) {
                            AppAnchorMenu(
                                expanded = open,
                                onExpandedChange = { open = it },
                                icon = Lucide.Plus,
                                contentDescription = "玻璃操作",
                            ) {
                                itemsBuilt = true
                                add(AppMenuItem("执行操作", Lucide.Plus) { selections++ })
                            }
                        }
                    }
                }
            }
        }
        composeRule.runOnIdle { assertEquals(false, itemsBuilt) }
        repeat(2) { index ->
            composeRule.onNodeWithContentDescription("玻璃操作").performClick()
            val action = composeRule.onNodeWithText("执行操作").assertExists()
            if (dismissWithBack) {
                InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            } else {
                action.performClick()
            }
            action.assertDoesNotExist()
            composeRule.onNodeWithContentDescription("玻璃操作").assertExists()
            composeRule.runOnIdle {
                assertEquals(0, pageBackCount)
                assertEquals(if (dismissWithBack) 0 else index + 1, selections)
                assertEquals(false, open)
            }
        }
        if (dismissWithBack) {
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            composeRule.runOnIdle { assertEquals(1, pageBackCount) }
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun listPage_restoredMidList_keepsRowsBelowGlassTitle() {
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    CompositionLocalProvider(LocalPageGlassEnabled provides true) {
                        val listState = rememberLazyListState(initialFirstVisibleItemIndex = 8)
                        AppListPage(
                            title = "播放队列",
                            subtitle = "20 首歌曲",
                            onBack = {},
                            listState = listState,
                        ) { padding ->
                            LazyColumn(state = listState, contentPadding = padding) {
                                items(20) { index ->
                                    Box(Modifier.height(56.dp).padding(horizontal = 16.dp)) {
                                        MiuixText("队列第 $index 行")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // MIUIX composes both the expanded and collapsed subtitles.
        val subtitleBottom = composeRule.onAllNodesWithText("20 首歌曲")
            .fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        val row = composeRule.onNodeWithText("队列第 8 行").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Row top ${row.top} should be below subtitle bottom $subtitleBottom",
            row.top >= subtitleBottom,
        )
    }

    @Test
    fun queueOverlay_backDismissesOnlyTheQueue() {
        var open by mutableStateOf(true)
        var mounted by mutableStateOf(true)
        var pageBacks = 0
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    androidx.activity.compose.BackHandler { pageBacks++ }
                    if (mounted) Box(Modifier.requiredSize(360.dp, 640.dp)) {
                        RoomPanelOverlay(open, { open = false }, { mounted = false }, RoomPanel.Queue) {
                            AppTextAction(onClick = { open = false }) { MiuixText("关闭队列测试") }
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText("关闭队列测试").assertIsDisplayed().assertHasClickAction()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        composeRule.waitUntil(4_000) { !mounted }
        composeRule.onNodeWithText("关闭队列测试").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(0, pageBacks) }
    }

    @Test
    fun sideQueue_tapsStayInsideAndOutsideDismisses() {
        var open by mutableStateOf(true)
        var mounted by mutableStateOf(true)
        var taps = 0
        composeRule.setContent {
            MiuixTheme {
                Box(Modifier.requiredSize(800.dp, 360.dp)) {
                    if (mounted) RoomPanelOverlay(open, { open = false }, { mounted = false }, RoomPanel.Queue) {
                        Box(Modifier.fillMaxSize().testTag("queue-card")) {
                            AppTextAction(onClick = { taps++ }) { MiuixText("队列操作") }
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText("队列操作").performClick()
        composeRule.onNodeWithTag("queue-card").performTouchInput { click(center) }
        composeRule.runOnIdle {
            assertEquals(1, taps)
            assertEquals(true, open)
        }
        composeRule.onNode(isDialog()).performTouchInput { click(Offset(4.dp.toPx(), center.y)) }
        composeRule.waitUntil(4_000) { !mounted }
        composeRule.onNodeWithTag("queue-card").assertDoesNotExist()
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun glassSidePanels_keepContentAndCloseIndependently() {
        var panel by mutableStateOf<RoomPanel?>(null)
        var open by mutableStateOf(false)
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    val backdrop = rememberLayerBackdrop(backgroundColor = androidx.compose.ui.graphics.Color.White)
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) { MiuixText("舞台背景") }
                    Box(Modifier.requiredSize(840.dp, 400.dp)) {
                        CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
                            panel?.let { current ->
                                RoomPanelOverlay(open, { open = false }, { panel = null }, current) {
                                    AppTextAction(onClick = { open = false }) { MiuixText("关闭${current.title}") }
                                }
                            }
                        }
                    }
                }
            }
        }
        for (current in RoomPanel.entries) {
            composeRule.runOnIdle {
                panel = current
                open = true
            }
            composeRule.onNodeWithText("关闭${current.title}").assertIsDisplayed().performClick()
            composeRule.waitUntil(4_000) { panel == null }
            composeRule.onNodeWithText("舞台背景").assertExists()
        }
    }

    @Test
    fun shortViewport_emptyStateKeepsRetryReachable() {
        var retries = 0
        composeRule.setContent {
            MiuixTheme {
                Box(Modifier.width(300.dp).height(120.dp)) {
                    AppEmptyState(
                        icon = Lucide.Plus,
                        title = "加载失败",
                        summary = "请检查网络连接后重试",
                        actionText = "重试",
                        onAction = { retries++ },
                    )
                }
            }
        }
        composeRule.onNodeWithText("重试").performScrollTo().assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun lazyList_emptyStateUsesParentScroll() {
        composeRule.setContent {
            MiuixTheme {
                LazyColumn(Modifier.height(120.dp)) {
                    item { AppEmptyState(icon = Lucide.Plus, title = "暂无歌曲") }
                }
            }
        }
        composeRule.onNodeWithText("暂无歌曲").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun listItem_andTrailingButton_keepClicksIsolated() {
        var rowClicks = 0
        var actionClicks = 0
        composeRule.setContent {
            MiuixTheme {
                AppListItem(
                    headlineContent = { MiuixText("父行标题") },
                    onClick = { rowClicks++ },
                    trailingContent = {
                        AppButton(
                            text = "尾部操作",
                            onClick = { actionClicks++ },
                            primary = false,
                        )
                    },
                )
                AppListItem(
                    headlineContent = { MiuixText("静态行") },
                )
            }
        }
        composeRule.onNodeWithText("父行标题").performClick()
        composeRule.onNodeWithText("尾部操作").performClick()
        composeRule.runOnIdle {
            assertEquals(1, rowClicks)
            assertEquals(1, actionClicks)
        }
        composeRule.onNodeWithText("静态行").assertHasNoClickAction()
    }

    @Test
    fun appChip_exposesSelectedSemantics() {
        var firstSelected by mutableStateOf(true)
        composeRule.setContent {
            MiuixTheme {
                Row {
                    AppChip(
                        onClick = { firstSelected = true },
                        selected = firstSelected,
                        label = { MiuixText("网易云音乐") },
                        modifier = Modifier.testTag("first-chip"),
                    )
                    AppChip(
                        onClick = { firstSelected = false },
                        selected = !firstSelected,
                        label = { MiuixText("QQ 音乐") },
                        modifier = Modifier.testTag("second-chip"),
                    )
                }
            }
        }
        val first = composeRule.onNodeWithTag("first-chip")
        val second = composeRule.onNodeWithTag("second-chip")
        first.assertIsSelected().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        second.assertIsNotSelected()
        val firstBounds = first.fetchSemanticsNode().boundsInRoot
        val secondBounds = second.fetchSemanticsNode().boundsInRoot
        composeRule.mainClock.autoAdvance = false
        try {
            repeat(2) {
                second.performClick()
                composeRule.mainClock.advanceTimeBy(64)
                second.assertIsSelected()
                first.assertIsNotSelected()
                assertEquals(firstBounds, first.fetchSemanticsNode().boundsInRoot)
                assertEquals(secondBounds, second.fetchSemanticsNode().boundsInRoot)
                first.performClick()
                composeRule.mainClock.advanceTimeBy(64)
                first.assertIsSelected()
                second.assertIsNotSelected()
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        assertEquals(firstBounds, first.fetchSemanticsNode().boundsInRoot)
        assertEquals(secondBounds, second.fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun passwordDialog_busyKeepsActionsStableAndAllowsRetry() = checkPasswordDialog(glass = false)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 33)
    fun glassPasswordDialog_busyKeepsActionsStableAndAllowsRetry() = checkPasswordDialog(glass = true)

    private fun checkPasswordDialog(glass: Boolean) {
        var busy by mutableStateOf(false)
        var error by mutableStateOf<String?>(null)
        val submissions = mutableListOf<String>()
        var dismissals = 0
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    val backdrop = if (glass) {
                        rememberLayerBackdrop(backgroundColor = androidx.compose.ui.graphics.Color.White)
                    } else null
                    if (backdrop != null) Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                    CompositionLocalProvider(LocalPageGlassEnabled provides glass, LocalPageBackdrop provides backdrop) {
                        PasswordDialog(
                            roomName = "测试房间",
                            busy = busy,
                            error = error,
                            onDismiss = { dismissals++ },
                            onJoin = {
                                submissions += it
                                busy = true
                            },
                        )
                    }
                }
            }
        }
        val join = composeRule.onNodeWithText("加入")
        val cancel = composeRule.onNodeWithText("取消")
        join.assertIsNotEnabled()
        composeRule.onNode(hasSetTextAction()).performTextInput("1234")
        val size = join.assertIsEnabled().fetchSemanticsNode().size
        join.performClick()
        val progress = composeRule.onNode(hasText("加入") and hasStateDescription("处理中"))
        assertEquals(size, progress.assertIsNotEnabled().fetchSemanticsNode().size)
        progress.performTouchInput { click() }
        cancel.assertIsNotEnabled().performTouchInput { click() }
        composeRule.runOnIdle {
            assertEquals(listOf("1234"), submissions)
            assertEquals(0, dismissals)
            error = "密码错误"
            busy = false
        }
        progress.assertDoesNotExist()
        composeRule.onNodeWithText("密码错误").assertExists()
        cancel.assertIsEnabled()
        join.assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals(listOf("1234", "1234"), submissions) }
    }

    @Test
    fun appDropdown_withoutBackdrop_usesMiuixPopupHost() {
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    AppDropdownPreference(
                        title = "页面主题",
                        items = listOf("浅色", "深色"),
                        selectedIndex = 0,
                        onSelectedIndexChange = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("页面主题").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("深色").assertExists()
    }

    @Test
    fun miuixOverlayDropdown_opensWithoutMissingNavigationDispatcher() {
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    OverlayDropdownPreference(
                        title = "主题模式",
                        items = listOf("跟随系统", "浅色", "深色"),
                        selectedIndex = 0,
                        onSelectedIndexChange = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("主题模式").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("浅色").assertExists()
    }

    @Test
    fun miuixWindowDropdown_rendersAboveWindowSheets() {
        composeRule.setContent {
            MiuixTheme {
                WindowDropdownPreference(
                    title = "音乐平台",
                    items = listOf("网易云", "QQ 音乐", "酷狗"),
                    selectedIndex = 0,
                    onSelectedIndexChange = {},
                )
            }
        }

        composeRule.onNodeWithText("音乐平台").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("QQ 音乐").assertExists()
    }

    @Test
    fun miuixOverlayDropdown_selectionUpdatesState() {
        var selected by mutableStateOf(0)
        composeRule.setContent {
            MiuixTheme {
                AppScaffold {
                    OverlayDropdownPreference(
                        title = "下载源",
                        items = listOf("GitHub", "ghfast.top"),
                        selectedIndex = selected,
                        onSelectedIndexChange = { selected = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("下载源").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ghfast.top").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selected)
    }
}
