package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.RefreshCw
import io.github.yueby.musictogether.ui.designsystem.AppTextAction
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import io.github.yueby.musictogether.ui.designsystem.AppListItem
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.DownloadQualityOption
import io.github.yueby.musictogether.model.audioQualityLabel
import io.github.yueby.musictogether.network.resolveMusicDownloadDirectory
import java.util.Locale

@Composable
internal fun MusicDownloadPane(state: AppState, viewModel: MusicTogetherViewModel) {
    val track = state.room?.currentTrack
    val download = state.musicDownload
    val context = LocalContext.current
    var directoryText by remember(state.musicDownloadDirectory) { mutableStateOf(state.musicDownloadDirectory) }
    val resolvedDirectory = remember(directoryText) { resolveMusicDownloadDirectory(directoryText) }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onMusicDownloadPermissionResult(granted)
    }

    fun startDownload(quality: String) {
        val needsLegacyPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsLegacyPermission) {
            if (viewModel.requestMusicDownloadPermission(quality)) {
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        } else {
            viewModel.downloadCurrentTrack(quality)
        }
    }

    fun retryIssue(issue: MusicDownloadIssue) {
        when (issue.retryTarget) {
            MusicDownloadRetryTarget.Options -> viewModel.loadMusicDownloadOptions()
            MusicDownloadRetryTarget.Download -> {
                val quality = issue.quality
                if (quality != null) startDownload(quality) else viewModel.loadMusicDownloadOptions()
            }
        }
    }

    LaunchedEffect(track?.id) {
        if (track != null) viewModel.loadMusicDownloadOptions()
    }
    DisposableEffect(Unit) {
        onDispose(viewModel::dismissMusicDownload)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            track?.let { "${it.title} · ${it.artist.joinToString(" / ")}" } ?: "暂无正在播放的歌曲",
            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (resolvedDirectory == null) {
            Text(
                "目录必须位于 /storage/emulated/0/Download",
                style = MiuixTheme.textStyles.paragraph,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppTextField(
                value = directoryText,
                onValueChange = { directoryText = it.take(240) },
                modifier = Modifier.weight(1f),
                label = "默认下载目录",
                singleLine = true,
            )
            Button(
                onClick = { viewModel.updateMusicDownloadDirectory(directoryText) },
                enabled = resolvedDirectory != null &&
                    resolvedDirectory.absolutePath != state.musicDownloadDirectory &&
                    download.downloadingQuality == null,
            ) {
                Icon(Lucide.Folder, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("保存")
            }
        }

        val issues = musicDownloadIssues(download)
        val awaitingPermission = download.permissionRequest?.awaitingResult == true
        when {
            track == null -> DownloadStatus("暂无正在播放的歌曲")
            download.trackId != track.id || download.optionsLoading -> Column(Modifier.fillMaxSize()) {
                DownloadStatus("正在获取可用音质", loading = true, modifier = Modifier.weight(1f))
                DownloadIssueList(issues, enabled = download.downloadingQuality == null && !awaitingPermission, onRetry = ::retryIssue)
            }
            download.optionsError != null -> Column(Modifier.fillMaxSize()) {
                DownloadStatus(
                    text = download.optionsError,
                    actionLabel = "重试获取音质",
                    action = viewModel::loadMusicDownloadOptions,
                    modifier = Modifier.weight(1f),
                )
                DownloadIssueList(issues, enabled = download.downloadingQuality == null && !awaitingPermission, onRetry = ::retryIssue)
            }
            download.options.isEmpty() -> Column(Modifier.fillMaxSize()) {
                DownloadStatus(
                    text = "当前歌曲暂无可下载音质",
                    actionLabel = "刷新音质",
                    action = viewModel::loadMusicDownloadOptions,
                    modifier = Modifier.weight(1f),
                )
                DownloadIssueList(issues, enabled = download.downloadingQuality == null && !awaitingPermission, onRetry = ::retryIssue)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                if (awaitingPermission) {
                    item(key = "permission-waiting") {
                        Text(
                            "正在等待存储权限授权，完成后将开始下载…",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
                item(key = "download-issues") {
                    DownloadIssueList(issues, enabled = download.downloadingQuality == null && !awaitingPermission, onRetry = ::retryIssue)
                }
                items(download.options, key = { it.quality }) { option ->
                    DownloadOptionRow(
                        option = option,
                        downloading = download.downloadingQuality == option.quality,
                        enabled = download.downloadingQuality == null && !awaitingPermission,
                        onDownload = { startDownload(option.quality) },
                        onCancel = viewModel::cancelMusicDownload,
                    )
                }
                item {
                    AppTextAction(
                        onClick = viewModel::loadMusicDownloadOptions,
                        enabled = download.downloadingQuality == null && !awaitingPermission,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp),
                    ) {
                        Icon(Lucide.RefreshCw, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("刷新音质")
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadOptionRow(
    option: DownloadQualityOption,
    downloading: Boolean,
    enabled: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    AppListItem(
        modifier = Modifier.fillMaxWidth(),
        headlineContent = {
            Text(
                audioQualityLabel(option.quality),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                listOfNotNull(
                    option.format,
                    option.actualBitrate?.let { "$it kbps" },
                    option.fileSize?.let(::formatDownloadSize),
                ).joinToString(" · ").ifBlank { "可下载" },
                style = MiuixTheme.textStyles.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        contentPadding = PaddingValues(vertical = 8.dp),
        trailingContent = {
            if (downloading) {
                Button(onClick = onCancel, minHeight = 48.dp) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("取消")
                }
            } else {
                Button(onClick = onDownload, enabled = enabled, minHeight = 48.dp) {
                    Icon(Lucide.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存")
                }
            }
        },
    )
}

@Composable
private fun DownloadIssueList(
    issues: List<MusicDownloadIssue>,
    enabled: Boolean,
    onRetry: (MusicDownloadIssue) -> Unit,
) {
    issues.forEach { issue ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Lucide.CircleAlert,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.error,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                issue.message,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.body2,
            )
            MiuixTextButton(
                text = if (issue.retryTarget == MusicDownloadRetryTarget.Options) "重试加载" else "重试",
                onClick = { onRetry(issue) },
                enabled = enabled,
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun DownloadStatus(
    text: String,
    loading: Boolean = false,
    actionLabel: String = "重试",
    action: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            else Icon(Lucide.CircleAlert, null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Text(
                text,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            action?.let { MiuixTextButton(text = actionLabel, onClick = it, modifier = Modifier.heightIn(min = 48.dp)) }
        }
    }
}

private fun formatDownloadSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L ->
        String.format(Locale.ROOT, "%.1f GB", bytes.toDouble() / (1024L * 1024L * 1024L))
    bytes >= 1024L * 1024L ->
        String.format(Locale.ROOT, "%.1f MB", bytes.toDouble() / (1024L * 1024L))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes.toDouble() / 1024L)
    else -> "$bytes B"
}
