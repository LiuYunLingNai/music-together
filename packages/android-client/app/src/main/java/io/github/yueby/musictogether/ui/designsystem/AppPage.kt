package io.github.yueby.musictogether.ui.designsystem

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowLeft
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults

internal val AppReadableContentMaxWidth = 640.dp

internal fun readableContentWidth(availableWidth: Dp, maxWidth: Dp = AppReadableContentMaxWidth): Dp =
    if (availableWidth <= 0.dp) 0.dp else if (maxWidth <= 0.dp) availableWidth else minOf(availableWidth, maxWidth)

internal val LocalInAppPage = staticCompositionLocalOf { false }
private typealias DockBackdropPublisher = (Any, LayerBackdrop?) -> Unit
internal val LocalDockGlassEnabled = staticCompositionLocalOf { false }
internal val LocalDockBackdropPublisher = staticCompositionLocalOf<DockBackdropPublisher?> { null }
internal val LocalPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalHeaderBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalInGlassTopBar = staticCompositionLocalOf { false }
internal val LocalInGlassPanel = staticCompositionLocalOf { false }
internal val LocalGlassPanelClose = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalGlassPanelCanGoBack = staticCompositionLocalOf { false }

private val horizontalSafeInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)

@Composable
internal fun AppBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (enabled && LocalInGlassTopBar.current) {
        GlassIconButton(onClick = onClick, modifier = modifier, size = 48.dp, content = content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

@Composable
fun AppPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    PageScaffold(title, onBack, modifier, subtitle, actions) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.widthIn(max = AppReadableContentMaxWidth).fillMaxWidth()) { content() }
        }
    }
}

@Composable
internal fun AppListPage(
    title: String,
    onBack: () -> Unit,
    subtitle: String = "",
    actions: @Composable RowScope.() -> Unit = {},
    header: @Composable () -> Unit = {},
    listState: LazyListState? = null,
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    content: @Composable (PaddingValues) -> Unit,
) {
    PageScaffold(
        title, onBack, subtitle = subtitle, actions = actions, header = header,
        scrollUnderHeader = true, listState = listState,
        scrollBehavior = scrollBehavior,
    ) { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = AppReadableContentMaxWidth).fillMaxWidth()) { content(padding) }
        }
    }
}

@Composable
fun AppTabPage(
    title: String,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    header: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    PageScaffold(title, onBack = null, modifier = modifier, actions = actions, header = header) { padding ->
        content(PaddingValues(top = padding.calculateTopPadding(), bottom = bottomPadding))
    }
}

@Composable
private fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    actions: @Composable RowScope.() -> Unit,
    header: @Composable () -> Unit = {},
    scrollUnderHeader: Boolean = true,
    listState: LazyListState? = null,
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    content: @Composable (PaddingValues) -> Unit,
) {
    val inGlassPanel = LocalInGlassPanel.current
    val panelClose = LocalGlassPanelClose.current
    val panelCanGoBack = LocalGlassPanelCanGoBack.current
    val background = if (inGlassPanel) {
        Color.Transparent
    } else {
        LocalAppPageBackground.current.takeIf { it != Color.Unspecified } ?: MiuixTheme.colorScheme.background
    }
    val pageGlass = LocalPageGlassEnabled.current
    val needsDockBackdrop = LocalDockGlassEnabled.current && !inGlassPanel
    val recording = rememberAppBlurBackdrop(
        enabled = pageGlass || needsDockBackdrop,
        backgroundColor = if (inGlassPanel) Color.Transparent else null,
    )
    val glass = recording.takeIf { pageGlass }
    val backdropPublisher = LocalDockBackdropPublisher.current
    val owner = remember { Any() }
    DisposableEffect(backdropPublisher, owner, recording, inGlassPanel) {
        if (!inGlassPanel) backdropPublisher?.invoke(owner, recording)
        onDispose { if (!inGlassPanel) backdropPublisher?.invoke(owner, null) }
    }
    if (inGlassPanel) {
        val panelGlass = glass ?: LocalPageBackdrop.current
        Column(modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalPageBackdrop provides panelGlass,
                LocalHeaderBackdrop provides panelGlass,
                LocalInGlassTopBar provides (panelGlass != null),
                LocalInGlassSurface provides LocalInGlassSurface.current,
            ) {
                io.github.yueby.musictogether.ui.RoomPanelHeader(
                    title = title,
                    subtitle = subtitle.takeIf { it.isNotBlank() },
                    closeDescription = "关闭$title",
                    onDismiss = panelClose ?: (onBack ?: {}),
                    onBack = if (panelCanGoBack && onBack != null) onBack else null,
                    actions = {
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) { actions() }
                    },
                )
                header()
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (recording != null) Modifier.layerBackdrop(recording) else Modifier),
            ) {
                CompositionLocalProvider(
                    LocalPageBackdrop provides panelGlass,
                    LocalInAppPage provides false,
                    LocalInGlassPanel provides false,
                ) {
                    content(PaddingValues())
                }
            }
        }
        return
    }
    val underlap = glass != null && scrollUnderHeader
    val navigation: @Composable () -> Unit = {
        if (onBack != null) AppBarIconButton(onBack) { Icon(Lucide.ArrowLeft, contentDescription = "返回") }
    }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = background,
        topBar = {
            CompositionLocalProvider(LocalPageBackdrop provides glass, LocalHeaderBackdrop provides glass, LocalInGlassTopBar provides (glass != null)) {
                if (glass != null) {
                    GlassTopAppBar(
                        title = title,
                        subtitle = subtitle,
                        isContentScrolled = listState?.canScrollBackward ?: (scrollBehavior.state.contentOffset < -1f),
                        backdrop = glass,
                        bandBrush = remember(background) { GlassTopAppBarDefaults.bandBrush(background) },
                        progressiveBlur = underlap,
                        navigationIcon = navigation,
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                        bottomContent = header,
                    )
                } else {
                    TopAppBar(
                        title = title,
                        subtitle = subtitle,
                        color = background,
                        navigationIcon = navigation,
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                        bottomContent = header,
                    )
                }
            }
        },
        contentWindowInsets = horizontalSafeInsets,
    ) { padding ->
        // Only the body is recorded. The header, dock and root popup host sample it as siblings.
        Box(
            Modifier
                .fillMaxSize()
                .then(if (recording != null) Modifier.layerBackdrop(recording) else Modifier)
                .then(if (underlap) Modifier.windowInsetsPadding(horizontalSafeInsets) else Modifier.padding(padding).consumeWindowInsets(padding))
                .then(if (onBack != null) Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)) else Modifier)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            CompositionLocalProvider(LocalPageBackdrop provides glass, LocalInAppPage provides (onBack != null)) {
                content(if (underlap) padding else PaddingValues())
            }
        }
    }
}
