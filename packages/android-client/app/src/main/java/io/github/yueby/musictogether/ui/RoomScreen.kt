package io.github.yueby.musictogether.ui

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import io.github.yueby.musictogether.lyrics.lyricOffsetKey
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.activity.compose.PredictiveBackHandler
import io.github.yueby.musictogether.ui.player.LocalPlayerMinimizeGesture
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenuHost
import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalPageGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.yueby.musictogether.ui.player.folia.FoliaPlayer
import io.github.yueby.musictogether.ui.player.folia.ImmersiveWindow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.ui.player.ClassicStageRadius
import io.github.yueby.musictogether.ui.player.PlayerPane
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.blur.layerBackdrop

internal enum class RoomBackAction {
    DismissMenu,
    ExitImmersive,
    MinimizePlayer,
}

internal fun resolveRoomBackAction(roomMenuExpanded: Boolean, immersive: Boolean = false): RoomBackAction = when {
    roomMenuExpanded -> RoomBackAction.DismissMenu
    immersive -> RoomBackAction.ExitImmersive
    else -> RoomBackAction.MinimizePlayer
}

@Composable
internal fun RoomScreen(
    appState: AppState,
    playing: Boolean,
    outerPadding: PaddingValues,
    viewModel: MusicTogetherViewModel,
    shellOnTop: Boolean,
    onMinimizePlayer: () -> Unit,
    onOpenClassicRoute: (AppRoute) -> Unit,
    backEnabled: Boolean = shellOnTop,
) {
    val room = appState.room ?: return
    PrefetchNextCovers(queue = room.queue, currentTrackId = room.currentTrack?.id)
    val navigator = LocalAppNavigator.current
    var immersive by rememberSaveable(appState.serverUrl, room.id) { mutableStateOf(false) }
    ImmersiveWindow(enabled = immersive && shellOnTop)
    var landscapeChromeVisible by remember(room.id) { mutableStateOf(true) }
    var touching by remember { mutableStateOf(false) }
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    var exploring by remember(accessibility) { mutableStateOf(accessibility?.isTouchExplorationEnabled == true) }
    DisposableEffect(accessibility) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { exploring = it }
        accessibility?.addTouchExplorationStateChangeListener(listener)
        onDispose { accessibility?.removeTouchExplorationStateChangeListener(listener) }
    }
    var roomMenuExpanded by remember(room.id) { mutableStateOf(false) }
    var lyricCalibrationOpen by remember(room.id) { mutableStateOf(false) }
    val layoutDirection = LocalLayoutDirection.current
    val openRoute: (AppRoute) -> Unit = { route ->
        roomMenuExpanded = false
        landscapeChromeVisible = true
        onOpenClassicRoute(route)
    }

    val roomBackdrop = rememberAppBlurBackdrop(LocalPageGlassEnabled.current && !immersive)
    val glassMenuHandlesBack = roomBackdrop != null && LocalNavigationEventDispatcherOwner.current != null
    val minimizeGesture = LocalPlayerMinimizeGesture.current
    PredictiveBackHandler(enabled = backEnabled && !(roomMenuExpanded && glassMenuHandlesBack)) { progress ->
        val action = resolveRoomBackAction(roomMenuExpanded, immersive)
        try {
            progress.collect { event ->
                if (action == RoomBackAction.MinimizePlayer) minimizeGesture?.preview(event.progress)
            }
            when (action) {
                RoomBackAction.DismissMenu -> roomMenuExpanded = false
                RoomBackAction.ExitImmersive -> immersive = false
                RoomBackAction.MinimizePlayer -> onMinimizePlayer()
            }
        } catch (cancelled: CancellationException) {
            if (action == RoomBackAction.MinimizePlayer) minimizeGesture?.cancel()
            throw cancelled
        }
    }

    if (immersive) {
        FoliaPlayer(
            appState = appState,
            viewModel = viewModel,
            visible = shellOnTop,
            backEnabled = backEnabled,
            keepWebViewAlive = !shellOnTop && navigator.atShell,
            onExit = { immersive = false },
            onOpenQueue = { openRoute(AppRoute.Queue) },
            onOpenChat = { openRoute(AppRoute.Chat) },
        )
        return
    }

    AppAnchorMenuHost(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight
            val pinned = !landscape || !playing || roomMenuExpanded || lyricCalibrationOpen || exploring || !shellOnTop
            val headerVisible = pinned || landscapeChromeVisible
            val details = remember { Animatable(1f) }
            LaunchedEffect(headerVisible, touching) {
                if (!touching) details.animateTo(if (headerVisible) 1f else 0f, tween(if (headerVisible) 260 else 210))
            }
            LaunchedEffect(pinned, touching, landscapeChromeVisible) {
                if (pinned) {
                    landscapeChromeVisible = true
                } else if (!touching && landscapeChromeVisible) {
                    delay(4_000)
                    landscapeChromeVisible = false
                }
            }
            val stageShape = RoundedCornerShape(ClassicStageRadius)
            Box(
                Modifier.fillMaxSize()
                    .then(if (roomBackdrop != null) Modifier.layerBackdrop(roomBackdrop) else Modifier)
                    .background(Color(0xFF080A0F)),
            )
            val headerContent: @Composable () -> Unit = {
                CompositionLocalProvider(LocalPageBackdrop provides roomBackdrop) {
                    RoomHeader(
                        room = room,
                        onEnterImmersive = {
                            roomMenuExpanded = false
                            lyricCalibrationOpen = false
                            immersive = true
                        },
                        safeContentPadding = if (landscape) landscapeHeaderPadding(outerPadding) else outerPadding,
                        menuExpanded = roomMenuExpanded,
                        onMenuExpandedChange = {
                            roomMenuExpanded = it
                            if (it) landscapeChromeVisible = true
                        },
                        connectionStatus = appState.connectionStatus,
                        pingMs = appState.pingMs,
                        onShare = viewModel::openRoomShare,
                        onCopyLink = viewModel::copyRoomLink,
                        onLeave = viewModel::leaveRoom,
                        onMinimizePlayer = onMinimizePlayer,
                        onOpenMembers = { openRoute(AppRoute.Members) },
                        onOpenRoute = openRoute,
                        chatUnreadCount = appState.chatUnreadCount,
                        onOpenLyricCalibration = if (lyricOffsetKey(room.currentTrack) != null) {
                            { lyricCalibrationOpen = true }
                        } else {
                            null
                        },
                    )
                }
            }
            val playerPane: @Composable () -> Unit = {
                PlayerPane(
                    room = room,
                    lyrics = appState.lyrics,
                    lyricOffsets = appState.lyricOffsets,
                    activeVote = appState.activeVote,
                    userId = appState.userId,
                    chatUnreadCount = appState.chatUnreadCount,
                    visualMotionEnabled = shellOnTop,
                    viewModel = viewModel,
                    landscapeLayout = landscape,
                    controlsFraction = details.value,
                    safeContentPadding = PaddingValues(0.dp),
                    onSurfaceTap = { if (landscape) landscapeChromeVisible = true },
                    onOpenQueue = { openRoute(AppRoute.Queue) },
                    onOpenChat = { openRoute(AppRoute.Chat) },
                    onOpenArtist = navigator::openArtist,
                    lyricCalibrationOpen = lyricCalibrationOpen,
                    onCloseLyricCalibration = { lyricCalibrationOpen = false },
                )
            }
            if (landscape) {
                Box(Modifier.fillMaxSize().pointerInput(room.id) {
                    try {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            touching = true
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                            } while (event.changes.any { it.pressed })
                            touching = false
                            landscapeChromeVisible = true
                        }
                    } finally {
                        touching = false
                    }
                }) {
                    LandscapeRoomFrame(outerPadding, details.value, headerContent, playerPane)
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    headerContent()
                    Box(
                        Modifier.weight(1f).fillMaxWidth().padding(
                            start = outerPadding.calculateLeftPadding(layoutDirection) + 8.dp,
                            end = outerPadding.calculateRightPadding(layoutDirection) + 8.dp,
                            bottom = outerPadding.calculateBottomPadding() + 8.dp,
                        ).clip(stageShape).border(1.dp, Color.White.copy(alpha = 0.10f), stageShape),
                    ) {
                        playerPane()
                    }
                }
            }
        }
    }
}

@Composable
internal fun landscapeHeaderPadding(outerPadding: PaddingValues): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = outerPadding.calculateLeftPadding(direction) + 12.dp,
        end = outerPadding.calculateRightPadding(direction) + 12.dp,
    )
}

@Composable
internal fun LandscapeRoomFrame(
    outerPadding: PaddingValues,
    details: Float,
    header: @Composable () -> Unit,
    player: @Composable () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val shape = RoundedCornerShape(ClassicStageRadius)
    val top = outerPadding.calculateTopPadding() + 8.dp + (RoomHeaderHeight - 8.dp) * details
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().padding(
                start = outerPadding.calculateLeftPadding(direction) + 8.dp,
                end = outerPadding.calculateRightPadding(direction) + 8.dp,
                top = top,
                bottom = outerPadding.calculateBottomPadding() + 8.dp,
            ).clip(shape).border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        ) { player() }
        if (details > 0f) {
            Box(Modifier.fillMaxWidth().padding(top = outerPadding.calculateTopPadding()).graphicsLayer {
                alpha = details * details
                transformOrigin = TransformOrigin(0.5f, 0f)
                scaleX = 0.96f + 0.04f * details
                scaleY = details
            }) { header() }
        }
    }
}
