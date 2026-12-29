package io.github.yueby.musictogether.ui

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.paddingFromBaseline
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.UserPlus
import com.composables.icons.lucide.Users
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.ConnectionStatus
import io.github.yueby.musictogether.model.RoomEntryKind
import io.github.yueby.musictogether.model.RoomEntrySurface
import io.github.yueby.musictogether.model.RoomListItem
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.ServerConnection
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppRadii
import io.github.yueby.musictogether.ui.designsystem.AppSectionHeader
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabPage
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import io.github.yueby.musictogether.ui.designsystem.AppBarIconButton
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun TogetherTab(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    bottomPadding: Dp,
    onOpenPlayer: (() -> Unit)?,
) {
    val navigator = LocalAppNavigator.current
    var addMenu by remember { mutableStateOf(false) }
    var passwordServerUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordRoomId by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordRoomName by rememberSaveable { mutableStateOf("") }
    val entry = state.roomEntry
    val joinBusy = entry.busy && entry.kind == RoomEntryKind.Join
    val joinError = entry.error?.takeIf {
        entry.kind == RoomEntryKind.Join && entry.surface == RoomEntrySurface.Lobby
    }
    val targetServerUrl = passwordServerUrl
    val targetRoomId = passwordRoomId
    val clearPasswordTarget = {
        passwordServerUrl = null
        passwordRoomId = null
        passwordRoomName = ""
    }
    LaunchedEffect(state.room?.id, targetRoomId) {
        if (targetRoomId != null && state.room?.id == targetRoomId) clearPasswordTarget()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.clearRoomEntryError(RoomEntrySurface.Lobby) }
    }
    val anyConnected = state.servers.any { it.status == ConnectionStatus.Connected }
    val serversWithRooms = state.servers.filter { it.rooms.isNotEmpty() }

    AppTabPage(
        title = "一起听",
        bottomPadding = bottomPadding,
        actions = {
            AppBarIconButton(onClick = viewModel::refreshRooms, enabled = anyConnected) {
                Icon(Lucide.RefreshCw, "刷新房间")
            }
            AppAnchorMenu(
                expanded = addMenu,
                onExpandedChange = { addMenu = it },
                icon = Lucide.Plus,
                contentDescription = "创建或加入房间",
            ) {
                add(AppMenuItem("创建房间", Lucide.Plus) { navigator.open(AppRoute.CreateRoom) })
                add(AppMenuItem("加入房间", Lucide.UserPlus) { navigator.open(AppRoute.JoinRoom) })
            }
        },
    ) { padding ->
        BoxWithConstraints {
            val density = LocalDensity.current
            val columns = roomCardColumnCount(
                availableWidth = maxWidth,
                availableHeight = maxHeight,
                fontScale = density.fontScale,
            )
            LazyColumn(
            modifier = Modifier.fillMaxSize().overScrollVertical(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            val room = state.room
            if (room != null) {
                item(key = "now") {
                    AppSectionHeader("正在收听")
                    NowListeningCard(room, onClick = onOpenPlayer)
                }
            } else {
                item(key = "start") { StartListeningCard(navigator) }
            }
            if (joinError != null && targetRoomId == null) {
                item(key = "join-error") {
                    Text(
                        joinError,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal, vertical = 4.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
            when {
                serversWithRooms.isEmpty() && !anyConnected -> item(key = "offline") {
                    if (state.servers.any { it.status == ConnectionStatus.Connecting }) {
                        AppLoadingState(label = "正在连接服务器…")
                    } else {
                        AppEmptyState(
                            icon = Lucide.CloudOff,
                            title = "服务器未连接",
                            summary = "连接后可浏览公开房间和音乐内容",
                            actionText = "服务器设置",
                            onAction = { navigator.open(AppRoute.Server) },
                        )
                    }
                }
                serversWithRooms.isEmpty() -> item(key = "empty") {
                    AppEmptyState(
                        icon = Lucide.Users,
                        title = "暂无公开房间",
                        summary = "创建一个房间，把链接分享给朋友",
                    )
                }
                else -> serversWithRooms.forEach { server ->
                    item(key = "server:${server.url}") {
                        AppSectionHeader(serverSectionTitle(server, state.selectedServerUrl))
                    }
                    adaptiveCardRows(
                        items = server.rooms,
                        columns = columns,
                        keyPrefix = "server:${server.url}:rooms",
                        itemKey = { it.id },
                        equalizeHeight = false,
                    ) { roomItem ->
                        AppGroupCard(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PublicRoomRow(
                                room = roomItem,
                                current = roomItem.id == room?.id,
                                joining = joinBusy && entry.roomId == roomItem.id && entry.serverUrl == server.url,
                                enabled = !joinBusy,
                                onClick = {
                                    when {
                                        roomItem.id == room?.id -> onOpenPlayer?.invoke()
                                        roomItem.hasPassword -> {
                                            passwordServerUrl = server.url
                                            passwordRoomId = roomItem.id
                                            passwordRoomName = roomItem.name
                                        }
                                        else -> viewModel.joinRoomOnServer(server.url, roomItem.id)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        }
        if (targetRoomId != null && targetServerUrl != null) {
            val targetBusy = joinBusy && entry.roomId == targetRoomId && entry.serverUrl == targetServerUrl
            val targetError = entry.error?.takeIf {
                entry.kind == RoomEntryKind.Join && !entry.busy &&
                    entry.surface == RoomEntrySurface.Lobby &&
                    entry.roomId == targetRoomId && entry.serverUrl == targetServerUrl
            }
            PasswordDialog(
                roomName = passwordRoomName,
                busy = targetBusy,
                error = targetError,
                onDismiss = {
                    clearPasswordTarget()
                    viewModel.clearRoomEntryError(RoomEntrySurface.Lobby)
                },
                onInputChange = { viewModel.clearRoomEntryError(RoomEntrySurface.Lobby) },
            ) { password ->
                viewModel.joinRoomOnServer(targetServerUrl, targetRoomId, password)
            }
        }
    }
}

private fun serverSectionTitle(server: ServerConnection, selectedUrl: String): String {
    val host = server.url.removePrefix("https://").removePrefix("http://")
    val status = when (server.status) {
        ConnectionStatus.Connected -> if (server.url == selectedUrl) "当前服务器" else "${server.rooms.size} 个房间"
        ConnectionStatus.Connecting -> "连接中"
        ConnectionStatus.Disconnected -> "离线"
    }
    return "$host · $status"
}

@Composable
private fun StartListeningCard(navigator: AppNavigator) {
    AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal, vertical = 8.dp)) {
        Column(Modifier.padding(AppSpacing.CardContent), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("和朋友同步听歌", style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.SemiBold)
            Text(
                "创建房间后分享链接，或输入房间号加入",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppButton(
                    text = "创建房间",
                    onClick = { navigator.open(AppRoute.CreateRoom) },
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    text = "加入房间",
                    onClick = { navigator.open(AppRoute.JoinRoom) },
                    modifier = Modifier.weight(1f),
                    primary = false,
                )
            }
        }
    }
}

@Composable
internal fun NowListeningCard(room: RoomState, onClick: (() -> Unit)?) {
    val track = room.currentTrack
    AppGroupCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(AppSpacing.CardContent),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (track != null) {
                TrackCover(track = track, size = 60.dp, cornerRadius = AppRadii.CoverLarge)
            } else {
                Box(
                    Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(AppRadii.CoverLarge))
                        .background(MiuixTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.Music, null, tint = MiuixTheme.colorScheme.onSecondaryContainer) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    track?.title ?: "等待点歌",
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                track?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TrackPlatformBadge(it.source)
                        Text(
                            it.artist.joinToString(" / "),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    "${room.name} · ${room.users.size} 人在线",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClick != null) {
                Icon(Lucide.ArrowRight, "打开播放器", tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
            }
        }
    }
}

@Composable
internal fun PublicRoomRow(room: RoomListItem, current: Boolean, joining: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val onHapticClick = rememberHapticClick(onClick)
    val colors = MiuixTheme.colorScheme
    val summary = buildString {
        append(room.userCount).append(" 人 · 房间号 ").append(room.id)
        room.currentTrackTitle?.let { title ->
            append(" · ♪ ").append(title)
            room.currentTrackArtist?.let { append(" - ").append(it) }
        }
    }
    BasicComponent(
        endActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (joining) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                if (room.hasPassword) {
                    Icon(
                        Lucide.Lock,
                        contentDescription = "需要密码",
                        modifier = Modifier.size(16.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Icon(
                    Lucide.ChevronRight,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            }
        },
        insideMargin = PaddingValues(horizontal = AppSpacing.CardContent, vertical = 14.dp),
        onClick = if (enabled) onHapticClick else null,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            room.name,
            modifier = Modifier.paddingFromBaseline(top = 20.sp, bottom = 5.sp),
            style = MiuixTheme.textStyles.headline1,
            lineHeight = 22.sp,
            color = when {
                !enabled -> colors.onSurfaceVariantSummary
                current -> colors.primary
                else -> colors.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            summary,
            modifier = Modifier.paddingFromBaseline(top = 16.sp, bottom = 5.sp),
            style = MiuixTheme.textStyles.body2,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
