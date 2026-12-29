package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.yueby.musictogether.ui.designsystem.liquid.DampedDragAnimation
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yueby.musictogether.model.BottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.LocalBottomBarStyle
import io.github.yueby.musictogether.ui.designsystem.liquid.liquidGlassSurface
import io.github.yueby.musictogether.ui.designsystem.liquid.liquidNavigationIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassDefaults
import io.github.yueby.musictogether.ui.designsystem.LocalAppIsDark
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    val colors = MiuixTheme.colorScheme
    val shape = remember { GlassShape(34.dp) }
    val plain = Modifier.background(colors.surfaceContainer, shape)
    val surface = when {
        style == BottomBarStyle.Floating -> Modifier.liquidGlassSurface(backdrop, shape)
        style == BottomBarStyle.Glass && backdrop != null -> Modifier.glassPanel(
            backdrop = backdrop,
            shape = shape,
            style = GlassDefaults.style(LocalAppIsDark.current),
            material = GlassNavigationBarDefaults.material(),
            stroke = GlassNavigationBarDefaults.stroke(),
            fallback = plain,
        )
        else -> plain
    }
    val rowHeight = with(LocalDensity.current) { maxOf(56.dp, 22.sp.toDp() + 16.dp) }
    val tabs = LobbyTab.entries
    val clicks = tabs.map { tab -> rememberHapticClick { onTabSelected(tab) } }
    val currentClicks by rememberUpdatedState(clicks)
    val currentTab by rememberUpdatedState(selectedTab)
    val scope = rememberCoroutineScope()
    val drag = remember(scope) {
        var target = selectedTab.ordinal.toFloat()
        DampedDragAnimation(
            animationScope = scope,
            initialValue = target,
            valueRange = 0f..tabs.lastIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.06f,
            onDragStarted = { target = currentTab.ordinal.toFloat() },
            onDrag = { size, delta ->
                target = (target + delta.y / size.height.coerceAtLeast(1)).coerceIn(valueRange)
                updateValue(target)
            },
            onDragStopped = {
                val index = target.roundToInt()
                if (index == currentTab.ordinal) updateValue(index.toFloat())
                currentClicks[index]()
            },
            onDragCancelled = { updateValue(currentTab.ordinal.toFloat()) },
        )
    }
    LaunchedEffect(selectedTab) {
        if (drag.targetValue != selectedTab.ordinal.toFloat()) drag.animateToValue(selectedTab.ordinal.toFloat())
    }
    val width = lerp(expandedWidth, LobbyNavigationDefaults.RailCollapsedWidth, collapse)
    BoxWithConstraints(modifier.padding(LobbyNavigationDefaults.RailMargin)) {
        val fits = maxHeight >= rowHeight * tabs.size + 12.dp
        val scroll = rememberScrollState()
        val slot = Modifier.offset { IntOffset(0, (drag.value * rowHeight.roundToPx()).roundToInt()) }
            .fillMaxWidth().height(rowHeight)
        val scrollable = if (fits) Modifier else Modifier.verticalScroll(scroll)
        Box(Modifier.width(width).then(surface).clip(shape).then(scrollable).padding(6.dp)) {
            val indicator = when (style) {
                BottomBarStyle.Floating -> Modifier.liquidNavigationIndicator(backdrop, { drag.pressProgress })
                BottomBarStyle.Glass -> Modifier.background(
                    if (drag.pressProgress > 0.5f) GlassNavigationBarDefaults.indicatorPressedColor() else GlassNavigationBarDefaults.indicatorColor(),
                    CircleShape,
                )
                BottomBarStyle.Standard -> Modifier.background(colors.primary.copy(alpha = 0.12f), CircleShape)
            }
            Box(slot.graphicsLayer {
                scaleX = drag.scaleX
                scaleY = drag.scaleY
            }.then(indicator))
            Column(Modifier.selectableGroup()) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    val tint = if (selected) colors.primary else colors.onSurface
                    Row(
                        Modifier.fillMaxWidth().height(rowHeight).clip(CircleShape)
                            .semantics { contentDescription = tab.label }
                            .selectable(selected = selected, role = Role.Tab, onClick = clicks[tab.ordinal])
                            .padding(start = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(tab.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = tint)
                        if (collapse < 0.7f) {
                            Text(
                                tab.label,
                                modifier = Modifier.graphicsLayer { alpha = (1f - collapse / 0.7f).coerceIn(0f, 1f) }
                                    .padding(start = 10.dp).requiredWidth(expandedWidth - 72.dp),
                                color = tint, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (fits) Box(slot.then(drag.modifier))
        }
    }
}
