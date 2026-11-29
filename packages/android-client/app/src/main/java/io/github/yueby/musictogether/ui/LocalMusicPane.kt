package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Trash2
import top.yukonga.miuix.kmp.utils.overScrollVertical
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListItem
import io.github.yueby.musictogether.ui.designsystem.AppRadii
import io.github.yueby.musictogether.ui.designsystem.AppSectionHeader
import io.github.yueby.musictogether.ui.designsystem.AppSpacing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.DownloadedTrack
import io.github.yueby.musictogether.player.PlayerUiState

@Composable
internal fun LocalMusicPane(
    state: AppState,
    viewModel: MusicTogetherViewModel,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val library = state.offlineLibrary
    val bottomInset = contentPadding.calculateBottomPadding()
    Column(Modifier.fillMaxSize()) {
        player.takeIf { it.localPlayback }?.let { localPlayer ->
            LocalPlaybackBar(player = localPlayer, viewModel = viewModel)
        }
        if (library.tracks.isEmpty() && library.downloads.isEmpty()) {
            AppEmptyState(
                icon = Lucide.Download,
                title = "暂无已下载歌曲",
                summary = "在歌曲的「更多」菜单里选择「下载」，离开房间后也能播放",
                modifier = Modifier.padding(bottom = bottomInset),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).overScrollVertical(),
                contentPadding = PaddingValues(top = 4.dp, bottom = AppSpacing.ListBottom + bottomInset),
            ) {
                if (library.downloads.isNotEmpty()) {
                    item(key = "downloads-header") {
                        AppSectionHeader("正在下载", alignedToCard = false)
                    }
                    items(library.downloads.entries.toList(), key = { it.key }) { (_, download) ->
                        download.track?.let { track ->
                            DownloadingTrackRow(track = track, progressPercent = download.progressPercent)
                        }
                    }
                    if (library.tracks.isNotEmpty()) {
                        item(key = "downloaded-header") {
                            AppSectionHeader("已下载", alignedToCard = false)
                        }
                    }
                }
                items(library.tracks, key = { it.key }) { downloaded ->
                    DownloadedTrackRow(
                        downloaded = downloaded,
                        onPlay = { viewModel.playDownloadedTrack(downloaded.track) },
                        onDelete = { viewModel.removeDownloadedTrack(downloaded.track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadingTrackRow(track: io.github.yueby.musictogether.model.Track, progressPercent: Int?) {
    AppListItem(
        leadingContent = {
            TrackCover(
                track = track,
                size = 48.dp,
                cornerRadius = AppRadii.CoverMedium,
                contentDescription = null,
            )
        },
        headlineContent = {
            Text(
                track.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
            )
        },
        supportingContent = {
            Column {
                Text(
                    progressPercent?.let { "正在下载 · $it%" } ?: "正在下载",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body2,
                )
                if (progressPercent == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                } else {
                    LinearProgressIndicator(
                        progress = progressPercent.coerceIn(0, 100) / 100f,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun LocalPlaybackBar(player: PlayerUiState, viewModel: MusicTogetherViewModel) {
    var seeking by remember(player.track?.id) { mutableStateOf(false) }
    var position by remember(player.track?.id) { mutableDoubleStateOf(player.positionSeconds) }
    val duration = maxOf(player.durationSeconds, player.track?.duration ?: 0.0).coerceAtLeast(1.0)
    LaunchedEffect(player.positionSeconds) {
        if (!seeking) position = player.positionSeconds
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal, vertical = 6.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Music, null, tint = MiuixTheme.colorScheme.primary)
                Text(
                    player.track?.title.orEmpty(),
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = viewModel::togglePlayback) {
                    Icon(if (player.playing) Lucide.Pause else Lucide.Play, "播放或暂停")
                }
            }
            Slider(
                value = position.coerceIn(0.0, duration).toFloat(),
                onValueChange = {
                    seeking = true
                    position = it.toDouble()
                },
                onValueChangeFinished = {
                    seeking = false
                    viewModel.seek(position)
                },
                valueRange = 0f..duration.toFloat(),
            )
        }
    }
}

@Composable
private fun DownloadedTrackRow(
    downloaded: DownloadedTrack,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val track = downloaded.track
    AppListItem(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay),
        leadingContent = {
            TrackCover(
                track = track,
                size = 48.dp,
                cornerRadius = AppRadii.CoverMedium,
                contentDescription = null,
            )
        },
        headlineContent = {
            Text(
                track.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
            )
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TrackPlatformBadge(track.source)
                Text(
                    "${track.artist.joinToString(" / ")} · ${formatOfflineSize(downloaded.sizeBytes)}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        },
        trailingContent = {
            IconButton(onClick = onDelete) {
                Icon(Lucide.Trash2, "删除本地歌曲", tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
            }
        },
    )
}

private fun formatOfflineSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> "${bytes / (1024L * 1024)} MB"
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
