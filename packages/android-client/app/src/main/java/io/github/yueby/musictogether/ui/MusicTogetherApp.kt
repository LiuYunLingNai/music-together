package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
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
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize().then(if (dialogBackdrop != null) Modifier.layerBackdrop(dialogBackdrop) else Modifier),
                onBack = navigator::pop,
            ) {
                entry<AppRoute.Shell> {
                    AppShell(state, viewModel, padding, shellOnTop = backStack.size <= 1)
                }
                entry<AppRoute.Search>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    SearchScreen(state, viewModel, onBack = navigator::pop)
                }
                entry<AppRoute.Recommendations>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("推荐点歌", onBack = navigator::pop) { PersonalRecommendations(state, viewModel) }
                }
                entry<AppRoute.PlaylistDetail>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    val playlist = state.platformHub.selectedPlaylist
                    AppListPage(title = playlist?.name ?: "歌单", onBack = navigator::pop) { padding ->
                        playlist?.let { PlaylistDetailPane(state, it, viewModel, padding) }
                    }
                }
                entry<AppRoute.Artist>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage(title = catalog.artist?.artist?.name ?: "歌手", onBack = navigator::pop) { padding ->
                        ArtistPane(state, viewModel, padding)
                    }
                }
                entry<AppRoute.UserPlaylist>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
                    UserPlaylistScreen(
                        id = route.id,
                        state = state,
                        viewModel = viewModel,
                        onBack = { if (backStack.lastOrNull() == route) navigator.pop() },
                    )
                }
                entry<AppRoute.RoomInfo>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage("房间与同步", onBack = navigator::pop) { RoomSettingsPane(state, viewModel, it) }
                }
                entry<AppRoute.Members>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    state.room?.let { room ->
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
                }
                entry<AppRoute.Queue>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    state.room?.let { room ->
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
                }
                entry<AppRoute.Chat>(swipeDismiss = NavSwipeDirection.LeftToRight) {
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
                entry<AppRoute.HotSongs>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    HotSongsPane(state, viewModel, onBack = navigator::pop)
                }
                entry<AppRoute.Download>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("下载当前歌曲", onBack = navigator::pop) { MusicDownloadPane(state, viewModel) }
                }
                entry<AppRoute.CreateRoom>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("创建房间", onBack = navigator::pop) { CreateRoomForm(state, viewModel) }
                }
                entry<AppRoute.JoinRoom>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("加入房间", onBack = navigator::pop) { JoinRoomForm(state, viewModel) }
                }
                entry<AppRoute.PlatformAccounts>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("音乐平台账号", onBack = navigator::pop) { PlatformPane(state, viewModel) }
                }
                entry<AppRoute.Account>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("账号与安全", onBack = navigator::pop) { AccountSettingsPane(state, viewModel) }
                }
                entry<AppRoute.Server>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppPage("服务器连接", onBack = navigator::pop) { ConnectionSettingsPane(state, viewModel) }
                }
                entry<AppRoute.Appearance>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage("外观与主题", onBack = navigator::pop) { AppearanceSettingsPage(state, viewModel, it) }
                }
                entry<AppRoute.PlayerDisplay>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage("歌词与播放器", onBack = navigator::pop) { PlayerSettingsPage(state.playerDisplaySettings, viewModel, it) }
                }
                entry<AppRoute.General>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage("通用", onBack = navigator::pop) { GeneralSettingsPage(state, viewModel, it) }
                }
                entry<AppRoute.Updates>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    AppListPage("应用更新", onBack = navigator::pop) { AppUpdatePane(state, viewModel, it) }
                }
                entry<AppRoute.Admin>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    val isAdmin = state.accountProfile?.role == "admin"
                    LaunchedEffect(isAdmin) { if (isAdmin) viewModel.loadAdminData() else navigator.pop() }
                    AppPage("服务器管理", onBack = navigator::pop) { AdminManagementSection(state, viewModel) }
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
private fun AppShell(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    padding: PaddingValues,
    shellOnTop: Boolean,
) {
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val room = state.room
    val navigator = LocalAppNavigator.current
    var playerMinimized by rememberSaveable(room?.id) { mutableStateOf(false) }
    val showHome = room == null || playerMinimized
    var panel by rememberSaveable(state.serverUrl, room?.id) { mutableStateOf<RoomPanel?>(null) }
    var closing by remember(state.serverUrl, room?.id) { mutableStateOf(false) }
    val dismiss = { closing = true }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val openPanel: (AppRoute) -> Unit = { route ->
            val target = roomPanelFor(route, maxWidth, maxHeight)
            if (target == null) {
                navigator.open(route)
            } else {
                closing = false
                panel = target
            }
        }
        LaunchedEffect(shellOnTop, navigator.atShell, room?.id, maxWidth, maxHeight) {
            val current = panel ?: return@LaunchedEffect
            if (!shellOnTop || !navigator.atShell || room == null) {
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
                    onOpenPlayer = room?.let { { playerMinimized = false } },
                    bottomAccessory = room?.takeIf { playerMinimized }?.let { activeRoom ->
                        { blurBackdrop, collapse ->
                            val miniTrack = player.track ?: activeRoom.currentTrack
                            MinimizedPlayerBar(
                                track = miniTrack,
                                player = player,
                                onTogglePlayback = viewModel::togglePlayback,
                                onExpand = { playerMinimized = false },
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
                        playing = player.playing,
                        outerPadding = padding,
                        viewModel = viewModel,
                        shellOnTop = shellOnTop && panel == null,
                        onMinimizePlayer = { playerMinimized = true },
                        onOpenClassicRoute = openPanel,
                    )
                }
            },
        )
        val current = panel
        if (room != null && shellOnTop && navigator.atShell && current != null) {
            CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
                RoomPanelOverlay(
                    panel = current,
                    open = !closing,
                    onDismiss = dismiss,
                    onDismissFinished = { if (closing) panel = null },
                ) {
                    when (current) {
                        RoomPanel.Queue -> QueuePanelContent(room, viewModel, dismiss) {
                            panel = null
                            navigator.open(AppRoute.Download)
                        }
                        RoomPanel.Chat -> {
                            DisposableEffect(state.selectedServerUrl, room.id, state.userId) {
                                viewModel.setChatVisible(true)
                                onDispose { viewModel.setChatVisible(false) }
                            }
                            ChatPane(state.messages, state.userId, viewModel, rememberLazyListState(), onClose = dismiss)
                        }
                        RoomPanel.Search -> SearchScreen(state, viewModel, onBack = dismiss, inPanel = true)
                        RoomPanel.Recommendations -> Column(Modifier.fillMaxSize()) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(current.title, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.title4)
                                AppBarIconButton(onClick = dismiss, modifier = Modifier.size(48.dp)) {
                                    Icon(Lucide.X, "关闭推荐点歌")
                                }
                            }
                            Box(Modifier.weight(1f)) { PersonalRecommendations(state, viewModel) }
                        }
                    }
                }
            }
        }
    }
}
