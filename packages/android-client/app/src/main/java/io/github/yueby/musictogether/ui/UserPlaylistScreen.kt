package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.ListMusic
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Trash2
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.UserPlaylistAccess
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppListPage
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import io.github.yueby.musictogether.ui.designsystem.AppSwipeAction
import io.github.yueby.musictogether.ui.designsystem.AppSwipeActionRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun UserPlaylistScreen(
    id: String,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    onBack: () -> Unit,
) {
    val navigator = LocalAppNavigator.current
    val playlists by viewModel.userPlaylistState.collectAsStateWithLifecycle()
    val detailState = playlists.detail?.takeIf { it.id == id }
    val detail = detailState?.detail
    val summary = playlists.playlists.firstOrNull { it.id == id }
    val name = detail?.playlist?.name ?: summary?.name ?: "歌单"
    val queueKeys = rememberQueueKeys(state)
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var renameError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    AppListPage(
        title = name,
        onBack = onBack,
        actions = {
            AppAnchorMenu(
                expanded = menu,
                onExpandedChange = { menu = it },
                icon = Lucide.EllipsisVertical,
                contentDescription = "歌单操作",
            ) {
                add(AppMenuItem("重命名", Lucide.Pencil, enabled = !playlists.busy) {
                    renameError = null
                    renaming = true
                })
                add(AppMenuItem("删除歌单", Lucide.Trash2, enabled = !playlists.busy, destructive = true) {
                    deleteError = null
                    deleting = true
                })
            }
        },
    ) { padding ->
        when {
            playlists.access == UserPlaylistAccess.RequiresPassword -> AppEmptyState(
                icon = Lucide.Lock,
                title = "设置账号密码后使用歌单",
                summary = "歌单跟随服务器账号保存，可以收藏任意音源的歌曲，换设备登录也能找回",
                actionText = "前往账号设置",
                onAction = { navigator.open(AppRoute.Account) },
                modifier = Modifier.padding(padding),
            )
            detailState == null || (detailState.loading && detail == null) -> AppLoadingState(Modifier.padding(top = padding.calculateTopPadding()))
            detail == null -> AppEmptyState(
                modifier = Modifier.padding(top = padding.calculateTopPadding()),
                icon = Lucide.CircleAlert,
                title = "歌单加载失败",
                summary = detailState?.error,
                actionText = "重试",
                onAction = { viewModel.openUserPlaylist(id) },
            )
            else -> {
                val listState = rememberLazyListState()
                val listPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = io.github.yueby.musictogether.ui.designsystem.AppSpacing.ListBottom,
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScrollBar(state = listState, trackPadding = listPadding)
                        .overScrollVertical(),
                    contentPadding = listPadding,
                ) {
                if (detailState?.loading == true) {
                    item(key = "refreshing") { AppListLoadingFooter() }
                }
                if (detailState?.error != null) {
                    item(key = "detail-error") {
                        AppListErrorFooter("刷新歌单失败，点击重试", onRetry = { viewModel.openUserPlaylist(id) })
                    }
                }
                item(key = "header") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserPlaylistCover(detail.playlist.cover, 96.dp)
                            Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    detail.playlist.name,
                                    style = MiuixTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${detail.tracks.size} 首 · 账户歌单",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (state.room != null && detail.tracks.isNotEmpty()) {
                            AppButton(
                                text = "全部点歌",
                                onClick = { viewModel.addTracksToQueue(detail.tracks, detail.playlist.name) },
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            )
                        }
                    }
                }
                if (detail.tracks.isEmpty()) {
                    item(key = "empty") {
                        AppEmptyState(
                            icon = Lucide.ListMusic,
                            title = "歌单还是空的",
                            summary = "在任意歌曲的「更多」菜单里选择「添加到歌单」",
                        )
                    }
                }
                itemsIndexed(detail.tracks, key = { _, track -> "${track.source}:${track.id}" }) { index, track ->
                    AppSwipeActionRow(
                        enabled = !playlists.busy,
                        actions = listOf(
                            AppSwipeAction("移除", Lucide.Trash2, MiuixTheme.colorScheme.error) {
                                viewModel.removeFromUserPlaylist(id, track)
                            },
                        ),
                    ) {
                        MusicTrackItem(
                            track,
                            state,
                            viewModel,
                            queueKeys,
                            index = index + 1,
                            userPlaylistId = id,
                            userPlaylistBusy = playlists.busy,
                        )
                    }
                }
            }
            }
        }

        if (renaming) {
            NameInputDialog(
                title = "重命名歌单",
                initialValue = name,
                confirmText = "保存",
                busy = playlists.busy,
                error = renameError,
                onDismiss = {
                    if (!playlists.busy) {
                        renaming = false
                        renameError = null
                    }
                },
            ) { value ->
                viewModel.renameUserPlaylist(
                    id = id,
                    name = value,
                    onSuccess = {
                        renaming = false
                        renameError = null
                    },
                    onError = { message -> renameError = message },
                )
            }
        }
        if (deleting) {
            AppDialog(
                title = "删除歌单",
                onDismissRequest = { if (!playlists.busy) deleting = false },
                confirmText = if (playlists.busy) "处理中…" else "删除",
                confirmEnabled = !playlists.busy,
                destructive = true,
                onConfirm = {
                    viewModel.deleteUserPlaylist(
                        id = id,
                        onDeleted = {
                            deleting = false
                            onBack()
                        },
                        onError = { message -> deleteError = message },
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "「$name」将被永久删除，歌单中的歌曲不会受影响。",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    deleteError?.let { message ->
                        Text(
                            message,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
