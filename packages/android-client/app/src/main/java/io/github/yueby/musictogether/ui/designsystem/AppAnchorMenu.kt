package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.Lucide
import io.github.yueby.musictogether.ui.designsystem.liquid.rememberCombinedBackdrop
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.ui.player.DropdownMenu
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal class AppMenuItem(
    val text: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val progress: Float? = null,
    val submenu: List<AppMenuItem> = emptyList(),
    val onClick: () -> Unit = {},
)

private class MenuOverlay(
    val owner: Any,
    val content: State<@Composable BoxScope.() -> Unit>,
    val glassEnabled: State<Boolean>,
)

private class AnchorMenuHostState {
    var overlay by mutableStateOf<MenuOverlay?>(null)
}

private val LocalAnchorMenuHost = staticCompositionLocalOf<AnchorMenuHostState?> { null }

@Composable
internal fun AppAnchorMenuHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val host = remember { AnchorMenuHostState() }
    Box(modifier) {
        CompositionLocalProvider(LocalAnchorMenuHost provides host, content = content)
        // Retain the last menu through its own exit animation, outside all recording/clipping layers.
        host.overlay?.takeIf { it.glassEnabled.value }?.let { menu ->
            key(menu.owner) { menu.content.value.invoke(this) }
        }
    }
}

