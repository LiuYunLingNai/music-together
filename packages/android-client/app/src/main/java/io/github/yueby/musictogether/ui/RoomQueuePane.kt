package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.material.GlassDefaults
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.SideEffect
import io.github.yueby.musictogether.ui.designsystem.LocalAppIsDark
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.glass.glassPanel
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.LocateFixed
import com.composables.icons.lucide.X
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenuHost
import io.github.yueby.musictogether.ui.designsystem.AppModalBottomSheet
import io.github.yueby.musictogether.ui.designsystem.LocalAppWindowSheet
import io.github.yueby.musictogether.ui.designsystem.LocalHeaderBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalInGlassPanel
import io.github.yueby.musictogether.ui.designsystem.LocalInGlassSurface
import io.github.yueby.musictogether.ui.designsystem.LocalInGlassTopBar
import io.github.yueby.musictogether.ui.designsystem.LocalInSheetGlassHost
import io.github.yueby.musictogether.ui.designsystem.LocalPageGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.appOverlaySurfaceColor
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalAppSheetHeaderPadding
import io.github.yueby.musictogether.ui.designsystem.LocalInPhoneBottomSheet
import top.yukonga.miuix.kmp.blur.layerBackdrop
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowUpToLine
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.ArrowDown
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.GripVertical
import com.composables.icons.lucide.Lucide
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.github.yueby.musictogether.R
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Trash2
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import io.github.yueby.musictogether.ui.designsystem.AppSwipeAction
import io.github.yueby.musictogether.ui.designsystem.AppSwipeActionRow
import io.github.yueby.musictogether.ui.designsystem.AppBarIconButton
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

internal fun <T> List<T>.moveQueueItem(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

@Composable
internal fun QueuePanelContent(
    room: RoomState,
    viewModel: MusicTogetherViewModel,
    onDismiss: () -> Unit,
    onDownloadCurrent: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val inBottomSheet = LocalInPhoneBottomSheet.current
    val headerPadding = LocalAppSheetHeaderPadding.current
    Column(Modifier.fillMaxSize()) {
        if (!inBottomSheet) {
            QueuePanelHeader(room, viewModel.canControl(), listState, onDismiss) { QueueClearAction(room, viewModel) }
        }
        Box(Modifier.weight(1f)) {
            QueuePane(
                room = room,
                viewModel = viewModel,
                listState = listState,
                contentPadding = headerPadding,
                onDownloadCurrent = onDownloadCurrent,
            )
        }
    }
}

@Composable
internal fun RoomPanelHeader(
    title: String,
    closeDescription: String,
    onDismiss: () -> Unit,
    onBack: (() -> Unit)? = null,
    icon: ImageVector? = null,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(
                start = if (onBack != null) 8.dp else 20.dp,
                end = 8.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            onBack?.let { back ->
                AppBarIconButton(onClick = back, modifier = Modifier.size(48.dp)) {
                    Icon(Lucide.ArrowLeft, "返回")
                }
            }
            icon?.let {
                Icon(it, contentDescription = null, modifier = Modifier.size(18.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                actions()
                AppBarIconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Lucide.X, closeDescription)
                }
            }
        }
        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f))
    }
}

@Composable
internal fun QueuePanelHeader(
    room: RoomState,
    canControl: Boolean,
    listState: LazyListState,
    onDismiss: () -> Unit,
    clearAction: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentIndex = room.queue.indexOfFirst { it.id == room.currentTrack?.id }
    RoomPanelHeader(
        title = "播放队列",
        subtitle = "${room.queue.size} 首" + if (canControl) " · 长按拖动排序" else "",
        closeDescription = "关闭播放队列",
        onDismiss = onDismiss,
        actions = {
            AppBarIconButton(
                onClick = { scope.launch { listState.animateScrollToItem(currentIndex) } },
                enabled = currentIndex >= 0,
                modifier = Modifier.size(48.dp),
            ) { Icon(Lucide.LocateFixed, "定位当前播放") }
            clearAction()
        },
    )
}

internal enum class RoomPanel(val route: AppRoute, val title: String, val minWidth: Dp, val maxWidth: Dp) {
    Queue(AppRoute.Queue, "播放队列", 320.dp, 440.dp),
    Chat(AppRoute.Chat, "聊天", 360.dp, 460.dp),
    Search(AppRoute.Search, "搜索", 440.dp, 620.dp),
    Recommendations(AppRoute.Recommendations, "推荐点歌", 420.dp, 560.dp);

