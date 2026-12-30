package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.User
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppRadii
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun DiscoverPane(
    viewModel: MusicTogetherViewModel,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val navigator = LocalAppNavigator.current
    val catalog by viewModel.catalogState.collectAsStateWithLifecycle()
    val discover = catalog.discover
    LaunchedEffect(Unit) { viewModel.loadDiscover() }
    val home = discover.home
    val bottomInset = contentPadding.calculateBottomPadding()
    when {
        home == null && discover.error != null -> AppEmptyState(
            icon = Lucide.CircleAlert,
            title = "发现页加载失败",
            summary = discover.error,
            actionText = "重试",
            onAction = { viewModel.loadDiscover(force = true) },
            modifier = Modifier.padding(contentPadding),
        )
        home == null -> AppLoadingState(modifier = Modifier.padding(contentPadding))
        home.radar.isEmpty() && home.artists.isEmpty() && home.albums.isEmpty() && home.failed.isEmpty() -> AppEmptyState(
            icon = Lucide.Compass,
            title = "暂无推荐内容",
            summary = "稍后刷新试试",
            actionText = "刷新",
            onAction = { viewModel.loadDiscover(force = true) },
            modifier = Modifier.padding(contentPadding),
        )
        else -> PullToRefresh(
            isRefreshing = discover.loading,
            onRefresh = { viewModel.loadDiscover(force = true) },
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + 8.dp),
            refreshTexts = listOf("下拉刷新", "松开刷新", "正在刷新", "刷新完成"),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().overScrollVertical(),
                contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + 6.dp, bottom = AppSpacing.ListBottom + bottomInset),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
            if (home.radar.isNotEmpty()) {
                item(key = "radar") {
                    DiscoverSection("雷达歌单") {
                        items(home.radar, key = { "radar:${it.id}" }) { playlist ->
                            DiscoverCard(playlist.cover, playlist.name, playlist.creator, 128.dp, false) {
                                navigator.openPlaylist(playlist)
                            }
                        }
                    }
                }
            }
            if (home.artists.isNotEmpty()) {
                item(key = "artists") {
                    DiscoverSection("热门歌手") {
                        items(home.artists, key = { "artist:${it.id}" }) { artist ->
                            DiscoverCard(artist.cover, artist.name, null, 96.dp, true) {
                                navigator.openArtist(artist.source, artist.id)
                            }
                        }
                    }
                }
            }
            if (home.albums.isNotEmpty()) {
                item(key = "albums") {
                    DiscoverSection("新碟上架") {
                        items(home.albums, key = { "album:${it.id}" }) { album ->
                            DiscoverCard(album.cover, album.name, album.creator, 128.dp, false) {
                                navigator.openPlaylist(album)
                            }
                        }
                    }
                }
            }
                if (home.failed.isNotEmpty()) {
                    item(key = "failed") {
                        Text(
                            "部分栏目暂时加载失败",
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSection(title: String, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = AppSpacing.PageHorizontal),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppSpacing.PageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun DiscoverCard(
    cover: String,
    title: String,
    subtitle: String?,
    size: Dp,
    circle: Boolean,
    onClick: () -> Unit,
) {
    val imageShape = if (circle) CircleShape else RoundedCornerShape(AppRadii.CoverHero)
    Column(
        Modifier
            .width(size)
            .clip(RoundedCornerShape(AppRadii.CoverHero))
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(imageShape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (circle) Lucide.User else Lucide.Music,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
            )
            if (cover.isNotBlank()) {
                AsyncImage(
                    model = cover,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Text(
            title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circle) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
        )
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
