package io.github.yueby.musictogether.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalBottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.liquid.DampedDragAnimation
import io.github.yueby.musictogether.ui.designsystem.liquid.InteractiveHighlight
import io.github.yueby.musictogether.ui.designsystem.liquid.LocalFloatingBackdrop
import io.github.yueby.musictogether.ui.designsystem.liquid.liquidGlassSurface
import io.github.yueby.musictogether.ui.designsystem.liquid.liquidNavigationIndicator
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@Composable
internal fun LobbyWideNavigationRail(
    selectedTab: LobbyTab,
    onTabSelected: (LobbyTab) -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    expandedWidth: Dp = LobbyNavigationDefaults.RailExpandedWidth,
    collapse: Float = 0f,
) {
    val style = LocalBottomBarStyle.current
    val tabs = LobbyTab.entries
    val clicks = tabs.map { tab -> rememberHapticClick { onTabSelected(tab) } }

    if (style == BottomBarStyle.Glass) {
        val railState = rememberGlassNavigationRailState(initialExpanded = collapse < 0.5f)
        LaunchedEffect(collapse < 0.5f) {
            railState.expanded = collapse < 0.5f
        }
        GlassNavigationRail(
            items = remember(tabs) { tabs.map { GlassNavigationItem(icon = it.icon, label = it.label) } },
            selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
            onSelect = { clicks.getOrNull(it)?.invoke() },
            backdrop = backdrop,
            modifier = modifier.padding(LobbyNavigationDefaults.RailMargin),
            state = railState,
            showToggle = false,
            defaultWindowInsetsPadding = false,
            expandedWidth = expandedWidth,
        )
        return
    }

    val colors = MiuixTheme.colorScheme
    val shape = remember { RoundedRectangle(34.dp) }
    val innerShape = remember { RoundedRectangle(28.dp) }
    val floatingBackdrop = LocalFloatingBackdrop.current.takeIf { style == BottomBarStyle.Floating }
    val floatingGlass = floatingBackdrop != null
    val plain = Modifier.background(colors.surfaceContainer, shape)
    val surface = if (style == BottomBarStyle.Floating) {
        Modifier.liquidGlassSurface(floatingBackdrop, shape)
    } else {
        plain
    }
    val containerColor = if (floatingGlass) colors.surfaceContainer.copy(alpha = 0.4f) else colors.surfaceContainer
    val density = LocalDensity.current
    val rowHeight = with(density) { maxOf(56.dp, 22.sp.toDp() + 16.dp) }
    val rowHeightPx = with(density) { rowHeight.toPx() }.coerceAtLeast(1f)
    val totalHeightPx = rowHeightPx * tabs.size
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(rubberBandPx, totalHeightPx) {
        derivedStateOf {
            val fraction = (offsetAnimation.value / totalHeightPx.coerceAtLeast(1f)).fastCoerceIn(-1f, 1f)
            rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
        }
    }
    val currentClicks by rememberUpdatedState(clicks)
    val currentTab by rememberUpdatedState(selectedTab)
    val scope = rememberCoroutineScope()
    val drag = remember(scope, rowHeightPx) {
        var target = selectedTab.ordinal.toFloat()
        DampedDragAnimation(
            animationScope = scope,
            initialValue = target,
            valueRange = 0f..tabs.lastIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = if (style == BottomBarStyle.Floating) 1.18f else 1.06f,
            onDragStarted = { target = currentTab.ordinal.toFloat() },
            onDrag = { _, delta ->
                target = (target + delta.y / rowHeightPx).fastCoerceIn(valueRange.start, valueRange.endInclusive)
                updateValue(target)
                scope.launch {
                    offsetAnimation.snapTo(offsetAnimation.value + delta.y)
                }
            },
            onDragStopped = {
                val index = target.roundToInt().coerceIn(0, tabs.lastIndex)
                if (index == currentTab.ordinal) updateValue(index.toFloat())
                currentClicks[index]()
                scope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDragCancelled = {
                updateValue(currentTab.ordinal.toFloat())
                scope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
        )
    }
    LaunchedEffect(selectedTab) {
        if (drag.targetValue != selectedTab.ordinal.toFloat()) drag.animateToValue(selectedTab.ordinal.toFloat())
    }
    val interactiveHighlight = remember(scope, rowHeightPx) {
        InteractiveHighlight(
            animationScope = scope,
            position = { layerSize, _ ->
                Offset(
                    x = layerSize.width / 2f,
                    y = (drag.value + 0.5f) * rowHeightPx + panelOffset,
                )
            },
        )
    }
    val railTabsBackdrop = rememberLayerBackdrop()
    val width = lerp(expandedWidth, LobbyNavigationDefaults.RailCollapsedWidth, collapse)
    val rowsContent: @Composable (Boolean) -> Unit = { accentOnly ->
        val itemScale: () -> Float = { if (accentOnly) lerp(1f, 1.12f, drag.pressProgress) else 1f }
        Column(Modifier.then(if (accentOnly) Modifier else Modifier.selectableGroup())) {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (accentOnly || (!floatingGlass && selected)) colors.primary else colors.onSurface
                val rowModifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .clip(CircleShape)
                    .then(
                        if (accentOnly) {
                            Modifier
                        } else {
                            Modifier
                                .semantics { contentDescription = tab.label }
                                .selectable(selected = selected, role = Role.Tab, onClick = clicks[tab.ordinal])
                        },
                    )
                    .graphicsLayer {
                        val s = itemScale()
                        scaleX = s
                        scaleY = s
                    }
                    .padding(start = 14.dp)
                Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    Icon(tab.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
                    if (collapse < 0.7f) {
                        Text(
                            tab.label,
                            modifier = Modifier
                                .graphicsLayer { alpha = (1f - collapse / 0.7f).coerceIn(0f, 1f) }
                                .padding(start = 10.dp)
                                .requiredWidth(expandedWidth - 72.dp),
                            color = tint,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    BoxWithConstraints(modifier.padding(LobbyNavigationDefaults.RailMargin)) {
        val fits = maxHeight >= rowHeight * tabs.size + 12.dp
        val scroll = rememberScrollState()
        val slot = Modifier.offset { IntOffset(0, (drag.value * rowHeight.roundToPx()).roundToInt()) }
            .fillMaxWidth().height(rowHeight)
        val scrollable = if (fits) Modifier else Modifier.verticalScroll(scroll)
        Box(
            Modifier
                .width(width)
                .graphicsLayer { if (style == BottomBarStyle.Floating) translationY = panelOffset }
                .then(surface)
                .then(if (floatingGlass) interactiveHighlight.modifier else Modifier)
                .clip(shape)
                .then(scrollable)
                .padding(6.dp),
        ) {
            if (!floatingGlass) {
                val fallbackIndicator = if (style == BottomBarStyle.Floating) {
                    Modifier.liquidNavigationIndicator(null, { drag.pressProgress })
                } else {
                    Modifier.background(colors.primary.copy(alpha = 0.12f), CircleShape)
                }
                Box(slot.graphicsLayer {
                    scaleX = drag.scaleX
                    scaleY = drag.scaleY
                }.then(fallbackIndicator))
            }
            rowsContent(false)
            if (floatingBackdrop != null) {
                Box(
                    Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(railTabsBackdrop)
                        .drawBackdrop(
                            backdrop = floatingBackdrop,
                            shape = { innerShape },
                            effects = {
                                val progress = drag.pressProgress
                                vibrancy()
                                blur(8.dp.toPx())
                                lens(24.dp.toPx() * progress, 24.dp.toPx() * progress)
                            },
                            highlight = {
                                val p = drag.pressProgress
                                if (p > 0f) Highlight.Default.copy(alpha = p) else null
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .then(interactiveHighlight.modifier),
                ) {
                    rowsContent(true)
                }
                val combinedRailBackdrop = rememberCombinedBackdrop(floatingBackdrop, railTabsBackdrop)
                Box(
                    slot
                        .then(interactiveHighlight.gestureModifier)
                        .liquidNavigationIndicator(combinedRailBackdrop, { drag.pressProgress }) {
                            val v = drag.velocity / 10f
                            scaleX = drag.scaleX * (1f - (v * 0.25f).fastCoerceIn(-0.2f, 0.2f))
                            scaleY = drag.scaleY / (1f - (v * 0.75f).fastCoerceIn(-0.2f, 0.2f))
                        },
                )
            }
            if (fits) Box(slot.then(drag.modifier))
        }
    }
}
