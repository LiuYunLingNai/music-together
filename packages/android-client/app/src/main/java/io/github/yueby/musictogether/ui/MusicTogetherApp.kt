package io.github.yueby.musictogether.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import io.github.yueby.musictogether.ui.designsystem.LocalGlassPanelCanGoBack
import io.github.yueby.musictogether.ui.designsystem.LocalGlassPanelClose
import io.github.yueby.musictogether.ui.designsystem.LocalInGlassPanel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import com.composables.icons.lucide.X
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.github.yueby.musictogether.ui.designsystem.LocalAppBlurEnabled
import io.github.yueby.musictogether.lyrics.lyricOffsetKey
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalPageGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import com.composables.icons.lucide.LocateFixed
import com.composables.icons.lucide.Lucide
import io.github.yueby.musictogether.ui.designsystem.AppBarIconButton
import io.github.yueby.musictogether.ui.designsystem.AppListPage
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.yueby.musictogether.ui.designsystem.AppPage
import io.github.yueby.musictogether.ui.designsystem.AppScaffold
import io.github.yueby.musictogether.ui.player.MinimizedPlayerBar
import io.github.yueby.musictogether.ui.player.PlayerMinimizeTransitionHost
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

@Composable
fun MusicTogetherApp(viewModel: MusicTogetherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val catalog by viewModel.catalogState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack = remember { navBackStackOf(AppRoute.Shell) }
    val navigator = remember(backStack) { AppNavigator(backStack, viewModel) }
    val roomId = state.room?.id
    var observedRoomId by remember { mutableStateOf(roomId) }
    var playerMinimized by rememberSaveable(roomId) { mutableStateOf(false) }
    val inRoomPlayer = roomId != null && !playerMinimized

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.setAppForeground(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.setAppForeground(false) }

    LaunchedEffect(state.error) {
        state.error?.let {
            viewModel.clearError()
            scope.launch { snackbarHostState.showSnackbar(it, duration = SnackbarDuration.Long) }
        }
    }
    LaunchedEffect(state.notice?.id) {
        state.notice?.let {
            viewModel.clearNotice()
            scope.launch {
                snackbarHostState.showSnackbar(
                    it.text,
                    duration = if (it.isError) SnackbarDuration.Long else SnackbarDuration.Short,
                )
            }
        }
    }
    LaunchedEffect(state.hapticFeedbackEnabled) {
        syncHapticFeedbackSetting(state.hapticFeedbackEnabled)
    }
    LaunchedEffect(roomId) {
        if (observedRoomId != roomId) {
            if (roomId != null) navigator.popToShell() else navigator.dropRoomRoutes()
            observedRoomId = roomId
        }
    }
    AppRouteLifecycleEffects(navigator, viewModel)

    CompositionLocalProvider(LocalAppNavigator provides navigator) {
        AppScaffold(snackbarHostState = snackbarHostState) { padding ->
            val hasDialog = state.bilibiliCollection.track != null || state.bilibiliMetadataMatch.track != null ||
                state.roomShare.visible || (state.playbackFailure?.visible == true && state.room != null)
            val dialogBackdrop = rememberAppBlurBackdrop(hasDialog && LocalPageGlassEnabled.current)
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().then(if (dialogBackdrop != null) Modifier.layerBackdrop(dialogBackdrop) else Modifier),
            ) {
                val ultraWide = useInlineSidePane(maxWidth, maxHeight)
                if (ultraWide) {
                    val activeRoute = backStack.lastOrNull() as? AppRoute
                    val hasDetail = activeRoute != null && activeRoute != AppRoute.Shell
                    var retainedDetail by remember { mutableStateOf<AppRoute?>(null) }
                    if (hasDetail) retainedDetail = activeRoute
                    // Keep the room stage full-bleed on ultra-wide: lobby details split inline,
                    // while secondary routes opened from inside the room open in a floating glass drawer.
                    val inlineDetail = hasDetail && !inRoomPlayer
                    val drawerDetail = hasDetail && inRoomPlayer
                    val paneWidth = (maxWidth * 0.40f).coerceIn(380.dp, 500.dp)
                    val animatedWidth by animateDpAsState(
                        targetValue = if (inlineDetail) paneWidth else 0.dp,
                        animationSpec = spring(dampingRatio = 1f, stiffness = 360f),
                        label = "ultraWideDetailWidth",
                    )
                    val safeAnimatedWidth = animatedWidth.coerceAtLeast(0.dp)
                    var drawerActive by remember { mutableStateOf(false) }
                    if (drawerDetail) drawerActive = true
                    val backPreview = remember { Animatable(0f) }
                    LaunchedEffect(hasDetail, safeAnimatedWidth, drawerActive) {
                        if (!hasDetail && safeAnimatedWidth == 0.dp && !drawerActive) {
                            retainedDetail = null
                            backPreview.snapTo(0f)
                        }
                    }
                    val stageBackdrop = rememberAppBlurBackdrop(
                        (drawerDetail || drawerActive) && LocalAppBlurEnabled.current && LocalPageGlassEnabled.current,
                    )
                    Box(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .then(if (stageBackdrop != null) Modifier.layerBackdrop(stageBackdrop) else Modifier),
                            ) {
                                AppShell(
                                    state = state,
                                    viewModel = viewModel,
                                    padding = padding,
                                    shellOnTop = true,
                                    ultraWide = true,
                                    playerMinimized = playerMinimized,
                                    onPlayerMinimizedChange = { playerMinimized = it },
                                    backEnabled = !hasDetail,
                                )
                            }
                            if (safeAnimatedWidth > 0.dp) {
                                val preview = backPreview.value
                                Box(
                                    Modifier.width(1.dp).fillMaxHeight()
                                        .background(MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f * (1f - preview))),
                                )
                                Box(
                                    Modifier.width(safeAnimatedWidth * (1f - preview * 0.25f)).fillMaxHeight().clipToBounds()
                                        .graphicsLayer {
                                            translationX = size.width * preview * 0.35f
                                            alpha = 1f - preview * 0.45f
                                        },
                                ) {
                                    retainedDetail?.let { detailRoute ->
                                        Box(Modifier.requiredWidth(paneWidth).fillMaxHeight()) {
                                            AppSecondaryRouteContent(detailRoute, state, catalog, viewModel, navigator)
                                        }
                                    }
                                }
                            }
                        }
                        // Registered after AppShell so Back closes the lobby split pane before resetting tabs/minimizing.
                        PredictiveBackHandler(enabled = inlineDetail) { progress ->
                            try {
                                progress.collect { event -> backPreview.snapTo(event.progress.coerceIn(0f, 1f)) }
                                backPreview.snapTo(0f)
                                navigator.pop()
                            } catch (cancelled: CancellationException) {
                                scope.launch { backPreview.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f)) }
                                throw cancelled
                            }
                        }
                        if (drawerDetail || drawerActive) {
                            val detailTitle = retainedDetail?.let { routeTitle(it) } ?: ""
                            CompositionLocalProvider(LocalPageBackdrop provides stageBackdrop) {
                                GlassSideDrawerOverlay(
                                    open = drawerDetail,
                                    title = detailTitle,
                                    minWidth = 380.dp,
                                    maxWidth = 500.dp,
                                    onDismiss = navigator::pop,
                                    onDismissFinished = {
                                        if (!drawerDetail) {
                                            drawerActive = false
                                            if (!hasDetail) retainedDetail = null
                                        }
                                    },
                                ) {
                                    retainedDetail?.let { detailRoute ->
                                        CompositionLocalProvider(
                                            LocalInGlassPanel provides true,
                                            LocalGlassPanelClose provides navigator::popToShell,
                                            LocalGlassPanelCanGoBack provides (backStack.size > 2),
                                        ) {
                                            AppSecondaryRouteContent(detailRoute, state, catalog, viewModel, navigator)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        onBack = navigator::pop,
                    ) {
                        entry<AppRoute.Shell> {
                            AppShell(
                                state = state,
                                viewModel = viewModel,
                                padding = padding,
                                shellOnTop = backStack.size <= 1,
                                ultraWide = false,
                                playerMinimized = playerMinimized,
                                onPlayerMinimizedChange = { playerMinimized = it },
                            )
                        }
                        entry<AppRoute.Search>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Search, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Recommendations>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Recommendations, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.PlaylistDetail>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.PlaylistDetail, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Artist>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
                            AppSecondaryRouteContent(route, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.UserPlaylist>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
                            AppSecondaryRouteContent(route, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.RoomInfo>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.RoomInfo, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Members>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Members, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Queue>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Queue, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Chat>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Chat, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.HotSongs>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.HotSongs, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Download>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Download, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.CreateRoom>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.CreateRoom, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.JoinRoom>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.JoinRoom, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.PlatformAccounts>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.PlatformAccounts, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Account>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Account, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Server>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Server, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Appearance>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Appearance, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.PlayerDisplay>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.PlayerDisplay, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.General>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.General, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Updates>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Updates, state, catalog, viewModel, navigator)
                        }
                        entry<AppRoute.Admin>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                            AppSecondaryRouteContent(AppRoute.Admin, state, catalog, viewModel, navigator)
                        }
                    }
                }
            }
            CompositionLocalProvider(LocalPageBackdrop provides dialogBackdrop) {
                BilibiliCollectionDialog(state.bilibiliCollection, viewModel)
                BilibiliMetadataDialog(state.bilibiliMetadataMatch, viewModel)
                RoomShareDialog(state.roomShare, viewModel)
                state.playbackFailure?.takeIf { it.visible && state.room != null }?.let { failure ->
                    PlaybackFailureDialog(
                        state = failure,
                        canRetry = viewModel.canControl() || failure.localOnly || state.room?.playState?.isPlaying == true,
                        canControl = viewModel.canControl(),
                        onDismiss = viewModel::dismissPlaybackFailure,
                        onRetry = { viewModel.retryPlaybackFailure() },
                        onDegrade = { viewModel.retryPlaybackFailure(degrade = true) },
                        onSwitchSource = viewModel::switchFailedPlaybackSource,
                        onSkip = viewModel::skipPlaybackFailure,
                    )
                }
            }
        }
    }
}

