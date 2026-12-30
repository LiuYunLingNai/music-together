package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.CloudOff
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.SearchX
import com.composables.icons.lucide.History
import com.composables.icons.lucide.X
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.ConnectionStatus
import io.github.yueby.musictogether.model.queueIdentity
import io.github.yueby.musictogether.network.searchInputMaxLength
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListEndFooter
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabPage
import io.github.yueby.musictogether.ui.designsystem.LocalAppPageBackground
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import androidx.compose.ui.graphics.Brush
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalHeaderBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalPageBackdrop
import io.github.yueby.musictogether.ui.designsystem.LocalDockBackdropPublisher
import io.github.yueby.musictogether.ui.designsystem.LocalDockGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.LocalPageGlassEnabled
import io.github.yueby.musictogether.ui.designsystem.rememberAppBlurBackdrop
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
import io.github.yueby.musictogether.ui.designsystem.appRaisedSurfaceColor
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val searchSources = listOf(
    "all" to "全部",
    "netease" to "网易云",
    "tencent" to "QQ 音乐",
    "kugou" to "酷狗",
    "kugou_concept" to "概念版",
    "bilibili" to "B站",
)

@Composable
internal fun DiscoverTab(state: AppState, viewModel: MusicTogetherViewModel, bottomPadding: Dp) {
    val navigator = LocalAppNavigator.current
    val catalog by viewModel.catalogState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val inRoom = state.room != null
    val connected = state.connectionStatus == ConnectionStatus.Connected

    AppTabPage(
        title = "发现",
        bottomPadding = bottomPadding,
        header = {
            Column {
                SearchEntry(
                    onClick = { navigator.open(AppRoute.Search) },
                    modifier = Modifier.padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
                )
                if (inRoom) {
                    AppTabRow(
                        tabs = listOf("发现", "为你推荐"),
                        selectedTabIndex = tab,
                        onTabSelected = { tab = it },
                        modifier = Modifier.padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
                    )
                }
            }
        },
    ) { padding ->
        when {
            !connected && catalog.discover.home == null -> AppEmptyState(
                icon = Lucide.CloudOff,
                title = "连接服务器后浏览",
                summary = "发现页与搜索需要连接 Music Together 服务器",
                actionText = "服务器设置",
                onAction = { navigator.open(AppRoute.Server) },
                modifier = Modifier.padding(padding),
            )
            inRoom && tab == 1 -> PersonalRecommendations(
                state,
                viewModel,
                PaddingValues(top = padding.calculateTopPadding(), bottom = bottomPadding),
            )
            else -> DiscoverPane(viewModel, padding)
        }
    }
}

@Composable
private fun SearchEntry(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val backdrop = LocalHeaderBackdrop.current
    if (backdrop != null) {
        GlassFloatingToolbar(modifier = modifier, backdrop = backdrop, outSidePadding = PaddingValues(), cornerRadius = 24.dp) {
            SearchEntryContent(onClick, Modifier)
        }
    } else {
        SearchEntryContent(onClick, modifier.clip(CircleShape).background(appRaisedSurfaceColor()))
    }
}

