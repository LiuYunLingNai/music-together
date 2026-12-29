package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowUpToLine
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.ListMusic
import com.composables.icons.lucide.ListPlus
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.github.yueby.musictogether.R
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.User
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.model.UserPlaylistAccess
import io.github.yueby.musictogether.model.offlineDownloadKey
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.AppModalBottomSheet
import io.github.yueby.musictogether.ui.designsystem.AppRadii
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun rememberQueueKeys(state: AppState): Set<String> {
    val queue = state.room?.queue
    return remember(queue) { queue.orEmpty().mapTo(hashSetOf()) { it.queueIdentity() } }
}

@Composable
internal fun MusicTrackItem(
    track: Track,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    queueKeys: Set<String>,
    modifier: Modifier = Modifier,
    index: Int? = null,
    highlightTopRank: Boolean = false,
    userPlaylistId: String? = null,
    multiLine: Boolean = false,
    userPlaylistBusy: Boolean = false,
) {
    val inRoom = state.room != null
    val added = inRoom && track.queueIdentity() in queueKeys
    var menuOpen by remember { mutableStateOf(false) }
    val onRowClick = rememberHapticClick {
        if (inRoom) viewModel.addTrack(track) else menuOpen = true
    }
    BasicComponent(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        onClick = onRowClick,
        startAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                index?.let { rank ->
                    val topRank = highlightTopRank && rank <= 3
                    Text(
                        text = rank.toString(),
                        modifier = Modifier.widthIn(min = 28.dp).padding(end = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (topRank) FontWeight.Bold else FontWeight.Medium,
                        color = if (topRank) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
                TrackCover(track = track, size = 48.dp, cornerRadius = AppRadii.CoverMedium)
            }
        },
        endActions = {
            if (inRoom) {
                IconButton(onClick = { viewModel.addTrack(track) }, enabled = !added) {
                    Icon(
                        if (added) Lucide.Check else Lucide.ListPlus,
                        contentDescription = if (added) "已在队列" else "点歌",
                        tint = if (added) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
            }
            TrackActionsMenu(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                track = track,
                state = state,
                viewModel = viewModel,
                added = added,
                userPlaylistId = userPlaylistId,
                userPlaylistBusy = userPlaylistBusy,
            )
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    track.title,
                    maxLines = if (multiLine) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = if (added) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TrackPlatformBadge(track.source)
                    if (track.vip) TrackVipBadge()
                    Text(
                        listOf(track.artist.joinToString(" / "), track.album).filter { it.isNotBlank() }.joinToString(" · "),
                        maxLines = if (multiLine) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        },
    )
}

@Composable
private fun TrackVipBadge() {
    Text(
        "VIP",
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        fontSize = 9.5.sp,
        lineHeight = 11.sp,
        color = MiuixTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

@Composable
private fun TrackActionsMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    track: Track,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    added: Boolean,
    userPlaylistId: String?,
    userPlaylistBusy: Boolean = false,
) {
    val navigator = LocalAppNavigator.current
    var pickPlaylist by remember { mutableStateOf(false) }
    val queueIcon = ImageVector.vectorResource(R.drawable.ic_music_playlist_play)
    val playIcon = ImageVector.vectorResource(R.drawable.ic_music_play_arrow)

    AppAnchorMenu(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        icon = Lucide.EllipsisVertical,
        contentDescription = "更多操作",
        iconTint = MiuixTheme.colorScheme.onSurfaceVariantActions,
    ) {
        val inRoom = state.room != null
        val downloadKey = track.offlineDownloadKey()
        val downloaded = state.offlineLibrary.tracks.any { it.key == downloadKey }
        val download = state.offlineLibrary.downloads[downloadKey]
        val artistId = track.artistIds.firstOrNull()?.takeIf { track.source == CatalogSourceName }
        if (inRoom) {
            add(AppMenuItem(if (added) "已在播放队列" else "点歌", queueIcon, enabled = !added) { viewModel.addTrack(track) })
            add(AppMenuItem("下一首播放", Lucide.ArrowUpToLine, enabled = !added) { viewModel.insertAfterCurrent(track) })
        } else if (downloaded) {
            add(AppMenuItem("播放本地文件", playIcon) { viewModel.playDownloadedTrack(track) })
        }
        add(
            AppMenuItem(
                text = when {
                    downloaded -> "已下载"
                    download?.progressPercent != null -> "下载中 ${download.progressPercent}%"
                    download != null -> "下载中"
                    else -> "下载"
                },
                icon = if (downloaded) Lucide.Check else Lucide.Download,
                enabled = !downloaded && download == null,
                progress = download?.let { (it.progressPercent ?: 0) / 100f },
            ) { viewModel.downloadTrack(track) },
        )
        add(AppMenuItem("添加到歌单", Lucide.ListPlus) { pickPlaylist = true })
        if (inRoom && track.source == CatalogSourceName) {
            add(AppMenuItem("收藏到网易云", Lucide.Heart) { viewModel.likeTrack(track) })
        }
        artistId?.let { id ->
            add(AppMenuItem("查看歌手", Lucide.User) { navigator.openArtist(track.source, id) })
        }
        userPlaylistId?.let { playlistId ->
            add(
                AppMenuItem("从歌单移除", Lucide.Trash2, enabled = !userPlaylistBusy, destructive = true) {
                    viewModel.removeFromUserPlaylist(playlistId, track)
                },
            )
        }
    }

    if (pickPlaylist) {
        AddToUserPlaylistDialog(
            tracks = listOf(track),
            viewModel = viewModel,
            onDismiss = { pickPlaylist = false },
        )
    }
}

internal const val CatalogSourceName = "netease"

@Composable
internal fun AddToUserPlaylistDialog(
    tracks: List<Track>,
    viewModel: MusicTogetherViewModel,
    onDismiss: () -> Unit,
) {
    val playlists by viewModel.userPlaylistState.collectAsStateWithLifecycle()
    val navigator = LocalAppNavigator.current
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    var addError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.loadUserPlaylists() }

    if (playlists.access == UserPlaylistAccess.RequiresPassword) {
        AppDialog(
            title = "需要账号密码",
            onDismissRequest = onDismiss,
            confirmText = "去设置",
            onConfirm = {
                onDismiss()
                navigator.open(AppRoute.Account)
            },
        ) {
            Text(
                "账户歌单保存在服务器上，需要先为当前账号设置密码。",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }

    if (creating) {
        AppDialog(
            title = "新建歌单",
            onDismissRequest = { if (!playlists.busy) onDismiss() },
            confirmText = if (playlists.busy) "处理中…" else "创建并添加",
            confirmEnabled = !playlists.busy && name.isNotBlank(),
            onConfirm = {
                viewModel.createUserPlaylist(
                    name = name,
                    initialTracks = tracks,
                    onCreated = {
                        createError = null
                        onDismiss()
                    },
                    onError = { message -> createError = message },
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = "歌单名称",
                    enabled = !playlists.busy,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                createError?.let { message ->
                    Text(
                        message,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
        }
        return
    }

    AppModalBottomSheet(
        onDismissRequest = { if (!playlists.busy) onDismiss() },
        title = "添加到歌单",
    ) {
        addError?.let { message ->
            Text(
                message,
                color = MiuixTheme.colorScheme.error,
                style = MiuixTheme.textStyles.body2,
            )
        }
        when {
            playlists.loading && playlists.playlists.isEmpty() -> Box(
                Modifier.fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            playlists.error != null && playlists.playlists.isEmpty() -> Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    playlists.error.orEmpty(),
                    color = MiuixTheme.colorScheme.error,
                )
                AppButton(
                    text = "重试加载歌单",
                    onClick = {
                        addError = null
                        viewModel.loadUserPlaylists(force = true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !playlists.busy,
                    primary = false,
                )
            }
            playlists.playlists.isEmpty() -> Text(
                "还没有歌单，先新建一个吧。",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            else -> LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(playlists.playlists, key = { it.id }) { playlist ->
                    BasicComponent(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)),
                        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        enabled = !playlists.busy,
                        onClick = {
                            addError = null
                            viewModel.addToUserPlaylist(
                                id = playlist.id,
                                tracks = tracks,
                                onSuccess = { onDismiss() },
                                onError = { message -> addError = message },
                            )
                        },
                        startAction = { UserPlaylistCover(playlist.cover, size = 40.dp) },
                        endActions = { Icon(Lucide.Plus, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                        content = {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    playlist.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.body1,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "${playlist.trackCount} 首",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        },
                    )
                }
            }
        }
        AppButton(
            text = "新建歌单",
            onClick = {
                createError = null
                creating = true
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = !playlists.busy,
            primary = playlists.playlists.isEmpty(),
        )
    }
}

@Composable
internal fun NameInputDialog(
    title: String,
    initialValue: String,
    confirmText: String,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AppDialog(
        title = title,
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = if (busy) "处理中…" else confirmText,
        confirmEnabled = !busy && value.isNotBlank(),
        onConfirm = { onConfirm(value.trim()) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = value,
                onValueChange = { value = it.take(100) },
                label = "歌单名称",
                enabled = !busy,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { message ->
                Text(
                    message,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}
