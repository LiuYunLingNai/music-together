package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.SearchX
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.UnifiedSearchGroup
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.ui.designsystem.AppChip
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTag
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

internal val UnifiedSearchSources = listOf("netease", "tencent", "kugou", "kugou_concept")

internal enum class UnifiedSearchEmptyKind {
    None,
    NoMatch,
    PartialFailure,
    AllFailed,
}

internal fun unifiedSearchEmptyKind(groupCount: Int, failedSources: List<String>): UnifiedSearchEmptyKind {
    if (groupCount > 0) return UnifiedSearchEmptyKind.None
    if (failedSources.isEmpty()) return UnifiedSearchEmptyKind.NoMatch
    return if (failedSources.toSet().containsAll(UnifiedSearchSources)) {
        UnifiedSearchEmptyKind.AllFailed
    } else {
        UnifiedSearchEmptyKind.PartialFailure
    }
}

/** Keeps stable group identity while disambiguating server groups that share the same normalized key (different versions). */
internal fun unifiedSearchGroupKeys(groups: List<UnifiedSearchGroup>): List<String> {
    val used = mutableMapOf<String, Int>()
    return groups.map { group ->
        val base = "${group.key}:${group.candidates.firstOrNull()?.queueIdentity().orEmpty()}"
        val occurrence = used.getOrDefault(base, 0)
        used[base] = occurrence + 1
        if (occurrence == 0) base else "$base#$occurrence"
    }
}

@Composable
internal fun UnifiedSearchResults(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    queueKeys: Set<String>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val groupKeys = remember(state.unifiedSearchGroups) { unifiedSearchGroupKeys(state.unifiedSearchGroups) }
    val failedText = remember(state.searchFailedSources) {
        "暂时不可用：${state.searchFailedSources.joinToString("、", transform = ::platformLabel)}"
    }
    val retry: () -> Unit = {
        if (state.searchKeyword.isNotBlank()) viewModel.search(state.searchKeyword, state.searchSource)
    }
    LazyColumn(modifier.overScrollVertical(), contentPadding = contentPadding) {
        if (state.searchFailedSources.isNotEmpty() && state.unifiedSearchGroups.isNotEmpty()) {
            item(key = "failed") {
                Text(
                    "部分平台$failedText",
                    Modifier.padding(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
        when (unifiedSearchEmptyKind(state.unifiedSearchGroups.size, state.searchFailedSources)) {
            UnifiedSearchEmptyKind.AllFailed -> item(key = "empty") {
                AppEmptyState(
                    icon = Lucide.CircleAlert,
                    title = "搜索失败",
                    summary = "各音乐平台暂时均不可用，请稍后重试或切换到单个平台",
                    actionText = "重试",
                    onAction = retry,
                )
            }
            UnifiedSearchEmptyKind.PartialFailure -> {
                item(key = "failed") {
                    Text(
                        failedText,
                        Modifier.padding(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                item(key = "empty") {
                    AppEmptyState(
                        icon = Lucide.SearchX,
                        title = "可用平台没有找到匹配歌曲",
                        summary = "部分平台搜索失败，请稍后重试或切换到单个平台",
                        actionText = "重试",
                        onAction = retry,
                    )
                }
            }
            UnifiedSearchEmptyKind.NoMatch -> item(key = "empty") {
                AppEmptyState(
                    icon = Lucide.SearchX,
                    title = "没有找到匹配歌曲",
                    summary = "换个关键词或切换到单个平台试试",
                )
            }
            UnifiedSearchEmptyKind.None -> {
                itemsIndexed(state.unifiedSearchGroups, key = { index, _ -> groupKeys[index] }) { _, group ->
                    UnifiedSearchGroupRow(group, state, viewModel, queueKeys)
                }
                item(key = "hint") {
                    AppListEndFooter("跨源搜索每个平台展示前 10 条候选，切换到单个平台可查看更多结果")
                }
            }
        }
    }
}

@Composable
private fun UnifiedSearchGroupRow(
    group: UnifiedSearchGroup,
    state: AppState,
    viewModel: MusicTogetherViewModel,
    queueKeys: Set<String>,
) {
    var selectedIndex by remember(group) { mutableIntStateOf(0) }
    val track = group.candidates.getOrNull(selectedIndex) ?: return
    val version = when (group.version) {
        "live" -> "现场"
        "remix" -> "混音"
        "instrumental" -> "伴奏"
        "cover" -> "翻唱"
        else -> group.version
    }
    Column(Modifier.fillMaxWidth()) {
        MusicTrackItem(track = track, state = state, viewModel = viewModel, queueKeys = queueKeys)
        if (group.candidates.size > 1 || version != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 76.dp, end = AppSpacing.PageHorizontal, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                version?.let { AppTag(it) }
                if (group.candidates.size > 1) {
                    group.candidates.forEachIndexed { index, candidate ->
                        AppChip(
                            onClick = { selectedIndex = index },
                            selected = index == selectedIndex,
                            label = {
                                Text(
                                    platformLabel(candidate.source) + if (candidate.vip) " · VIP" else "",
                                    style = MiuixTheme.textStyles.footnote1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
