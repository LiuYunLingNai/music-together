package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.window.WindowBottomSheet

val LocalAppWindowSheet = staticCompositionLocalOf { false }
internal val LocalInSheetGlassHost = staticCompositionLocalOf { false }
internal val LocalAppSheetHeaderPadding = staticCompositionLocalOf { PaddingValues() }
internal val LocalInPhoneBottomSheet = staticCompositionLocalOf { false }

internal const val AppSheetMaxHeightFraction = 0.8f

internal fun appSheetMaxHeight(containerHeight: Dp, fraction: Float = AppSheetMaxHeightFraction): Dp =
    if (containerHeight <= 0.dp) 0.dp else (containerHeight * fraction.coerceIn(0f, 1f)).coerceAtLeast(0.dp)

@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    startAction: (@Composable () -> Unit)? = null,
    endAction: (@Composable () -> Unit)? = null,
    progressiveBlur: Boolean = false,
    scrollOffset: (() -> Float)? = null,
    show: Boolean = true,
    onDismissFinished: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = LocalPageBackdrop.current
    val maxSheetHeight = with(LocalDensity.current) {
        appSheetMaxHeight(LocalWindowInfo.current.containerSize.height.toDp())
    }
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom)
    val horizontalInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    if (backdrop != null && !LocalAppWindowSheet.current) {
        GlassBottomSheet(
            show = show,
            onDismissFinished = onDismissFinished,
            backdrop = backdrop,
            modifier = modifier,
            title = title,
            startAction = startAction,
            endAction = endAction,
            progressiveBlur = progressiveBlur,
            scrollOffset = scrollOffset,
            onDismissRequest = onDismissRequest,
            defaultWindowInsetsPadding = false,
        ) { padding ->
            val sheetBodyBackdrop = rememberAppBlurBackdrop(LocalPageGlassEnabled.current, backgroundColor = Color.Transparent)
            AppAnchorMenuHost(Modifier.fillMaxWidth().heightIn(max = maxSheetHeight)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(if (sheetBodyBackdrop != null) Modifier.layerBackdrop(sheetBodyBackdrop) else Modifier),
                ) {
                    CompositionLocalProvider(
                        LocalAppWindowSheet provides true,
                        LocalInSheetGlassHost provides (sheetBodyBackdrop != null),
                        LocalInGlassSurface provides true,
                        LocalPageBackdrop provides sheetBodyBackdrop,
                        LocalAppSheetHeaderPadding provides if (progressiveBlur) padding else PaddingValues(),
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(horizontalInsets)
                                .windowInsetsPadding(bottomInsets)
                                .then(if (progressiveBlur) Modifier else Modifier.padding(padding)),
                            content = content,
                        )
                    }
                }
            }
        }
        return
    }
    WindowBottomSheet(
        show = show,
        onDismissFinished = onDismissFinished,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        backgroundColor = appOverlaySurfaceColor(),
        onDismissRequest = onDismissRequest,
        defaultWindowInsetsPadding = false,
    ) {
        CompositionLocalProvider(LocalAppWindowSheet provides true) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .windowInsetsPadding(horizontalInsets)
                    .windowInsetsPadding(bottomInsets),
                content = content,
            )
        }
    }
}

@Composable
internal fun AppDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
    startAction: @Composable (() -> Unit)? = null,
) {
    val backdrop = LocalPageBackdrop.current
    when {
        LocalAppWindowSheet.current -> WindowDropdownPreference(
            title = title, summary = summary, items = items, enabled = enabled, startAction = startAction,
            selectedIndex = selectedIndex, onSelectedIndexChange = onSelectedIndexChange,
        )
        backdrop != null -> GlassDropdownPreference(
            title = title, summary = summary, items = items, enabled = enabled, startAction = startAction,
            selectedIndex = selectedIndex, onSelectedIndexChange = onSelectedIndexChange, backdrop = backdrop,
        )
        else -> OverlayDropdownPreference(
            title = title, summary = summary, items = items, enabled = enabled, startAction = startAction,
            selectedIndex = selectedIndex, onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}