    fun widthFor(available: Dp): Dp =
        (available * 0.5f).coerceIn(minWidth, maxWidth).coerceAtMost((available - 24.dp).coerceAtLeast(0.dp))
}

internal fun useSideQueue(width: Dp, height: Dp): Boolean = width >= 560.dp && width > height

internal fun useInlineSidePane(width: Dp, height: Dp): Boolean = width >= 1000.dp && width > height

internal fun roomPanelFor(route: AppRoute, width: Dp, height: Dp): RoomPanel? {
    if (route == AppRoute.Queue) return RoomPanel.Queue
    if (!useSideQueue(width, height)) return null
    return RoomPanel.entries.firstOrNull { it.route == route && width >= it.minWidth + 200.dp }
}

@Composable
internal fun RoomPanelOverlay(
    open: Boolean,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    panel: RoomPanel,
    sheetTitle: String? = null,
    sheetEndAction: (@Composable () -> Unit)? = null,
    sheetProgressiveBlur: Boolean = false,
    sheetScrollOffset: (() -> Float)? = null,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (panel == RoomPanel.Queue && !useSideQueue(maxWidth, maxHeight)) {
            val panelHeight = maxHeight * 0.72f
            AppModalBottomSheet(
                show = open,
                title = sheetTitle,
                endAction = sheetEndAction,
                progressiveBlur = sheetProgressiveBlur,
                scrollOffset = sheetScrollOffset,
                onDismissRequest = onDismiss,
                onDismissFinished = onDismissFinished,
            ) {
                CompositionLocalProvider(LocalInPhoneBottomSheet provides true) {
                    Box(Modifier.fillMaxWidth().height(panelHeight).semantics { paneTitle = panel.title }) { content() }
                }
            }
        } else {
            GlassSideDrawerOverlay(
                open = open,
                title = panel.title,
                minWidth = panel.minWidth,
                maxWidth = panel.maxWidth,
                onDismiss = onDismiss,
                onDismissFinished = onDismissFinished,
                content = content,
            )
        }
    }
}

