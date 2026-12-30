package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Disc3
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Users
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalBottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalGlassBottomBarEnabled
import io.github.yueby.musictogether.ui.designsystem.liquid.IosLiquidGlassNavigationBar
import io.github.yueby.musictogether.ui.designsystem.liquid.LocalFloatingBackdrop
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem as MiuixNavigationItem
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

internal enum class LobbyTab {
    Together,
    Discover,
    Library,
    Me,
}

internal object LobbyNavigationDefaults {
    val StandardHeight = 80.dp
    val FloatingHeight = 64.dp
    val FloatingInsetSpacing = 8.dp
    val FloatingGestureBottomSpacing = 36.dp
    val AccessoryHeight = 64.dp
    val AccessorySpacing = 8.dp
    val WideMinAvailableWidth = 840.dp
    val RailExpandedWidth = 160.dp
    val RailCollapsedWidth = 64.dp
    val RailMargin = 12.dp
    val RailContentSpacing = 12.dp
    val WideAccessoryBottomSpacing = 8.dp
}

internal fun floatingNavigationBottomPadding(navigationBarInset: Dp): Dp =
    if (navigationBarInset != 0.dp) {
        navigationBarInset + LobbyNavigationDefaults.FloatingInsetSpacing
    } else {
        LobbyNavigationDefaults.FloatingGestureBottomSpacing
    }

internal fun bottomDockContentHeight(
    floating: Boolean,
    hasAccessory: Boolean,
    navigationBarInset: Dp = 0.dp,
    scaffoldBottomInset: Dp = 0.dp,
): Dp {
    val navigationHeight = if (floating) {
        LobbyNavigationDefaults.FloatingHeight + floatingNavigationBottomPadding(navigationBarInset)
    } else {
        LobbyNavigationDefaults.StandardHeight + scaffoldBottomInset
    }
    return navigationHeight + if (hasAccessory) {
        LobbyNavigationDefaults.AccessoryHeight + LobbyNavigationDefaults.AccessorySpacing
    } else {
        0.dp
    }
}

internal fun isWideLobbyNavigation(
    totalWidth: Dp,
    leftInset: Dp = 0.dp,
    rightInset: Dp = 0.dp,
): Boolean = totalWidth - leftInset - rightInset >= LobbyNavigationDefaults.WideMinAvailableWidth

internal fun lobbyRailExpandedWidth(availableWidth: Dp, fontScale: Float): Dp {
    val preferred = (availableWidth * 0.14f).coerceIn(144.dp, LobbyNavigationDefaults.RailExpandedWidth)
    val labelWidth = 48.dp * fontScale.coerceIn(1f, 2f)
    return maxOf(preferred, 80.dp + labelWidth)
}

internal fun wideLobbyContentStartPadding(
    leftInset: Dp,
    railWidth: Dp = LobbyNavigationDefaults.RailExpandedWidth,
): Dp = leftInset + LobbyNavigationDefaults.RailMargin + railWidth + LobbyNavigationDefaults.RailContentSpacing

internal fun wideAccessoryBottomPadding(navigationBarInset: Dp, scaffoldBottomInset: Dp): Dp =
    maxOf(navigationBarInset, scaffoldBottomInset) + LobbyNavigationDefaults.WideAccessoryBottomSpacing

internal fun wideContentBottomPadding(
    hasAccessory: Boolean,
    navigationBarInset: Dp,
    scaffoldBottomInset: Dp,
): Dp {
    val safeBottom = maxOf(navigationBarInset, scaffoldBottomInset)
    if (!hasAccessory) return safeBottom
    return wideAccessoryBottomPadding(navigationBarInset, scaffoldBottomInset) +
        LobbyNavigationDefaults.AccessoryHeight
}

@Composable
internal fun LobbyBottomNavigation(
    selectedTab: LobbyTab,
    onTabSelected: (LobbyTab) -> Unit,
    modifier: Modifier = Modifier,
    blurBackdrop: LayerBackdrop? = null,
) {
    val tabs = remember { LobbyTab.entries.toList() }
    when (LocalBottomBarStyle.current) {
        BottomBarStyle.Standard -> MiuixNavigationBar(
            modifier = modifier.fillMaxWidth(),
            defaultWindowInsetsPadding = false,
        ) {
            tabs.forEach { tab ->
                val onHapticTabSelected = rememberHapticClick { onTabSelected(tab) }
                MiuixNavigationBarItem(
                    modifier = Modifier.weight(1f),
                    selected = tab == selectedTab,
                    onClick = onHapticTabSelected,
                    icon = tab.icon,
                    label = tab.label,
                )
            }
        }

        BottomBarStyle.Glass -> {
            val callbacks = tabs.map { tab -> rememberHapticClick { onTabSelected(tab) } }
            val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            GlassNavigationBar(
                items = remember(tabs) { tabs.map { GlassNavigationItem(icon = it.icon, label = it.label) } },
                selectedIndex = tabs.indexOf(selectedTab),
                onSelect = { callbacks[it]() },
                backdrop = blurBackdrop,
                height = LobbyNavigationDefaults.FloatingHeight,
                defaultWindowInsetsPadding = false,
                modifier = modifier
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = 24.dp)
                    .padding(bottom = floatingNavigationBottomPadding(inset)),
            )
        }

        BottomBarStyle.Floating -> {
            val hapticTabCallbacks = tabs.map { tab ->
                rememberHapticClick { onTabSelected(tab) }
            }
            val navigationItems = remember(tabs) {
                tabs.map { tab -> MiuixNavigationItem(label = tab.label, icon = tab.icon) }
            }
            val floatingBackdrop = LocalFloatingBackdrop.current
            IosLiquidGlassNavigationBar(
                modifier = modifier,
                items = navigationItems,
                selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
                onItemClick = { index -> hapticTabCallbacks.getOrNull(index)?.invoke() },
                backdrop = floatingBackdrop,
                isBlurActive = LocalGlassBottomBarEnabled.current && floatingBackdrop != null,
            )
        }
    }
}

internal val LobbyTab.icon: ImageVector
    get() = when (this) {
        LobbyTab.Together -> Lucide.Users
        LobbyTab.Discover -> Lucide.Compass
        LobbyTab.Library -> Lucide.Disc3
        LobbyTab.Me -> Lucide.User
    }

internal val LobbyTab.label: String
    get() = when (this) {
        LobbyTab.Together -> "一起听"
        LobbyTab.Discover -> "发现"
        LobbyTab.Library -> "媒体库"
        LobbyTab.Me -> "我的"
    }
