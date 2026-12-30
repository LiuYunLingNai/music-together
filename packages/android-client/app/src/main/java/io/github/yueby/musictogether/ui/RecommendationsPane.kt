package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Sparkles
import io.github.yueby.musictogether.ui.designsystem.AppChip
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
import io.github.yueby.musictogether.ui.designsystem.AppTextAction
import top.yukonga.miuix.kmp.theme.MiuixTheme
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.PlatformRecommendation
import io.github.yueby.musictogether.model.queueIdentity

internal fun recommendationPlatforms(recommendations: List<PlatformRecommendation>): List<String> =
    recommendations.map { it.platform }.distinct()

internal fun recommendationShowsTracks(recommendation: PlatformRecommendation, tencentView: String): Boolean =
    recommendation.platform == "bilibili" ||
        (recommendation.platform == "tencent" && tencentView == "tracks") ||
        (recommendation.platform != "tencent" && recommendation.playlists.isEmpty() && recommendation.tracks.isNotEmpty())

@Composable
internal fun PersonalRecommendations(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val room = state.room ?: return
    val platforms = recommendationPlatforms(state.recommendations)
    var selectedPlatform by remember(room.id) { mutableStateOf<String?>(null) }
    val selectedRecommendation = state.recommendations.firstOrNull { it.platform == selectedPlatform }
    val topInset = contentPadding.calculateTopPadding()
    val bottomInset = contentPadding.calculateBottomPadding()

    LaunchedEffect(room.id, state.recommendationsLoaded, state.recommendationsLoading) {
        if (!state.recommendationsLoaded && !state.recommendationsLoading) viewModel.loadRecommendations()
    }
    LaunchedEffect(platforms) {
        if (selectedPlatform !in platforms) selectedPlatform = platforms.firstOrNull()
    }

    Column(Modifier.fillMaxSize().padding(top = topInset)) {
        when {
            state.recommendationsLoading && state.recommendations.isEmpty() -> AppLoadingState(
                modifier = Modifier.padding(bottom = bottomInset),
                label = "正在加载推荐…",
            )
            state.recommendationsError != null && state.recommendations.isEmpty() -> AppEmptyState(
                icon = Lucide.CircleAlert,
                title = "推荐加载失败",
                summary = state.recommendationsError,
                actionText = "重试",
                onAction = viewModel::loadRecommendations,
                modifier = Modifier.padding(bottom = bottomInset),
            )
            state.recommendations.isEmpty() -> AppEmptyState(
                icon = Lucide.Sparkles,
                title = "暂无平台推荐",
                summary = "请先在音源账号中登录音乐平台，再查看平台推荐",
                modifier = Modifier.padding(bottom = bottomInset),
            )
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = AppSpacing.PageHorizontal, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(platforms, key = { it }) { platform ->
                            AppChip(
                                selected = selectedPlatform == platform,
                                onClick = { selectedPlatform = platform },
                                label = { Text(platformLabel(platform), style = MiuixTheme.textStyles.body2, maxLines = 1) },
                            )
                        }
                    }
                    val refreshing = state.recommendationsLoading || state.recommendationsLoadingMore
                    HapticIconButton(
                        onClick = viewModel::loadRecommendations,
                        enabled = !refreshing,
                    ) {
                        if (refreshing) {
                            CircularProgressIndicator(
                                Modifier.size(20.dp).semantics { contentDescription = "正在刷新推荐" },
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Lucide.RefreshCw, "刷新推荐", Modifier.size(20.dp))
                        }
                    }
                }
                RecommendationContent(selectedRecommendation, state, viewModel, contentPadding)
            }
        }
    }
}