@Composable
private fun routeTitle(route: AppRoute): String = when (route) {
    AppRoute.Shell -> ""
    AppRoute.Search -> "搜索"
    AppRoute.Recommendations -> "推荐点歌"
    AppRoute.PlaylistDetail -> "歌单"
    is AppRoute.Artist -> "歌手"
    is AppRoute.UserPlaylist -> "歌单"
    AppRoute.RoomInfo -> "房间与同步"
    AppRoute.Members -> "房间成员"
    AppRoute.Queue -> "播放队列"
    AppRoute.Chat -> "聊天"
    AppRoute.HotSongs -> "热歌榜"
    AppRoute.Download -> "下载当前歌曲"
    AppRoute.CreateRoom -> "创建房间"
    AppRoute.JoinRoom -> "加入房间"
    AppRoute.PlatformAccounts -> "音乐平台账号"
    AppRoute.Account -> "账号与安全"
    AppRoute.Server -> "服务器连接"
    AppRoute.Appearance -> "外观与主题"
    AppRoute.PlayerDisplay -> "歌词与播放器"
    AppRoute.General -> "通用"
    AppRoute.Updates -> "应用更新"
    AppRoute.Admin -> "服务器管理"
}

@Composable
private fun AppSecondaryRouteContent(
    route: AppRoute,
    state: AppState,
    catalog: io.github.yueby.musictogether.model.CatalogState,
    viewModel: MusicTogetherViewModel,
    navigator: AppNavigator,
) {
    val backStack = navigator.backStack
    when (route) {
        AppRoute.Shell -> Unit
        AppRoute.Search -> SearchScreen(state, viewModel, onBack = navigator::pop, inPanel = LocalInGlassPanel.current)
        AppRoute.Recommendations -> AppListPage("推荐点歌", onBack = navigator::pop) { padding ->
            PersonalRecommendations(state, viewModel, padding)
        }
        AppRoute.PlaylistDetail -> {
            val playlist = state.platformHub.selectedPlaylist
            AppListPage(title = playlist?.name ?: "歌单", onBack = navigator::pop) { padding ->
                playlist?.let { PlaylistDetailPane(state, it, viewModel, padding) }
            }
        }
        is AppRoute.Artist -> AppListPage(title = catalog.artist?.artist?.name ?: "歌手", onBack = navigator::pop) { padding ->
            ArtistPane(state, viewModel, padding)
        }
        is AppRoute.UserPlaylist -> UserPlaylistScreen(
            id = route.id,
            state = state,
            viewModel = viewModel,
            onBack = { if (backStack.lastOrNull() == route) navigator.pop() },
        )
        AppRoute.RoomInfo -> AppListPage("房间与同步", onBack = navigator::pop) { RoomSettingsPane(state, viewModel, it) }
        AppRoute.Members -> state.room?.let { room ->
            AppListPage("房间成员 · ${room.users.size}", onBack = navigator::pop) { padding ->
                MembersPane(
                    room = room,
                    userId = state.userId,
                    canManageRoles = room.users.firstOrNull { it.id == state.userId }?.let { user ->
                        user.role == "owner" || user.isServerAdmin
                    } == true || state.accountProfile?.role == "admin",
                    onSetRole = viewModel::updateRoomMemberRole,
                    onKick = viewModel::kickRoomMember,
                    onUnban = viewModel::unbanRoomMember,
                    contentPadding = padding,
                )
            }
        }
        AppRoute.Queue -> state.room?.let { room ->
            val listState = rememberLazyListState()
            val scrollBehavior = MiuixScrollBehavior()
            val queueScope = rememberCoroutineScope()
            val currentIndex = room.queue.indexOfFirst { it.id == room.currentTrack?.id }
            AppListPage(
                title = "播放队列",
                onBack = navigator::pop,
                subtitle = "${room.queue.size} 首" + if (viewModel.canControl()) " · 长按拖动排序" else "",
                listState = listState,
                scrollBehavior = scrollBehavior,
                actions = {
                    AppBarIconButton(
                        enabled = currentIndex >= 0,
                        onClick = {
                            queueScope.launch {
                                listState.animateScrollToItem(currentIndex)
                                if (listState.canScrollBackward) {
                                    scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
                                }
                            }
                        },
                    ) { Icon(Lucide.LocateFixed, contentDescription = "定位当前播放") }
                    QueueClearAction(room, viewModel)
                },
            ) { padding ->
                QueuePane(room, viewModel, listState, contentPadding = padding, onDownloadCurrent = { navigator.open(AppRoute.Download) })
            }
        }
        AppRoute.Chat -> {
            DisposableEffect(Unit) {
                viewModel.setChatVisible(true)
                onDispose { viewModel.setChatVisible(false) }
            }
            val listState = rememberLazyListState()
            AppListPage("聊天", onBack = navigator::pop, listState = listState) { padding ->
                androidx.compose.runtime.key(state.selectedServerUrl, state.room?.id, state.userId) {
                    ChatPane(state.messages, state.userId, viewModel, listState, contentPadding = padding)
                }
            }
        }
        AppRoute.HotSongs -> HotSongsPane(state, viewModel, onBack = navigator::pop)
        AppRoute.Download -> AppPage("下载当前歌曲", onBack = navigator::pop) { MusicDownloadPane(state, viewModel) }
        AppRoute.CreateRoom -> AppPage("创建房间", onBack = navigator::pop) { CreateRoomForm(state, viewModel) }
        AppRoute.JoinRoom -> AppPage("加入房间", onBack = navigator::pop) { JoinRoomForm(state, viewModel) }
        AppRoute.PlatformAccounts -> AppPage("音乐平台账号", onBack = navigator::pop) { PlatformPane(state, viewModel) }
        AppRoute.Account -> AppPage("账号与安全", onBack = navigator::pop) { AccountSettingsPane(state, viewModel) }
        AppRoute.Server -> AppPage("服务器连接", onBack = navigator::pop) { ConnectionSettingsPane(state, viewModel) }
        AppRoute.Appearance -> AppListPage("外观与主题", onBack = navigator::pop) { AppearanceSettingsPage(state, viewModel, it) }
        AppRoute.PlayerDisplay -> AppListPage("歌词与播放器", onBack = navigator::pop) { PlayerSettingsPage(state.playerDisplaySettings, viewModel, it) }
        AppRoute.General -> AppListPage("通用", onBack = navigator::pop) { GeneralSettingsPage(state, viewModel, it) }
        AppRoute.Updates -> AppListPage("应用更新", onBack = navigator::pop) { AppUpdatePane(state, viewModel, it) }
        AppRoute.Admin -> {
            val isAdmin = state.accountProfile?.role == "admin"
            LaunchedEffect(isAdmin) { if (isAdmin) viewModel.loadAdminData() else navigator.pop() }
            AppPage("服务器管理", onBack = navigator::pop) { AdminManagementSection(state, viewModel) }
        }
    }
}

