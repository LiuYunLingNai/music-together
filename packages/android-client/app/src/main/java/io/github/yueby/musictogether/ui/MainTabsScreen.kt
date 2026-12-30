package io.github.yueby.musictogether.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantLayerBackdrop
import io.github.yueby.musictogether.ui.designsystem.liquid.LocalFloatingBackdrop
import io.github.yueby.musictogether.ui.designsystem.liquid.liquidGlassSurface
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.roundToInt
import kotlin.math.sign
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.ui.designsystem.LocalAppBlurEnabled
import io.github.yueby.musictogether.ui.designsystem.LocalDockBackdropPublisher
import io.github.yueby.musictogether.ui.designsystem.LocalDockGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.LocalAppPageBackground
import io.github.yueby.musictogether.ui.designsystem.LocalBottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalGlassBottomBarEnabled
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import io.github.yueby.musictogether.model.usesFloatingBottomBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import io.github.yueby.musictogether.model.BottomBarStyle
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton

@Composable
private fun DockTabButton(
    tab: LobbyTab,
    blurBackdrop: LayerBackdrop?,
    progress: () -> Float,
    onClick: () -> Unit,
) {
    val button = Modifier.fillMaxSize().graphicsLayer {
        val shown = progress().coerceIn(0f, 1.1f)
        alpha = ((shown - 0.3f) / 0.7f).coerceIn(0f, 1f)
        scaleX = 0.7f + 0.3f * shown
        scaleY = scaleX
    }
    val click = rememberHapticClick(onClick)
    val description = "展开导航，当前${tab.label}"
    if (LocalBottomBarStyle.current == BottomBarStyle.Glass) {
        GlassFloatingActionButton(onClick = click, modifier = button, backdrop = blurBackdrop, size = LobbyNavigationDefaults.AccessoryHeight) {
            Icon(tab.icon, contentDescription = description, tint = MiuixTheme.colorScheme.onPrimary)
        }
    } else {
        Box(
            modifier = button.liquidGlassSurface(LocalFloatingBackdrop.current, CircleShape).clip(CircleShape).clickable(onClick = click),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tab.icon, contentDescription = description, tint = MiuixTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun MainTabsScreen(
    state: AppState,
    contentPadding: PaddingValues,
    viewModel: MusicTogetherViewModel,
    shellOnTop: Boolean,
    onOpenPlayer: (() -> Unit)?,
    bottomAccessory: (@Composable (LayerBackdrop?, Float) -> Unit)?,
    backEnabled: Boolean = shellOnTop,
) {
    LobbyTabLayout(contentPadding, shellOnTop, bottomAccessory, backEnabled = backEnabled) { tab, bottomPadding ->
        when (tab) {
            LobbyTab.Together -> TogetherTab(state, viewModel, bottomPadding, onOpenPlayer)
            LobbyTab.Discover -> DiscoverTab(state, viewModel, bottomPadding)
            LobbyTab.Library -> LibraryTab(state, viewModel, bottomPadding)
            LobbyTab.Me -> MeTab(state, viewModel, bottomPadding)
        }
    }
}

@Composable
internal fun LobbyTabLayout(
    contentPadding: PaddingValues,
    shellOnTop: Boolean,
    bottomAccessory: (@Composable (LayerBackdrop?, Float) -> Unit)?,
    backEnabled: Boolean = shellOnTop,
    page: @Composable (LobbyTab, Dp) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(LobbyTab.Together) }
    val tabStates = rememberSaveableStateHolder()
    val style = LocalBottomBarStyle.current
    val floatingBar = usesFloatingBottomBar(style)
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val appBlur = LocalAppBlurEnabled.current
    val dockBlur = appBlur && (style == BottomBarStyle.Glass || (floatingBar && LocalGlassBottomBarEnabled.current))
    var activeTabBackdrop by remember { mutableStateOf<Pair<Any, LayerBackdrop?>?>(null) }
    val dockBackdrop = activeTabBackdrop?.second.takeIf { dockBlur }
    var dockCollapsed by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().background(LocalAppPageBackground.current)) {
        val layoutDirection = LocalLayoutDirection.current
        val horizontalInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal).asPaddingValues()
        val leftInset = horizontalInsets.calculateLeftPadding(layoutDirection)
        val rightInset = horizontalInsets.calculateRightPadding(layoutDirection)
        val wide = isWideLobbyNavigation(maxWidth, leftInset, rightInset)
        val railMotionSpec = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 1f, stiffness = 360f)
        val fadeMotionSpec = spring<Float>(dampingRatio = 1f, stiffness = 360f)
        val dpMotionSpec = spring<Dp>(dampingRatio = 1f, stiffness = 360f)
        val wideBackdrop = rememberAppBlurBackdrop(wide && dockBlur && style == BottomBarStyle.Glass)
        val kyantBackdrop = if (dockBlur && style == BottomBarStyle.Floating && isRuntimeShaderSupported()) {
            rememberKyantLayerBackdrop()
        } else {
            null
        }
        val scaffoldBottomInset = contentPadding.calculateBottomPadding()
        val railWidth = lobbyRailExpandedWidth(
            availableWidth = maxWidth - leftInset - rightInset,
            fontScale = LocalDensity.current.fontScale,
        )
        val targetStartPadding = if (wide) wideLobbyContentStartPadding(leftInset, railWidth) else 0.dp
        val animatedStartPadding by animateDpAsState(
            targetValue = targetStartPadding,
            animationSpec = dpMotionSpec,
            label = "lobbyContentStartPadding",
        )
        // Spring damping 0.88 slightly overshoots past 0.dp on collapse; Modifier.padding rejects negative values.
        val contentStartPadding = animatedStartPadding.coerceAtLeast(0.dp)
        val collapsibleDock = !wide && floatingBar && bottomAccessory != null
        LaunchedEffect(selectedTab, wide, collapsibleDock) { dockCollapsed = false }
        val dockCollapse by animateFloatAsState(
            targetValue = if (dockCollapsed && (wide || collapsibleDock)) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
            label = "dock-collapse",
        )
        val collapseThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }
        val scrollWatcher = remember(collapseThresholdPx, wide, selectedTab) {
            object : NestedScrollConnection {
                var travelled = 0f

                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (wide && source != NestedScrollSource.UserInput) return Offset.Zero
                    val moved = consumed.y
                    if (moved == 0f) return Offset.Zero
                    if (moved.sign != travelled.sign) travelled = 0f
                    travelled += moved
                    if (travelled < -collapseThresholdPx) dockCollapsed = true
                    if (travelled > collapseThresholdPx) dockCollapsed = false
                    return Offset.Zero
                }
            }
        }
        val dockHeight = bottomDockContentHeight(
            floating = floatingBar,
            hasAccessory = bottomAccessory != null,
            navigationBarInset = navigationBarInset,
            scaffoldBottomInset = scaffoldBottomInset,
        )
        val contentBottomPadding = if (wide) {
            wideContentBottomPadding(
                hasAccessory = bottomAccessory != null,
                navigationBarInset = navigationBarInset,
                scaffoldBottomInset = scaffoldBottomInset,
            )
        } else {
            dockHeight
        }
        val selectTab: (LobbyTab) -> Unit = {
            dockCollapsed = false
            selectedTab = it
        }

        BackHandler(enabled = backEnabled && selectedTab != LobbyTab.Together) { selectedTab = LobbyTab.Together }
        val publishDockBackdrop: (Any, LayerBackdrop?) -> Unit = { owner, backdrop ->
            if (backdrop != null) {
                activeTabBackdrop = owner to backdrop
            } else if (activeTabBackdrop?.first === owner) {
                activeTabBackdrop = null
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (wideBackdrop != null) Modifier.layerBackdrop(wideBackdrop) else Modifier)
                .then(if (kyantBackdrop != null) Modifier.kyantLayerBackdrop(kyantBackdrop) else Modifier)
                .background(LocalAppPageBackground.current)
                .padding(start = contentStartPadding)
                .then(
                    if (contentStartPadding > 0.dp) {
                        Modifier.consumeWindowInsets(PaddingValues(start = contentStartPadding))
                    } else Modifier,
                )
                .nestedScroll(scrollWatcher),
        ) {
            CompositionLocalProvider(LocalDockGlassEnabled provides (!wide && dockBlur)) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "tab",
                ) { tab ->
                    CompositionLocalProvider(
                        LocalDockBackdropPublisher provides if (!wide && tab == selectedTab) publishDockBackdrop else null,
                    ) {
                        tabStates.SaveableStateProvider(tab.name) {
                            page(tab, contentBottomPadding)
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalFloatingBackdrop provides kyantBackdrop) {
        AnimatedVisibility(
            visible = wide,
            modifier = Modifier.align(Alignment.CenterStart).windowInsetsPadding(WindowInsets.safeDrawing),
            enter = fadeIn(fadeMotionSpec) + slideInHorizontally(railMotionSpec) { -it / 2 },
            exit = fadeOut(fadeMotionSpec) + slideOutHorizontally(railMotionSpec) { -it / 2 },
        ) {
            LobbyWideNavigationRail(
                selectedTab = selectedTab,
                onTabSelected = selectTab,
                backdrop = wideBackdrop,
                expandedWidth = railWidth,
                collapse = dockCollapse.coerceIn(0f, 1f),
            )
        }
        AnimatedVisibility(
            visible = wide && bottomAccessory != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = contentStartPadding,
                    end = rightInset,
                    bottom = wideAccessoryBottomPadding(navigationBarInset, scaffoldBottomInset),
                ),
            enter = fadeIn(fadeMotionSpec) + slideInVertically(railMotionSpec) { it / 2 },
            exit = fadeOut(fadeMotionSpec) + slideOutVertically(railMotionSpec) { it / 2 },
        ) {
            bottomAccessory?.let { accessory ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val progress = dockCollapse.coerceIn(0f, 1f)
                    Box(Modifier.widthIn(max = lerp(560.dp, 212.dp, progress)).fillMaxWidth()) {
                        accessory(wideBackdrop, progress)
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !wide,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            enter = fadeIn(fadeMotionSpec) + slideInVertically(railMotionSpec) { it / 2 },
            exit = fadeOut(fadeMotionSpec) + slideOutVertically(railMotionSpec) { it / 2 },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dockHeight),
            ) {
                if (collapsibleDock) {
                    val accessory = requireNotNull(bottomAccessory)
                    Layout(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        content = {
                            Box(
                                Modifier.graphicsLayer {
                                    alpha = (1f - dockCollapse * 1.6f).coerceIn(0f, 1f)
                                    val scale = 1f - 0.08f * dockCollapse.coerceIn(0f, 1f)
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                },
                            ) {
                                LobbyBottomNavigation(
                                    selectedTab = selectedTab,
                                    onTabSelected = selectTab,
                                    blurBackdrop = dockBackdrop,
                                )
                            }
                            Box {
                                if (dockCollapsed || dockCollapse > 0.01f) {
                                    DockTabButton(
                                        tab = selectedTab,
                                        blurBackdrop = dockBackdrop,
                                        progress = { dockCollapse },
                                        onClick = { dockCollapsed = false },
                                    )
                                }
                            }
                            Box { accessory(dockBackdrop, 0f) }
                        },
                    ) { measurables, constraints ->
                        val row = LobbyNavigationDefaults.AccessoryHeight.roundToPx()
                        val step = row + LobbyNavigationDefaults.AccessorySpacing.roundToPx()
                        val shift = (step * dockCollapse.coerceAtLeast(0f)).roundToInt()
                        val navigation = measurables[0].measure(constraints.copy(minHeight = 0))
                        val button = measurables[1].measure(Constraints.fixed(row, row))
                        val player = measurables[2].measure(
                            Constraints.fixed((constraints.maxWidth - shift).coerceAtLeast(0), row),
                        )
                        layout(constraints.maxWidth, step + navigation.height) {
                            navigation.place(0, step)
                            button.place(24.dp.roundToPx(), step)
                            player.place(shift, shift)
                        }
                    }
                } else {
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        bottomAccessory?.let { accessory ->
                            Box(Modifier.fillMaxWidth().height(LobbyNavigationDefaults.AccessoryHeight)) {
                                accessory(dockBackdrop, 0f)
                            }
                            Spacer(Modifier.height(LobbyNavigationDefaults.AccessorySpacing))
                        }
                        LobbyBottomNavigation(
                            selectedTab = selectedTab,
                            onTabSelected = selectTab,
                            blurBackdrop = dockBackdrop,
                        )
                    }
                }
            }
        }
        }
    }
}