@Composable
private fun RecommendationContent(
    recommendation: PlatformRecommendation?,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    contentPadding: PaddingValues,
) {
    val bottomInset = contentPadding.calculateBottomPadding()
    if (recommendation == null) {
        AppEmptyState(
            icon = Lucide.Sparkles,
            title = "暂无可用推荐",
            modifier = Modifier.padding(bottom = bottomInset),
        )
        return
    }
    var tencentView by remember(recommendation.platform) { mutableStateOf("tracks") }
    Column(Modifier.fillMaxSize()) {
        if (recommendation.platform == "tencent") {
            AppTabRow(
                tabs = listOf("雷达歌曲", "推荐歌单"),
                selectedTabIndex = if (tencentView == "playlists") 1 else 0,
                onTabSelected = { tencentView = if (it == 0) "tracks" else "playlists" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal, vertical = 4.dp),
            )
        }
        val showTracks = recommendationShowsTracks(recommendation, tencentView)
        Box(Modifier.weight(1f)) {
            if (showTracks) {
                RecommendationTrackList(
                    recommendation = recommendation,
                    state = state,
                    viewModel = viewModel,
                    canLoadMore = recommendation.platform == "tencent" &&
                        recommendation.pagination?.tracks?.hasMore == true,
                    contentPadding = contentPadding,
                )
            } else {
                RecommendationPlaylistList(
                    recommendation = recommendation,
                    state = state,
                    viewModel = viewModel,
                    canLoadMore = recommendation.platform == "tencent" &&
                        recommendation.pagination?.playlists?.hasMore == true,
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

@Composable
private fun RecommendationTrackList(
    recommendation: PlatformRecommendation,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    canLoadMore: Boolean,
    contentPadding: PaddingValues,
) {
    val queueKeys = rememberQueueKeys(state)
    val bottomInset = contentPadding.calculateBottomPadding()
    if (recommendation.tracks.isEmpty()) {
        val retry = recommendationRetry(recommendation, viewModel)
        AppEmptyState(
            icon = if (retry != null) Lucide.CircleAlert else Lucide.Sparkles,
            title = if (retry != null) "推荐暂不可用" else "暂无推荐歌曲",
            summary = recommendationEmptyText(recommendation, "平台暂时没有返回推荐歌曲"),
            actionText = if (retry != null) "重试" else null,
            onAction = retry,
            modifier = Modifier.padding(bottom = bottomInset),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().overScrollVertical(),
        contentPadding = PaddingValues(top = 4.dp, bottom = AppSpacing.ListBottom + bottomInset),
    ) {
        items(recommendation.tracks, key = { it.queueIdentity() }) { track ->
            MusicTrackItem(track = track, state = state, viewModel = viewModel, queueKeys = queueKeys)
        }
        recommendationLoadMoreItem(canLoadMore, state, viewModel)
    }
}

@Composable
private fun RecommendationPlaylistList(
    recommendation: PlatformRecommendation,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    canLoadMore: Boolean,
    contentPadding: PaddingValues,
) {
    val navigator = LocalAppNavigator.current
    val bottomInset = contentPadding.calculateBottomPadding()
    if (recommendation.playlists.isEmpty()) {
        val retry = recommendationRetry(recommendation, viewModel)
        AppEmptyState(
            icon = if (retry != null) Lucide.CircleAlert else Lucide.Sparkles,
            title = if (retry != null) "推荐暂不可用" else "暂无推荐歌单",
            summary = recommendationEmptyText(recommendation, "平台暂时没有返回推荐歌单"),
            actionText = if (retry != null) "重试" else null,
            onAction = retry,
            modifier = Modifier.padding(bottom = bottomInset),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().overScrollVertical(),
        contentPadding = PaddingValues(top = 4.dp, bottom = AppSpacing.ListBottom + bottomInset),
    ) {
        items(recommendation.playlists, key = { "${it.source}:${it.id}" }) { playlist ->
            PlaylistRow(playlist) { navigator.openPlaylist(playlist) }
        }
        recommendationLoadMoreItem(canLoadMore, state, viewModel)
    }
}

private fun recommendationEmptyText(recommendation: PlatformRecommendation, fallback: String): String =
    if (recommendation.unavailableReason == "upstream_unavailable") {
        "平台推荐暂时不可用，请刷新重试"
    } else {
        fallback
    }

private fun recommendationRetry(
    recommendation: PlatformRecommendation,
    viewModel: MusicTogetherViewModel,
): (() -> Unit)? = if (recommendation.unavailableReason == "upstream_unavailable") {
    viewModel::loadRecommendations
} else {
    null
}

private fun LazyListScope.recommendationLoadMoreItem(
    canLoadMore: Boolean,
    state: AppState,
    viewModel: MusicTogetherViewModel,
) {
    if (!canLoadMore) return
    item(key = "load-more") {
        when {
            state.recommendationsLoadingMore -> AppListLoadingFooter()
            state.recommendationsError != null -> AppListErrorFooter(
                "加载失败，点击重试",
                viewModel::loadMoreRecommendations,
            )
            else -> Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppTextAction(onClick = viewModel::loadMoreRecommendations) {
                    Text("继续加载", style = MiuixTheme.textStyles.body2)
                }
            }
        }
    }
}
