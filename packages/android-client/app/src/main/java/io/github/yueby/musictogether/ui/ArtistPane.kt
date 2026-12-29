package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Disc3
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.User
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppListLoadingFooter
import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.Artist
import io.github.yueby.musictogether.model.queueIdentity
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun ArtistPane(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    padding: PaddingValues,
) {
    val navigator = LocalAppNavigator.current
    val catalog by viewModel.catalogState.collectAsStateWithLifecycle()
    val artistState = catalog.artist ?: return
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var descriptionExpanded by rememberSaveable { mutableStateOf(false) }
    val queueKeys = rememberQueueKeys(state)

    when {
        artistState.loading -> AppLoadingState(Modifier.padding(top = padding.calculateTopPadding()))
        artistState.error != null && artistState.artist == null -> AppEmptyState(
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
            icon = Lucide.CircleAlert,
            title = "歌手信息加载失败",
            summary = artistState.error,
            actionText = "重试",
            onAction = { viewModel.openArtist(artistState.source, artistState.id) },
        )
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize().overScrollVertical(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = AppSpacing.ListBottom),
        ) {
            artistState.artist?.let { artist ->
                item(key = "header") {
                    ArtistHeader(artist, descriptionExpanded) { descriptionExpanded = !descriptionExpanded }
                }
            }
            item(key = "tabs") {
                AppTabRow(
                    tabs = listOf("热门歌曲", "专辑"),
                    selectedTabIndex = tab,
                    onTabSelected = { tab = it },
                    modifier = Modifier.padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp),
                )
            }
            if (tab == 0) {
                if (artistState.songs.isEmpty() && artistState.songsError == null) {
                    item(key = "songs-empty") { AppEmptyState(Lucide.Music, "暂无歌曲") }
                }
                items(artistState.songs, key = { "song:${it.queueIdentity()}" }) { track ->
                    MusicTrackItem(track = track, state = state, viewModel = viewModel, queueKeys = queueKeys)
                }
                if (artistState.songsHasMore || artistState.songsError != null) {
                    item(key = "songs-more") {
                        when {
                            artistState.loadingMoreSongs -> AppListLoadingFooter()
                            artistState.songsError != null -> AppListErrorFooter("加载更多歌曲失败，点击重试", viewModel::loadMoreArtistSongs)
                            else -> {
                                LaunchedEffect(artistState.songs.size) { viewModel.loadMoreArtistSongs() }
                                AppListLoadingFooter()
                            }
                        }
                    }
                }
            } else {
                if (artistState.albums.isEmpty() && artistState.albumsError == null) {
                    item(key = "albums-empty") { AppEmptyState(Lucide.Disc3, "暂无专辑") }
                }
                items(artistState.albums, key = { "album:${it.source}:${it.id}" }) { album ->
                    PlaylistRow(album) { navigator.openPlaylist(album) }
                }
                if (artistState.albumsHasMore || artistState.albumsError != null) {
                    item(key = "albums-more") {
                        when {
                            artistState.loadingMoreAlbums -> AppListLoadingFooter()
                            artistState.albumsError != null -> AppListErrorFooter("加载更多专辑失败，点击重试", viewModel::loadMoreArtistAlbums)
                            else -> {
                                LaunchedEffect(artistState.albums.size) { viewModel.loadMoreArtistAlbums() }
                                AppListLoadingFooter()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistHeader(artist: Artist, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Lucide.User,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                )
                if (artist.cover.isNotBlank()) {
                    AsyncImage(
                        model = artist.cover,
                        contentDescription = artist.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    artist.name,
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val counts = listOfNotNull(
                    artist.songCount?.let { "$it 首歌" },
                    artist.albumCount?.let { "$it 张专辑" },
                ).joinToString(" · ")
                if (counts.isNotEmpty()) {
                    Text(
                        counts,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        artist.description?.takeIf { it.isNotBlank() }?.let { description ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggle)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    description,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (description.length > 72 || expanded) {
                    Text(
                        if (expanded) "收起简介" else "展开全部",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
