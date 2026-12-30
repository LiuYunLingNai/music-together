package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.RefreshCw
import io.github.yueby.musictogether.ui.designsystem.AppListPage
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.catalog.HotSongsSources
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import io.github.yueby.musictogether.ui.designsystem.AppBarIconButton
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val hotSourceLabels = mapOf("netease" to "网易云", "tencent" to "QQ 音乐", "kugou" to "酷狗")

@Composable
internal fun HotSongsPane(state: AppState, viewModel: MusicTogetherViewModel, onBack: () -> Unit) {
    val hot by viewModel.hotSongsState.collectAsStateWithLifecycle()
    val queueKeys = rememberQueueKeys(state)
    LaunchedEffect(state.room?.id) { viewModel.loadHotSongs() }

    AppListPage(
        title = "热歌榜",
        onBack = onBack,
        actions = { HotSongsRefreshAction(viewModel) },
        header = {
            AppTabRow(
                tabs = HotSongsSources.map { hotSourceLabels.getValue(it) },
                selectedTabIndex = HotSongsSources.indexOf(hot.source).coerceAtLeast(0),
                onTabSelected = { viewModel.loadHotSongs(HotSongsSources[it]) },
                modifier = Modifier.padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
            )
        },
    ) { padding ->
        when {
            hot.loading && hot.tracks.isEmpty() -> AppLoadingState(Modifier.padding(padding))
            hot.error != null && hot.tracks.isEmpty() -> AppEmptyState(
                icon = Lucide.CircleAlert,
                modifier = Modifier.padding(padding),
                title = "热歌榜加载失败",
                summary = hot.error,
                actionText = "重试",
                onAction = { viewModel.loadHotSongs(refresh = true) },
            )
            hot.tracks.isEmpty() -> AppEmptyState(Lucide.Flame, "暂无热歌", Modifier.padding(padding))
            else -> PullToRefresh(
                isRefreshing = hot.loading,
                onRefresh = { viewModel.loadHotSongs(refresh = true) },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp),
                refreshTexts = listOf("下拉刷新", "松开刷新", "正在刷新", "刷新完成"),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().overScrollVertical(),
                    contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = AppSpacing.ListBottom),
                ) {
                if (hot.error != null) {
                    item(key = "refresh-error") {
                        AppListErrorFooter("刷新失败，点击重试：${hot.error.orEmpty()}", onRetry = { viewModel.loadHotSongs(refresh = true) })
                    }
                }
                itemsIndexed(hot.tracks, key = { _, track -> track.queueIdentity() }) { index, track ->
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
                        hot.loadMoreError != null -> AppListErrorFooter("加载失败，点击重试", viewModel::loadMoreHotSongs)
                        hot.hasMore -> {
                            LaunchedEffect(hot.tracks.size) { viewModel.loadMoreHotSongs() }
                            AppListLoadingFooter()
                        }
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
    val busy = hot.loading || hot.loadingMore
    AppBarIconButton(onClick = { viewModel.loadHotSongs(refresh = true) }, enabled = !busy) {
        if (busy) {
            CircularProgressIndicator(
                Modifier.size(20.dp).semantics { contentDescription = "正在刷新热歌榜" },
                strokeWidth = 2.dp,
            )
        } else {
            Icon(Lucide.RefreshCw, "刷新热歌榜")
        }
    }
}
