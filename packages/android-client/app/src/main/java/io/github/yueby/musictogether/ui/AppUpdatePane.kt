package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.HardDriveDownload
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.BuildConfig
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.UpdateDownloadSource
import io.github.yueby.musictogether.ui.designsystem.AppDropdownPreference
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton

@Composable
fun AppUpdatePane(state: AppState, viewModel: MusicTogetherViewModel, padding: PaddingValues) {
    LaunchedEffect(Unit) {
        viewModel.checkForAppUpdate()
    }
    val update = state.updateInfo
    LazyColumn(
        modifier = Modifier.fillMaxSize().overScrollVertical(),
        contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp),
    ) {
        settingsGroup("版本信息", "version") {
            ArrowPreference(
                title = "当前版本 v${BuildConfig.VERSION_NAME}",
                summary = when {
                    state.updateChecking -> "正在检查更新…"
                    update != null -> "发现新版本 v${update.versionName}"
                    state.updateError != null -> "未能获取更新信息"
                    else -> "已是最新版本"
                },
                startAction = {
                    if (state.updateChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp).semantics { contentDescription = "正在检查更新" },
                            strokeWidth = 2.dp,
                        )
                    } else {
                        MiuixIcon(Lucide.HardDriveDownload, null, tint = MiuixTheme.colorScheme.primary)
                    }
                },
                onClick = viewModel::checkForAppUpdate,
                enabled = !state.updateChecking && !state.updateDownloading,
            )
        }
        if (update != null) {
            settingsGroup("下载设置", "source") {
                AppDropdownPreference(
                    title = "下载源",
                    items = listOf("GitHub", "ghfast.top"),
                    selectedIndex = UpdateDownloadSource.entries.indexOf(state.updateSource).coerceAtLeast(0),
                    enabled = !state.updateDownloading && !state.updateReadyToInstall,
                    onSelectedIndexChange = { index ->
                        UpdateDownloadSource.entries.getOrNull(index)?.let(viewModel::selectUpdateDownloadSource)
                    },
                )
            }
        }
        update?.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
            settingsGroup("更新内容", "notes") {
                var notesExpanded by remember(notes) { mutableStateOf(false) }
                val notesCollapsible = notes.lines().size > 10 || notes.length > 320
                Column {
                    MiuixText(
                        text = notes,
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = if (notesExpanded) Int.MAX_VALUE else 10,
                        overflow = if (notesExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                    if (notesCollapsible) {
                        MiuixTextButton(
                            text = if (notesExpanded) "收起" else "展开全部",
                            onClick = { notesExpanded = !notesExpanded },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
        if (update != null) {
            settingsGroup(null, "update-action") {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MiuixTextButton(
                            text = when {
                                state.updateReadyToInstall -> "安装更新"
                                state.updateDownloading -> state.updateDownloadProgress?.let { "正在下载 $it%" } ?: "正在下载…"
                                state.updateError != null -> "重新下载"
                                else -> "下载更新"
                            },
                            onClick = if (state.updateReadyToInstall) viewModel::installDownloadedUpdate else viewModel::downloadAppUpdate,
                            enabled = !state.updateDownloading || state.updateReadyToInstall,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        if (state.updateDownloading) {
                            MiuixTextButton(
                                text = "取消下载",
                                onClick = viewModel::cancelAppUpdateDownload,
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                    if (state.updateDownloading && !state.updateReadyToInstall) {
                        val progress = state.updateDownloadProgress
                        if (progress == null) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = progress.coerceIn(0, 100) / 100f,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        state.updateError?.let { message ->
            item(key = "error") {
                Column(Modifier.padding(horizontal = 28.dp, vertical = 4.dp)) {
                    MiuixText(
                        message,
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    MiuixTextButton(
                        text = "重试",
                        onClick = { if (update != null) viewModel.downloadAppUpdate() else viewModel.checkForAppUpdate() },
                        enabled = !state.updateDownloading && !state.updateChecking,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}