@Composable
internal fun AppAnchorMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.Unspecified,
    items: MutableList<AppMenuItem>.() -> Unit,
) {
    val onDismissRequest = { onExpandedChange(false) }
    val host = LocalAnchorMenuHost.current
    val backdrop = LocalPageBackdrop.current
    val glass = host != null && backdrop != null && LocalPageGlassEnabled.current &&
        (!LocalAppWindowSheet.current || LocalInSheetGlassHost.current)
    val anchor = rememberGlassPopupAnchor()
    val supportsSubmenu = LocalNavigationEventDispatcherOwner.current != null
    val owner = remember { Any() }
    val tint = iconTint.takeIf { it != Color.Unspecified } ?: LocalContentColor.current
    val iconContent: @Composable () -> Unit = {
        val bounds = if (glass) Modifier.glassPopupAnchorContent(anchor) else Modifier
        Icon(icon, contentDescription, bounds, tint = tint)
    }
    val overlay = rememberUpdatedState<@Composable BoxScope.() -> Unit> {
        // The host attaches on demand. Start collapsed even on the first opening.
        var show by remember { mutableStateOf(false) }
        LaunchedEffect(expanded) { show = expanded }
        val menuItems = remember(items, supportsSubmenu) {
            buildList(items).let { if (supportsSubmenu) it else it.flatMap(::directMenuItems) }
        }
        var submenu by remember { mutableStateOf<AppMenuItem?>(null) }
        var submenuOpen by remember { mutableStateOf(false) }
        var submenuBounds by remember { mutableStateOf(Rect.Zero) }
        LaunchedEffect(expanded) { if (!expanded) submenuOpen = false }
        val primaryLayer = if (submenu != null) rememberLayerBackdrop() else null
        val secondaryBackdrop = if (backdrop != null && primaryLayer != null) {
            rememberCombinedBackdrop(backdrop, primaryLayer)
        } else {
            backdrop
        }
        val density = LocalDensity.current
        Box(Modifier.matchParentSize().then(if (primaryLayer != null) Modifier.layerBackdrop(primaryLayer) else Modifier)) {
            GlassTransformPopup(
                show = show,
                onDismissRequest = {
                    if (submenuOpen) submenuOpen = false else onDismissRequest()
                },
                anchor = anchor,
                backdrop = backdrop,
                anchorContent = { Icon(icon, null, tint = tint) },
                stacked = submenuOpen,
            ) {
                menuItems.forEach { item ->
                    val hasSubmenu = item.submenu.isNotEmpty()
                    val rowBounds = remember { MenuRowBounds() }
                    GlassPopupItem(
                        text = item.text,
                        icon = item.icon,
                        summary = item.progress?.let { pct ->
                            "${(pct * 100).toInt().coerceIn(0, 100)}%".takeUnless { item.text.contains(it) }
                        },
                        enabled = item.enabled,
                        showArrow = hasSubmenu,
                        arrowRotation = { if (submenu?.text == item.text && submenuOpen) 90f * (1f - anchor.secondaryBackProgress) else 0f },
                        contentColor = menuItemColor(item),
                        modifier = Modifier.heightIn(min = 48.dp).then(
                            if (hasSubmenu) Modifier.onGloballyPositioned { rowBounds.rect = it.boundsInWindow() } else Modifier,
                        ),
                        onClick = {
                            if (hasSubmenu) {
                                if (submenu == null && !rowBounds.rect.isEmpty) {
                                    submenuBounds = rowBounds.rect
                                    submenu = item
                                    submenuOpen = true
                                }
                            } else {
                                onDismissRequest()
                                item.onClick()
                            }
                        },
                    )
                }
            }
        }
        submenu?.let { parent ->
            GlassSecondaryPopup(
                show = show && submenuOpen,
                onDismissRequest = { submenuOpen = false },
                anchorBounds = submenuBounds,
                backdrop = secondaryBackdrop,
                materialAnchor = anchor,
                sizing = GlassPopupSizing(minWidth = with(density) { submenuBounds.width.toDp() }),
                onDismissFinished = { submenu = null },
            ) {
                GlassPopupItem(parent.text, onClick = { submenuOpen = false }, icon = Lucide.ChevronLeft)
                parent.submenu.forEach { item ->
                    GlassPopupItem(
                        text = item.text,
                        onClick = {
                            submenuOpen = false
                            onDismissRequest()
                            item.onClick()
                        },
                        icon = item.icon,
                        enabled = item.enabled,
                        contentColor = menuItemColor(item),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
    val glassEnabled = rememberUpdatedState(glass)
    SideEffect {
        if (host != null && glass && expanded && host.overlay?.owner !== owner) {
            host.overlay = MenuOverlay(owner, overlay, glassEnabled)
        }
    }
    DisposableEffect(host, owner) {
        onDispose {
            if (host?.overlay?.owner === owner) host.overlay = null
        }
    }
    Box(modifier) {
        val buttonModifier = if (glass) Modifier.glassPopupAnchor(anchor, cornerRadius = 24.dp) else Modifier
        if (LocalInGlassTopBar.current) {
            AppBarIconButton(onClick = { onExpandedChange(true) }, modifier = buttonModifier, content = iconContent)
        } else {
            IconButton(onClick = { onExpandedChange(true) }, modifier = buttonModifier.size(48.dp), content = iconContent)
        }
        if (!glass) {
            DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
                remember(items) { buildList(items).flatMap(::directMenuItems) }
                    .forEach { MenuFallbackItem(it, onDismissRequest) }
            }
        }
    }
}

private class MenuRowBounds(var rect: Rect = Rect.Zero)

private fun directMenuItems(item: AppMenuItem): List<AppMenuItem> = item.submenu.ifEmpty { listOf(item) }

@Composable
private fun menuItemColor(item: AppMenuItem): Color =
    if (item.destructive) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceContainer

@Composable
private fun MenuFallbackItem(item: AppMenuItem, onDismissRequest: () -> Unit) {
    val color = menuItemColor(item)
    BasicComponent(
        // BasicComponent omits its click target when disabled; keep taps inside the popup.
        modifier = Modifier.fillMaxWidth().then(if (item.enabled) Modifier else Modifier.clickable(enabled = false) {}),
        startAction = {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (item.progress != null) {
                    CircularProgressIndicator(progress = item.progress, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(item.icon, null, tint = color)
                }
            }
        },
        insideMargin = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        onClick = { onDismissRequest(); item.onClick() },
        enabled = item.enabled,
    ) {
        Text(item.text, color = color)
    }
}
