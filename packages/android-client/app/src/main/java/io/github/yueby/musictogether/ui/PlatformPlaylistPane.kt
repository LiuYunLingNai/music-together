package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.ListMusic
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.Playlist
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppRadii
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTextAction
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun PlaylistRow(playlist: Playlist, onClick: () -> Unit) {
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp),
        onClick = onClick,
        startAction = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(AppRadii.CoverMedium))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Lucide.ListMusic,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                )
                if (playlist.cover.isNotBlank()) {
                    AsyncImage(
                        model = playlist.cover,
                        contentDescription = playlist.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        },
        endActions = {
            Icon(
                Lucide.ChevronRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    playlist.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TrackPlatformBadge(playlist.source)
                    Text(
                        buildString {
                            append(if (playlist.isAlbum) "专辑" else "${playlist.trackCount} 首")
                            playlist.creator?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                        },
                        maxLines = 1,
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
internal fun PlaylistDetailPane(state: AppState, playlist: Playlist, viewModel: MusicTogetherViewModel, padding: PaddingValues) {
    val hub = state.platformHub
    val listState = rememberLazyListState()
    val queueKeys = rememberQueueKeys(state)
    val inRoom = state.room != null
    val availableCount = (1000 - (state.room?.queue?.size ?: 0)).coerceAtLeast(0)
    val addableCount = hub.playlistTracks
        .distinctBy { it.queueIdentity() }
        .count { it.queueIdentity() !in queueKeys }
        .coerceAtMost(availableCount)
    val shouldLoadMore by remember(
        listState,
        hub.playlistTracks.size,
        hub.playlistHasMore,
        hub.playlistLoadingMore,
        hub.playlistLoadMoreError,
    ) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            hub.playlistHasMore && !hub.playlistLoadingMore && hub.playlistLoadMoreError == null &&
                hub.playlistTracks.isNotEmpty() && lastVisible >= hub.playlistTracks.size - 2
        }
    }
    LaunchedEffect(shouldLoadMore, hub.playlistOffset) {
        if (shouldLoadMore) viewModel.loadMorePlaylistTracks()
    }

    when {
        hub.playlistLoading && hub.playlistTracks.isEmpty() -> AppLoadingState(Modifier.padding(top = padding.calculateTopPadding()))
        hub.playlistError != null && hub.playlistTracks.isEmpty() -> AppEmptyState(
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            icon = Lucide.CircleAlert,
            title = "加载失败",
            summary = hub.playlistError,
            actionText = "重试",
            onAction = viewModel::retryPlaylistPage,
        )
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize().overScrollVertical(),
            state = listState,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = AppSpacing.ListBottom),
        ) {
            item(key = "header") {
                Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(AppRadii.CoverHero))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Lucide.ListMusic,
                                contentDescription = null,
                                modifier = Modifier.size(34.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                            )
                            if (playlist.cover.isNotBlank()) {
                                AsyncImage(
                                    model = playlist.cover,
                                    contentDescription = playlist.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                playlist.name,
                                style = MiuixTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            playlist.creator?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                TrackPlatformBadge(playlist.source)
                                Text(
                                    if (hub.playlistAddingAll) {
                                        "正在加载全部 ${hub.playlistTracks.size}/${hub.playlistTotal}"
                                    } else {
                                        "${hub.playlistTotal} 首"
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    playlist.description?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            modifier = Modifier.padding(top = 10.dp),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (inRoom) {
                        val addAllEnabled = !hub.playlistLoadingMore && !hub.playlistAddingAll &&
                            availableCount > 0 && (hub.playlistHasMore || addableCount > 0)
                        AppButton(
                            text = when {
                                hub.playlistAddingAll -> "正在加载全部…"
                                availableCount <= 0 -> "播放队列已满"
                                hub.playlistHasMore -> "全部点歌"
                                addableCount > 0 -> "点歌 $addableCount 首"
                                else -> "已全部在队列"
                            },
                            onClick = { viewModel.addPlaylistTracksToQueue(playlist) },
                            enabled = addAllEnabled,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            busy = hub.playlistAddingAll,
                        )
                        hub.playlistAddAllError?.let { addAllError ->
                            Text(
                                text = "全部点歌加载失败：$addAllError",
                                modifier = Modifier.padding(top = 8.dp),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.error,
                            )
                            AppTextAction(
                                onClick = { viewModel.retryPlaylistLoadAll(playlist) },
                                enabled = !hub.playlistAddingAll,
                                contentColor = MiuixTheme.colorScheme.primary,
                            ) {
                                Text("重试全部点歌", style = MiuixTheme.textStyles.body2)
                            }
                        }
                    }
                }
            }
            if (hub.playlistTracks.isEmpty()) {
                item(key = "empty") {
                    AppEmptyState(
                        icon = Lucide.ListMusic,
                        title = if (playlist.source == "bilibili") "收藏夹为空" else "歌单为空",
                    )
                }
            }
            itemsIndexed(hub.playlistTracks, key = { _, track -> track.queueIdentity() }) { index, track ->
                MusicTrackItem(track, state, viewModel, queueKeys, index = index + 1)
            }
            item(key = "footer") {
                when {
                    hub.playlistLoadingMore -> AppListLoadingFooter()
                    hub.playlistLoadMoreError != null -> AppListErrorFooter(
                        "加载失败，点击重试",
                        viewModel::retryPlaylistPage,
                    )
                    hub.playlistTracks.isNotEmpty() && !hub.playlistHasMore -> AppListEndFooter()
                }
            }
        }
    }
}
