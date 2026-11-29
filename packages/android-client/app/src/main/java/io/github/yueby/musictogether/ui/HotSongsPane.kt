package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.RefreshCw
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.catalog.HotSongsSources
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val hotSourceLabels = mapOf("netease" to "网易云", "tencent" to "QQ 音乐", "kugou" to "酷狗")

@Composable
internal fun HotSongsPane(state: AppState, viewModel: MusicTogetherViewModel) {
    val hot by viewModel.hotSongsState.collectAsStateWithLifecycle()
    val queueKeys = rememberQueueKeys(state)
    LaunchedEffect(state.room?.id) { viewModel.loadHotSongs() }

    Column(Modifier.fillMaxSize()) {
        AppTabRow(
            tabs = HotSongsSources.map { hotSourceLabels.getValue(it) },
            selectedTabIndex = HotSongsSources.indexOf(hot.source).coerceAtLeast(0),
            onTabSelected = { viewModel.loadHotSongs(HotSongsSources[it]) },
            modifier = Modifier.padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
        )
        Box(Modifier.weight(1f)) {
            when {
                hot.loading && hot.tracks.isEmpty() -> AppLoadingState()
                hot.error != null && hot.tracks.isEmpty() -> AppEmptyState(
                    icon = Lucide.CircleAlert,
                    title = "热歌榜加载失败",
                    summary = hot.error,
                    actionText = "重试",
                    onAction = { viewModel.loadHotSongs(refresh = true) },
                )
                hot.tracks.isEmpty() -> AppEmptyState(Lucide.Flame, "暂无热歌")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().overScrollVertical(),
                    contentPadding = PaddingValues(bottom = AppSpacing.ListBottom),
                ) {
                    itemsIndexed(hot.tracks, key = { _, track -> "${track.source}:${track.sourceId}:${track.id}" }) { index, track ->
                        MusicTrackItem(
                            track = track,
                            state = state,
                            viewModel = viewModel,
                            queueKeys = queueKeys,
                            index = index + 1,
                            highlightTopRank = true,
                        )
                    }
                    item(key = "footer") {
                        when {
                            hot.loadingMore -> AppListLoadingFooter()
                            hot.error != null -> AppListErrorFooter("加载失败，点击重试", viewModel::loadMoreHotSongs)
                            hot.hasMore -> LaunchedEffect(hot.tracks.size) { viewModel.loadMoreHotSongs() }
                            else -> AppListEndFooter("已加载全部 ${hot.tracks.size} 首")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HotSongsRefreshAction(viewModel: MusicTogetherViewModel) {
    val hot by viewModel.hotSongsState.collectAsStateWithLifecycle()
    IconButton(onClick = { viewModel.loadHotSongs(refresh = true) }, enabled = !hot.loading) {
        Icon(Lucide.RefreshCw, "刷新热歌榜")
    }
}
