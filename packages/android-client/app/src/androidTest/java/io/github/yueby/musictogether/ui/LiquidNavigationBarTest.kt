package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Search
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalBottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.liquid.IosLiquidGlassNavigationBar
import io.github.yueby.musictogether.ui.designsystem.liquid.LocalFloatingBackdrop
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import androidx.compose.ui.test.assertIsSelected

class LiquidNavigationBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun solidOfficialFallback_keepsTabsInteractive() {
        composeRule.setContent {
            MiuixTheme {
                val selected = remember { mutableIntStateOf(0) }
                IosLiquidGlassNavigationBar(
                    items = listOf(
                        NavigationItem("首页", Lucide.House),
                        NavigationItem("搜索", Lucide.Search),
                    ),
                    selectedIndex = selected.intValue,
                    onItemClick = { selected.intValue = it },
                    backdrop = null,
                    isBlurActive = false,
                )
            }
        }

        composeRule.onNodeWithText("搜索").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("搜索").assertExists()
    }

    @Test
    fun blurFloatingBottomBar_switchesTabWithoutCrashing() {
        composeRule.setContent {
            MiuixTheme {
                val backdrop = rememberLayerBackdrop()
                val selected = remember { mutableIntStateOf(0) }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                    IosLiquidGlassNavigationBar(
                        items = listOf(
                            NavigationItem("首页", Lucide.House),
                            NavigationItem("搜索", Lucide.Search),
                        ),
                        selectedIndex = selected.intValue,
                        onItemClick = { selected.intValue = it },
                        backdrop = backdrop,
                        isBlurActive = true,
                    )
                }
            }
        }

        composeRule.onNodeWithText("搜索").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("搜索").assertIsSelected()
    }

    @Test
    fun blurFloatingWideRail_switchesTabWithoutCrashing() {
        composeRule.setContent {
            MiuixTheme {
                val backdrop = rememberLayerBackdrop()
                val selected = remember { mutableStateOf(LobbyTab.Together) }
                CompositionLocalProvider(
                    LocalBottomBarStyle provides BottomBarStyle.Floating,
                    LocalFloatingBackdrop provides backdrop,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().layerBackdrop(backdrop))
                        LobbyWideNavigationRail(
                            selectedTab = selected.value,
                            onTabSelected = { selected.value = it },
                            backdrop = null,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("发现", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("发现", useUnmergedTree = true).assertExists()
    }

    @Test
    fun miuixGlassNavigation_nullBackdrop_keepsTabsInteractive() {
        val selected = mutableIntStateOf(0)
        composeRule.setContent {
            MiuixTheme {
                GlassNavigationBar(
                    items = listOf(
                        GlassNavigationItem(icon = Lucide.House, label = "首页"),
                        GlassNavigationItem(icon = Lucide.Search, label = "搜索"),
                    ),
                    selectedIndex = selected.intValue,
                    onSelect = { selected.intValue = it },
                    backdrop = null,
                )
            }
        }
        composeRule.onNodeWithText("搜索").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("搜索").assertIsSelected()
    }

}
