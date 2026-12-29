package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.AudioLines
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Gauge
import com.composables.icons.lucide.Pin
import com.composables.icons.lucide.RefreshCcw
import com.composables.icons.lucide.Timer
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import io.github.yueby.musictogether.ui.designsystem.AppButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.RoomSettingFields
import io.github.yueby.musictogether.model.availableAudioQualities
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import io.github.yueby.musictogether.ui.designsystem.AppDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun RoomSettingsPane(state: AppState, viewModel: MusicTogetherViewModel, padding: PaddingValues) {
    val room = state.room ?: return
    val permissions = resolveRoomSettingsPermissions(
        room = room,
        userId = state.userId,
        accountProfileRole = state.accountProfile?.role,
    )
    MiuixRoomSettingsPane(state, permissions, viewModel, padding)
}

@Composable
private fun MiuixRoomSettingsPane(
    state: AppState,
    permissions: RoomSettingsPermissions,
    viewModel: MusicTogetherViewModel,
    padding: PaddingValues,
) {
    val room = state.room ?: return
    val qualityOptions = remember { availableAudioQualities() }
    val selectedQuality = qualityOptions.indexOfFirst { it.value == room.audioQuality }.coerceAtLeast(0)
    val syncDriftMs = (state.syncDriftSeconds * 1000).roundToInt()
    val sync = state.roomSettingsSync
    var intervalDraft by remember { mutableStateOf<Int?>(null) }
    val intervalSeconds = intervalDraft ?: state.syncPacketIntervalSeconds
    LazyColumn(
        modifier = Modifier.fillMaxSize().overScrollVertical(),
        contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp),
    ) {
        item {
            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiuixText(room.name, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.SemiBold)
                    MiuixText(
                        buildString {
                            append("房间号 ").append(room.id).append(" · ").append(room.users.size).append(" 人在线")
                            if (room.hasPassword) append(" · 需要密码")
                            if (room.hidden) append(" · 已隐藏")
                        },
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Column(
                        Modifier.padding(top = 12.dp).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppButton(
                            "分享房间",
                            viewModel::openRoomShare,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        )
                        AppButton(
                            "复制链接",
                            viewModel::copyRoomLink,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            primary = false,
                        )
                    }
                }
            }
        }
        settingsGroup("同步状态", "sync") {
            SliderPreference(
                value = intervalSeconds.toFloat(),
                onValueChange = { intervalDraft = it.roundToInt().coerceIn(1, 60) },
                onValueChangeFinished = {
                    val committed = intervalDraft
                    intervalDraft = null
                    if (committed != null && committed != state.syncPacketIntervalSeconds) {
                        viewModel.updateSyncPacketInterval(committed)
                    }
                },
                title = "同步数据间隔",
                summary = "时钟数据包和播放校准包的发送间隔",
                valueText = "$intervalSeconds 秒",
                valueRange = 1f..60f,
                steps = 58,
                startAction = { MiuixIcon(Lucide.Timer, null, tint = MiuixTheme.colorScheme.primary) },
            )
            ArrowPreference(
                title = "同步偏移",
                summary = if (syncDriftMs > 0) "+${syncDriftMs}ms" else "${syncDriftMs}ms",
                startAction = { MiuixIcon(Lucide.RefreshCcw, null, tint = MiuixTheme.colorScheme.primary) },
            )
        }
        settingsGroup("播放与同步", "playback") {
            SwitchPreference(
                title = "自动变速校准",
                summary = "以最多 ±1% 的速度差平滑消除本机播放偏移",
                checked = state.playbackTempoSyncEnabled,
                onCheckedChange = viewModel::updatePlaybackTempoSync,
                startAction = { MiuixIcon(Lucide.Gauge, null, tint = MiuixTheme.colorScheme.primary) },
            )
            if (!state.playbackTempoSyncEnabled) {
                SwitchPreference(
                    title = "大偏差直接同步",
                    summary = "连续确认明显漂移后直接定位",
                    checked = state.playbackHardSeekSyncEnabled,
                    onCheckedChange = viewModel::updatePlaybackHardSeekSync,
                    startAction = { MiuixIcon(Lucide.RefreshCcw, null, tint = MiuixTheme.colorScheme.primary) },
                )
            }
            val qualityPending = sync.isPending(RoomSettingFields.AUDIO_QUALITY)
            val qualityError = sync.errorFor(RoomSettingFields.AUDIO_QUALITY)
            AppDropdownPreference(
                title = "播放音质",
                summary = when {
                    qualityPending -> "正在保存…"
                    permissions.canAdjustAudioQuality -> "切换后对下一首歌生效"
                    else -> "当前账号无修改权限"
                },
                items = qualityOptions.map { it.label },
                selectedIndex = selectedQuality,
                enabled = permissions.canAdjustAudioQuality && !qualityPending,
                onSelectedIndexChange = { index ->
                    qualityOptions.getOrNull(index)?.let { viewModel.updateRoomAudioQuality(it.value) }
                },
                startAction = {
                    MiuixIcon(
                        Lucide.AudioLines,
                        null,
                        tint = MiuixTheme.colorScheme.primary.copy(alpha = if (permissions.canAdjustAudioQuality) 1f else 0.38f),
                    )
                },
            )
            if (qualityError != null && !qualityPending) {
                SettingErrorText(qualityError)
            }
        }
        settingsGroup("房间可见性与权限", "visibility") {
            val manageIconTint = MiuixTheme.colorScheme.primary.copy(alpha = if (permissions.canManageAllSettings) 1f else 0.38f)
            RoomSettingSwitch(
                title = "隐藏房间",
                summary = if (room.hidden) "不在公开大厅显示" else "当前显示在公开大厅",
                checked = room.hidden,
                enabled = permissions.canManageAllSettings,
                pending = sync.isPending(RoomSettingFields.HIDDEN),
                error = sync.errorFor(RoomSettingFields.HIDDEN),
                onCheckedChange = { viewModel.updateRoomHidden(it) },
                startAction = { MiuixIcon(Lucide.EyeOff, null, tint = manageIconTint) },
            )
            RoomSettingSwitch(
                title = "永久房间",
                summary = if (room.permanent) "空房不会自动回收" else "空置一分钟后自动回收",
                checked = room.permanent,
                enabled = permissions.canManageAllSettings,
                pending = sync.isPending(RoomSettingFields.PERMANENT),
                error = sync.errorFor(RoomSettingFields.PERMANENT),
                onCheckedChange = { viewModel.updateRoomPermanent(it) },
                startAction = { MiuixIcon(Lucide.Pin, null, tint = manageIconTint) },
            )
            if (permissions.canManageAllSettings) {
                RoomSettingSwitch(
                    title = "临时管理员删除单曲",
                    summary = "允许临时管理员删除播放列表中的单曲",
                    checked = room.allowTemporaryAdminTrackRemoval,
                    enabled = true,
                    pending = sync.isPending(RoomSettingFields.TEMP_ADMIN_TRACK_REMOVAL),
                    error = sync.errorFor(RoomSettingFields.TEMP_ADMIN_TRACK_REMOVAL),
                    onCheckedChange = { viewModel.updateTemporaryAdminTrackRemoval(it) },
                )
                RoomSettingSwitch(
                    title = "临时管理员清空歌单",
                    summary = "允许临时管理员清空整个播放列表",
                    checked = room.allowTemporaryAdminQueueClear,
                    enabled = true,
                    pending = sync.isPending(RoomSettingFields.TEMP_ADMIN_QUEUE_CLEAR),
                    error = sync.errorFor(RoomSettingFields.TEMP_ADMIN_QUEUE_CLEAR),
                    onCheckedChange = { viewModel.updateTemporaryAdminQueueClear(it) },
                )
            }
        }
        item {
            MiuixSmallTitle(text = "私人漫游")
            Column(Modifier.padding(horizontal = 12.dp)) {
                val roamingPending = RoomSettingFields.roaming.filter(sync::isPending)
                val roamingError = RoomSettingFields.roaming.firstNotNullOfOrNull(sync::errorFor)
                MiuixRoomRoamingSettings(
                    state = state,
                    canManage = permissions.canManageAllSettings && roamingPending.isEmpty(),
                    onEnabledChange = { viewModel.updateRoamingEnabled(it) },
                    onSourceChange = { viewModel.updateRoamingSource(it) },
                    onModeChange = { viewModel.updateRoamingMode(it) },
                )
                if (roamingPending.isNotEmpty()) {
                    MiuixText(
                        "正在保存…",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else if (roamingError != null) {
                    SettingErrorText(roamingError)
                }
            }
        }
    }
}

@Composable
private fun RoomSettingSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean,
    pending: Boolean,
    error: String?,
    onCheckedChange: (Boolean) -> Unit,
    startAction: (@Composable () -> Unit)? = null,
) {
    SwitchPreference(
        title = title,
        summary = when {
            pending -> "正在保存…"
            error != null -> error
            else -> summary
        },
        summaryColor = BasicComponentDefaults.summaryColor(
            color = if (error != null && !pending) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            disabledColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        ),
        checked = checked,
        enabled = enabled && !pending,
        onCheckedChange = onCheckedChange,
        startAction = startAction,
        endActions = {
            if (pending) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        },
    )
}

@Composable
private fun SettingErrorText(message: String) {
    MiuixText(
        message,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.error,
    )
}
