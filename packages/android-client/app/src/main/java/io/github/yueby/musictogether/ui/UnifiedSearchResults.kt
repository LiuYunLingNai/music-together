package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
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
import io.github.yueby.musictogether.ui.designsystem.AppChip
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTag
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun UnifiedSearchResults(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    queueKeys: Set<String>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.overScrollVertical(), contentPadding = PaddingValues(bottom = AppSpacing.ListBottom)) {
        if (state.searchFailedSources.isNotEmpty()) {
            item(key = "failed") {
                Text(
                    "部分平台暂时不可用：${state.searchFailedSources.joinToString("、", transform = ::platformLabel)}",
                    Modifier.padding(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
        if (state.unifiedSearchGroups.isEmpty()) {
            item(key = "empty") {
                AppEmptyState(
                    icon = Lucide.SearchX,
                    title = "没有找到匹配歌曲",
                    summary = "换个关键词或切换到单个平台试试",
                )
            }
        } else {
            itemsIndexed(state.unifiedSearchGroups, key = { index, group -> "$index:${group.key}" }) { _, group ->
                UnifiedSearchGroupRow(group, state, viewModel, queueKeys)
            }
            item(key = "hint") {
                AppListEndFooter("跨源搜索每个平台展示前 10 条候选，切换到单个平台可查看更多结果")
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