@Composable
internal fun GlassSideDrawerOverlay(
    open: Boolean,
    title: String,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    minWidth: Dp = 360.dp,
    maxWidth: Dp = 480.dp,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalPageBackdrop.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dim = if (LocalAppIsDark.current) 0.32f else 0.22f
        SideEffect { window?.setDimAmount(dim) }
        val visible = remember { MutableTransitionState(false) }
        visible.targetState = open
        LaunchedEffect(open, visible.isIdle) {
            if (!open && visible.isIdle) onDismissFinished()
        }
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime)),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val width = (this.maxWidth * 0.5f).coerceIn(minWidth, maxWidth).coerceAtMost((this.maxWidth - 24.dp).coerceAtLeast(0.dp))
            val height = (maxHeight - 24.dp).coerceIn(0.dp, 680.dp)
            Box(Modifier.fillMaxSize().clearAndSetSemantics { }.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ))
            AnimatedVisibility(
                visibleState = visible,
                enter = slideInHorizontally(tween(310)) { it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(210)) { it } + fadeOut(tween(170)),
            ) {
                val shape = remember { GlassShape(24.dp) }
                val surface = Modifier.clip(shape).background(appOverlaySurfaceColor())
                val glassEnabled = backdrop != null && LocalPageGlassEnabled.current
                val material = if (backdrop != null) {
                    Modifier.glassPanel(
                        backdrop = backdrop,
                        shape = shape,
                        style = GlassDefaults.style(LocalAppIsDark.current),
                        material = GlassBottomSheetDefaults.material(),
                        stroke = GlassBottomSheetDefaults.stroke(),
                        fallback = surface,
                    ).background(
                        MiuixTheme.colorScheme.surfaceContainer.copy(alpha = if (LocalAppIsDark.current) 0.58f else 0.24f),
                        shape,
                    )
                } else surface
                val panelBodyBackdrop = rememberAppBlurBackdrop(glassEnabled, backgroundColor = Color.Transparent)
                Box(
                    Modifier.padding(end = 12.dp).size(width, height)
                        .pointerInput(Unit) {
                            awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                        }
                        .semantics { paneTitle = title }
                        .then(material).clip(shape),
                ) {
                    AppAnchorMenuHost(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.fillMaxSize()
                                .then(if (panelBodyBackdrop != null) Modifier.layerBackdrop(panelBodyBackdrop) else Modifier),
                        ) {
                            CompositionLocalProvider(
                                LocalAppWindowSheet provides true,
                                LocalInSheetGlassHost provides (panelBodyBackdrop != null),
                                LocalInGlassSurface provides (backdrop != null),
                                LocalInGlassTopBar provides glassEnabled,
                                LocalPageBackdrop provides panelBodyBackdrop,
                                LocalHeaderBackdrop provides panelBodyBackdrop,
                            ) { content() }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun QueuePane(
    room: RoomState,
    viewModel: MusicTogetherViewModel,
    listState: LazyListState,
    contentPadding: PaddingValues = PaddingValues(),
    onDownloadCurrent: (() -> Unit)? = null,
) {
    val queueIcon = ImageVector.vectorResource(R.drawable.ic_music_queue_music)
    if (room.queue.isEmpty()) {
        AppEmptyState(
            icon = queueIcon,
            title = "队列还是空的",
            modifier = Modifier.padding(top = contentPadding.calculateTopPadding()),
            summary = "去发现页搜索，或从歌单里点歌",
        )
        return
    }
    val canControl = viewModel.canControl()
    // Dragging needs stable unique keys; a queue with repeated ids falls back to a static list.
    val uniqueIds = remember(room.queue) { room.queue.mapTo(HashSet()) { it.id }.size == room.queue.size }
    val canReorder = canControl && uniqueIds
    // Only preview a drag against the snapshot it started on. Server updates invalidate it.
    var snapshot by remember(room.id, canReorder) { mutableStateOf<List<Track>?>(null) }
    var preview by remember(room.id, canReorder) { mutableStateOf<List<Track>?>(null) }
    val order = if (snapshot == room.queue) preview ?: room.queue else room.queue
    val currentIndex = order.indexOfFirst { it.id == room.currentTrack?.id }
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        if (snapshot == room.queue) preview = preview?.moveQueueItem(from.index, to.index)
    }
    val listPadding = PaddingValues(
        top = contentPadding.calculateTopPadding() + 4.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollBar(state = listState, trackPadding = listPadding)
            .overScrollVertical(),
        state = listState,
        contentPadding = listPadding,
    ) {
        itemsIndexed(order, key = { index, track -> if (uniqueIds) track.id else "${track.id}:$index" }) { index, track ->
            ReorderableItem(
                state = reorderState,
                key = if (uniqueIds) track.id else "${track.id}:$index",
                enabled = canReorder,
            ) { dragging ->
                val isCurrent = index == currentIndex
                fun move(delta: Int) {
                    val from = room.queue.indexOfFirst { it.id == track.id }
                    viewModel.reorderQueue(room.id, room.queue, room.queue.moveQueueItem(from, from + delta))
                }
                QueueTrackRow(
                    track = track,
                    current = isCurrent,
                    indicator = {
                        QueuePlaybackIndicator(track.id, viewModel.playerState, listState, index)
                    },
                    onMoveUp = if (canReorder && snapshot == null && index > 0) ({ move(-1) }) else null,
                    onMoveDown = if (canReorder && snapshot == null && index < order.lastIndex) ({ move(1) }) else null,
                    dragging = dragging,
                    canControl = canControl,
                    canReorder = canReorder,
                    modifier = if (canReorder) {
                        Modifier.longPressDraggableHandle(
                            onDragStarted = {
                                snapshot = room.queue
                                preview = room.queue
                            },
                            onDragStopped = {
                                val original = snapshot
                                val result = preview
                                snapshot = null
                                preview = null
                                if (original != null && result != null) viewModel.reorderQueue(room.id, original, result)
                            },
                        )
                    } else {
                        Modifier
                    },
                    onPlay = { viewModel.playTrack(track) },
                    onPin = { viewModel.pinTrack(track) },
                    onRemove = { viewModel.removeTrack(track) },
                    onDownload = {
                        if (isCurrent && onDownloadCurrent != null) onDownloadCurrent() else viewModel.downloadTrack(track)
                    },
                    onReselectMetadata = track.takeIf { it.source == "bilibili" }?.let { video ->
                        { viewModel.reselectBilibiliMetadata(video) }
                    },
                )
            }
        }
    }
}

@Composable
internal fun QueueTrackRow(
    track: Track,
    current: Boolean,
    indicator: @Composable () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    dragging: Boolean,
    canControl: Boolean,
    canReorder: Boolean,
    modifier: Modifier = Modifier,
    onPlay: () -> Unit,
    onPin: () -> Unit,
    onRemove: () -> Unit,
    onDownload: () -> Unit,
    onReselectMetadata: (() -> Unit)?,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val playIcon = ImageVector.vectorResource(R.drawable.ic_music_play_arrow)
    val primary = MiuixTheme.colorScheme.primary
    val lift by animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "queue-row-lift",
    )
    val container = when {
        dragging -> MiuixTheme.colorScheme.surfaceContainerHigh
        current -> primary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val swipeActions = if (canControl && !dragging) {
        buildList {
            if (!current) {
                add(AppSwipeAction("置顶", Lucide.ArrowUpToLine, primary, onClick = onPin))
            }
            add(AppSwipeAction("移除", Lucide.Trash2, MiuixTheme.colorScheme.error, onClick = onRemove))
        }
    } else {
        emptyList()
    }
    AppSwipeActionRow(actions = swipeActions) {
        BasicComponent(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 1f + 0.02f * lift
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(16.dp))
                .background(container),
        startAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (canReorder) {
                    Box(
                        modifier = Modifier.size(48.dp).then(modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Lucide.GripVertical,
                            contentDescription = "长按拖动排序",
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                TrackCover(
                    track = track,
                    size = 48.dp,
                    cornerRadius = io.github.yueby.musictogether.ui.designsystem.AppRadii.CoverMedium,
                )
            }
        },
        endActions = {
            if (current) {
                Box(Modifier.size(width = 24.dp, height = 48.dp), contentAlignment = Alignment.Center) {
                    indicator()
                }
            }
            AppAnchorMenu(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                icon = Lucide.EllipsisVertical,
                contentDescription = "队列操作",
                iconTint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            ) {
                add(AppMenuItem(if (canControl) "播放" else "投票播放", playIcon, enabled = !current, onClick = onPlay))
                onReselectMetadata?.let { add(AppMenuItem("重选歌词和封面", Lucide.RefreshCw, onClick = it)) }
                if (canControl) {
                    add(AppMenuItem("置顶到当前播放下方", Lucide.ArrowUpToLine, enabled = !current, onClick = onPin))
                }
                onMoveUp?.let { add(AppMenuItem("上移一位", Lucide.ArrowUp, onClick = it)) }
                onMoveDown?.let { add(AppMenuItem("下移一位", Lucide.ArrowDown, onClick = it)) }
                add(AppMenuItem("下载", Lucide.Download, onClick = onDownload))
                add(AppMenuItem(if (canControl) "移除" else "投票移除", Lucide.Trash2, destructive = true, onClick = onRemove))
            }
        },
        // Align drag handle / cover at 20dp left and menu icon at 20dp right to match RoomPanelHeader edges.
        insideMargin = PaddingValues(start = if (canReorder) 0.dp else 14.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
        onClick = rememberHapticClick { menuOpen = true },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                track.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = if (current) primary else MiuixTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TrackPlatformBadge(track.source)
                Text(
                    listOfNotNull(
                        track.artist.joinToString(" / ").takeIf { it.isNotBlank() },
                        track.requestedBy?.let { "$it 点歌" },
                    ).joinToString(" · "),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
    }
}

@Composable
internal fun QueueClearAction(room: RoomState, viewModel: MusicTogetherViewModel) {
    var confirm by remember { mutableStateOf(false) }
    if (!viewModel.canClearQueue() || room.queue.isEmpty()) return
    AppBarIconButton(onClick = { confirm = true }, modifier = Modifier.size(48.dp)) {
        Icon(Lucide.Trash2, contentDescription = "清空播放队列")
    }
    if (confirm) {
        AppDialog(
            title = "清空播放队列",
            onDismissRequest = { confirm = false },
            confirmText = "清空",
            destructive = true,
            onConfirm = {
                confirm = false
                viewModel.clearQueue()
            },
        ) {
            Text(
                "将移除队列中的 ${room.queue.size} 首歌曲，此操作无法撤销。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