@Composable
private fun SearchEntryContent(onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Lucide.Search, null, Modifier.size(18.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(
            "搜索歌曲、歌手、专辑或 B 站视频",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
internal fun SearchScreen(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    onBack: () -> Unit,
    inPanel: Boolean = false,
) {
    val navigator = LocalAppNavigator.current
    var keyword by rememberSaveable { mutableStateOf(state.searchKeyword) }
    var source by rememberSaveable { mutableStateOf(state.searchSource) }
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val queueKeys = rememberQueueKeys(state)
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val connected = state.connectionStatus == ConnectionStatus.Connected
    val submit: (String) -> Unit = { query ->
        if (query.isNotBlank()) {
            focusManager.clearFocus()
            viewModel.search(query, source)
        }
    }
    val shouldLoadMore by remember(
        listState,
        state.searchResults.size,
        state.searchHasMore,
        state.searchLoadingMore,
        state.searchError,
    ) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            state.searchHasMore && !state.searchLoadingMore && state.searchError == null &&
                state.searchResults.isNotEmpty() && lastVisible >= state.searchResults.lastIndex - 3
        }
    }
    LaunchedEffect(shouldLoadMore, state.searchResults.size) {
        if (shouldLoadMore) viewModel.loadMoreSearch()
    }
    LaunchedEffect(Unit) {
        if (!state.searchHasSearched) focusRequester.requestFocus()
    }

    val pageGlass = !inPanel && LocalPageGlassEnabled.current
    val dockBackdropEnabled = LocalDockGlassEnabled.current
    val backdrop = rememberAppBlurBackdrop(pageGlass || dockBackdropEnabled)
    val glassBackdrop = backdrop.takeIf { pageGlass }
    val dockBackdropPublisher = LocalDockBackdropPublisher.current
    val backdropOwner = remember { Any() }
    DisposableEffect(dockBackdropPublisher, backdropOwner, backdrop) {
        dockBackdropPublisher?.invoke(backdropOwner, backdrop)
        onDispose { dockBackdropPublisher?.invoke(backdropOwner, null) }
    }
    val background = if (inPanel) Color.Transparent else LocalAppPageBackground.current
    val selectSource: (String) -> Unit = { sourceKey ->
        source = sourceKey
        when {
            keyword.isBlank() -> viewModel.clearSearch(sourceKey)
            state.searchHasSearched -> viewModel.search(keyword, sourceKey)
        }
    }
    val insets = if (inPanel) Modifier else Modifier
        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))
        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom))
    Scaffold(
        modifier = Modifier.fillMaxSize().background(background).then(insets),
        containerColor = background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val shade = remember(background) {
                Brush.verticalGradient(0f to background, 0.35f to background.copy(alpha = 0.72f), 1f to Color.Transparent)
            }
            Column(
                Modifier.fillMaxWidth()
                    .then(if (glassBackdrop != null) Modifier.background(shade) else Modifier)
                    .then(if (inPanel) Modifier else Modifier.statusBarsPadding()),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (glassBackdrop != null) {
                        GlassIconButton(onClick = onBack, backdrop = glassBackdrop, size = 48.dp) { Icon(Lucide.ArrowLeft, "返回") }
                    } else {
                        IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, "返回") }
                    }
                    val input: @Composable () -> Unit = {
                        InputField(
                            query = keyword,
                            onQueryChange = { value ->
                                keyword = value.take(searchInputMaxLength(source))
                                if (value.isBlank() && (state.searchHasSearched || state.searchKeyword.isNotEmpty())) {
                                    viewModel.clearSearch(source)
                                }
                            },
                            onSearch = submit,
                            expanded = focused,
                            onExpandedChange = { focused = it },
                            label = if (source == "bilibili") "视频关键词、链接或 BV 号" else "歌曲、歌手或专辑",
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                            color = if (glassBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                    if (glassBackdrop != null) {
                        GlassFloatingToolbar(
                            modifier = Modifier.weight(1f), backdrop = glassBackdrop, outSidePadding = PaddingValues(),
                            cornerRadius = 28.dp, content = input,
                        )
                    } else {
                        Box(Modifier.weight(1f)) { input() }
                    }
                }
                CompositionLocalProvider(LocalHeaderBackdrop provides glassBackdrop) {
                    AppTabRow(
                        tabs = searchSources.map { it.second },
                        selectedTabIndex = searchSources.indexOfFirst { it.first == source }.coerceAtLeast(0),
                        onTabSelected = { selectSource(searchSources[it].first) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
                    )
                }
            }
        },
    ) { padding ->
        val top = if (backdrop != null) padding.calculateTopPadding() else 0.dp
        val resultPadding = PaddingValues(top = top, bottom = AppSpacing.ListBottom)
        CompositionLocalProvider(LocalPageBackdrop provides glassBackdrop) {
            Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(requireNotNull(backdrop)) else Modifier.padding(padding))) {
                when {
                    !connected -> AppEmptyState(
                        Lucide.CloudOff,
                        "服务器未连接",
                        modifier = Modifier.padding(top = top),
                        summary = "连接服务器后才能搜索",
                        actionText = "服务器设置",
                        onAction = { navigator.open(AppRoute.Server) },
                    )
                    state.searchLoading -> AppLoadingState(Modifier.padding(top = top))
                    state.searchError != null && state.searchResults.isEmpty() && state.unifiedSearchGroups.isEmpty() ->
                        AppEmptyState(
                            Lucide.SearchX,
                            "搜索失败",
                            modifier = Modifier.padding(top = top),
                            summary = state.searchError,
                            actionText = "重试",
                            onAction = { viewModel.search(state.searchKeyword, state.searchSource) },
                        )
                    !state.searchHasSearched -> {
                        if (history.isEmpty()) {
                            AppEmptyState(
                                Lucide.Search,
                                "搜索全网音乐",
                                modifier = Modifier.padding(top = top),
                                summary = if (state.room != null) "点结果直接点歌，长列表可继续上滑加载" else "加入房间后可点歌，现在可以下载或收藏到歌单",
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().overScrollVertical(),
                                contentPadding = PaddingValues(top = top + 8.dp, bottom = AppSpacing.ListBottom, start = 16.dp, end = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                item(key = "history-header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Lucide.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                            Text("搜索历史", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                        }
                                        Text(
                                            "清空",
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(onClick = viewModel::clearSearchHistory)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                item(key = "history-chips") {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        history.forEach { item ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                                    .clickable {
                                                        keyword = item
                                                        submit(item)
                                                    }
                                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(item, style = MiuixTheme.textStyles.body2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .clickable { viewModel.removeSearchHistory(item) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Lucide.X, contentDescription = "移除 $item", modifier = Modifier.size(12.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.searchSource == "all" -> UnifiedSearchResults(state, viewModel, queueKeys, resultPadding, Modifier.fillMaxSize())
                    state.searchResults.isEmpty() -> AppEmptyState(
                        Lucide.SearchX,
                        "没有找到结果",
                        modifier = Modifier.padding(top = top),
                        summary = if (state.searchSource == "bilibili") "检查链接、BV 号或换个关键词" else "换个关键词或音源试试",
                    )
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollBar(state = listState, trackPadding = resultPadding)
                            .overScrollVertical(),
                        state = listState,
                        contentPadding = resultPadding,
                    ) {
                        items(state.searchResults, key = { it.queueIdentity() }) { track ->
                            MusicTrackItem(track, state, viewModel, queueKeys, multiLine = true)
                        }
                        item(key = "footer") {
                            when {
                                state.searchLoadingMore -> AppListLoadingFooter()
                                state.searchError != null -> AppListErrorFooter(
                                    "加载下一页失败，点击重试",
                                    viewModel::retrySearchPage,
                                )
                                !state.searchHasMore -> AppListEndFooter()
                            }
                        }
                    }
                }
            }
        }
    }
}