@Composable
private fun AppShell(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    padding: PaddingValues,
    shellOnTop: Boolean,
    ultraWide: Boolean = false,
    playerMinimized: Boolean = false,
    onPlayerMinimizedChange: (Boolean) -> Unit = {},
    backEnabled: Boolean = shellOnTop,
) {
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val room = state.room
    val navigator = LocalAppNavigator.current
    val showHome = room == null || playerMinimized
    var panel by rememberSaveable(state.serverUrl, room?.id) { mutableStateOf<RoomPanel?>(null) }
    var closing by remember(state.serverUrl, room?.id) { mutableStateOf(false) }
    val dismiss = { closing = true }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val openPanel: (AppRoute) -> Unit = { route ->
            if (ultraWide && showHome) {
                navigator.open(route)
            } else {
                val target = roomPanelFor(route, maxWidth, maxHeight)
                if (target == null) {
                    navigator.open(route)
                } else {
                    closing = false
                    panel = target
                }
            }
        }
        LaunchedEffect(shellOnTop, navigator.atShell, room?.id, maxWidth, maxHeight, ultraWide, showHome) {
            val current = panel ?: return@LaunchedEffect
            if (ultraWide && showHome) {
                panel = null
                if (!closing) navigator.open(current.route)
            } else if (!shellOnTop || !navigator.atShell || room == null) {
                panel = null
            } else if (roomPanelFor(current.route, maxWidth, maxHeight) == null) {
                panel = null
                if (!closing && navigator.atShell) navigator.open(current.route)
            }
        }
        val backdrop = rememberAppBlurBackdrop(
            panel != null && LocalAppBlurEnabled.current && LocalPageGlassEnabled.current,
        )
        PlayerMinimizeTransitionHost(
            roomId = room?.id,
            showHome = showHome,
            minimizedTarget = showHome && playerMinimized,
            modifier = Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            homeContent = {
                MainTabsScreen(
                    state = state,
                    contentPadding = padding,
                    viewModel = viewModel,
                    shellOnTop = shellOnTop && panel == null,
                    backEnabled = backEnabled && panel == null,
                    onOpenPlayer = room?.let { { onPlayerMinimizedChange(false) } },
                    bottomAccessory = room?.takeIf { playerMinimized }?.let { activeRoom ->
                        { blurBackdrop, collapse ->
                            val miniTrack = player.track ?: activeRoom.currentTrack
                            MinimizedPlayerBar(
                                track = miniTrack,
                                player = player,
                                onTogglePlayback = viewModel::togglePlayback,
                                onExpand = { onPlayerMinimizedChange(false) },
                                onOpenQueue = { openPanel(AppRoute.Queue) },
                                blurBackdrop = blurBackdrop,
                                collapse = collapse,
                                lyrics = state.lyrics,
                                lyricOffsetMs = lyricOffsetKey(miniTrack)?.let { state.lyricOffsets[it] } ?: 0,
                            )
                        }
                    },
                )
            },
            playerContent = {
                if (room != null) {
                    RoomScreen(
                        appState = state,
                        playing = player.controlPlaying,
                        outerPadding = padding,
                        viewModel = viewModel,
                        shellOnTop = shellOnTop && panel == null,
                        backEnabled = backEnabled && panel == null,
                        onMinimizePlayer = { onPlayerMinimizedChange(true) },
                        onOpenClassicRoute = openPanel,
                    )
                }
            },
        )
        val current = panel
        if (room != null && shellOnTop && navigator.atShell && current != null) {
            CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
                val queueListState = rememberLazyListState()
                val queueScope = rememberCoroutineScope()
                val currentQueueIndex = room.queue.indexOfFirst { it.id == room.currentTrack?.id }
                RoomPanelOverlay(
                    panel = current,
                    open = !closing,
                    onDismiss = dismiss,
                    onDismissFinished = { if (closing) panel = null },
                    sheetTitle = if (current == RoomPanel.Queue) "播放队列" else null,
                    sheetProgressiveBlur = current == RoomPanel.Queue,
                    sheetScrollOffset = if (current == RoomPanel.Queue) {
                        { if (queueListState.firstVisibleItemIndex > 0) 100f else queueListState.firstVisibleItemScrollOffset.toFloat() }
                    } else null,
                    sheetEndAction = if (current == RoomPanel.Queue) {
                        {
                            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                AppBarIconButton(
                                    onClick = { queueScope.launch { queueListState.animateScrollToItem(currentQueueIndex) } },
                                    enabled = currentQueueIndex >= 0,
                                    modifier = Modifier.size(48.dp),
                                ) { Icon(Lucide.LocateFixed, "定位当前播放") }
                                QueueClearAction(room, viewModel)
                            }
                        }
                    } else null,
                ) {
                    when (current) {
                        RoomPanel.Queue -> QueuePanelContent(
                            room = room,
                            viewModel = viewModel,
                            onDismiss = dismiss,
                            onDownloadCurrent = {
                                panel = null
                                navigator.open(AppRoute.Download)
                            },
                            listState = queueListState,
                        )
                        RoomPanel.Chat -> {
                            DisposableEffect(state.selectedServerUrl, room.id, state.userId) {
                                viewModel.setChatVisible(true)
                                onDispose { viewModel.setChatVisible(false) }
                            }
                            ChatPane(state.messages, state.userId, viewModel, rememberLazyListState(), onClose = dismiss)
                        }
                        RoomPanel.Search -> SearchScreen(state, viewModel, onBack = dismiss, inPanel = true)
                        RoomPanel.Recommendations -> Column(Modifier.fillMaxSize()) {
                            RoomPanelHeader(
                                title = current.title,
                                closeDescription = "关闭推荐点歌",
                                onDismiss = dismiss,
                            )
                            Box(Modifier.weight(1f)) { PersonalRecommendations(state, viewModel) }
                        }
                    }
                }
            }
        }
    }
}
