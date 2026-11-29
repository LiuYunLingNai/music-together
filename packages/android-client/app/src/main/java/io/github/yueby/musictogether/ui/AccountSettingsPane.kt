package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.DoorClosed
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.LogIn
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.UserRound
import io.github.yueby.musictogether.ui.designsystem.AppChip
import io.github.yueby.musictogether.ui.designsystem.AppTag
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AdminRoom
import io.github.yueby.musictogether.model.AdminUser
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.LocalAppWindowSheet
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppTextField

private enum class AdminSection { Users, Rooms, Proxy }

@Composable
fun AccountSettingsPane(
    state: AppState,
    viewModel: MusicTogetherViewModel,
) {
    AccountSection(state, viewModel)
}

@Composable
internal fun AccountSection(state: AppState, viewModel: MusicTogetherViewModel) {
    val profile = state.accountProfile
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(viewModel::uploadAvatar)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = if (LocalAppWindowSheet.current) {
            PaddingValues(vertical = 8.dp)
        } else {
            PaddingValues(20.dp)
        },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .then(
                            if (profile != null) {
                                Modifier.clickable(enabled = !state.accountBusy) { avatarPicker.launch("image/*") }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Lucide.UserRound,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                            tint = MiuixTheme.colorScheme.onSecondaryContainer,
                        )
                        if (profile?.avatarUrl != null) {
                            AsyncImage(
                                model = profile.avatarUrl,
                                contentDescription = "头像",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }
                    if (profile != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MiuixTheme.colorScheme.dividerLine, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Lucide.Camera,
                                contentDescription = "上传头像",
                                modifier = Modifier.size(13.dp),
                                tint = MiuixTheme.colorScheme.onSurface.copy(alpha = if (state.accountBusy) 0.38f else 1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        profile?.nickname ?: "访客身份",
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        profile?.id ?: "保存昵称后生成账号 ID",
                        style = MiuixTheme.textStyles.body2,
                        fontFamily = FontFamily.Monospace,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (profile?.role == "admin") {
                        AppTag("服务器管理员", Modifier.padding(top = 4.dp))
                    }
                }
                if (state.accountLoading || state.accountBusy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }

        item {
            SettingsTitle("个人资料")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = state.nickname,
                    onValueChange = viewModel::updateNickname,
                    modifier = Modifier.weight(1f),
                    label = "昵称",
                )
                AppButton(
                    text = "保存",
                    onClick = viewModel::saveNickname,
                    enabled = !state.accountBusy && state.nickname.isNotBlank() && state.nickname.trim() != profile?.nickname,
                )
            }
            if (profile == null) {
                Text(
                    "首次保存昵称后会创建正式账号，随后可设置账号 ID、头像和密码。",
                    style = MiuixTheme.textStyles.paragraph,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        if (profile != null) {
            item {
                AccountIdEditor(state, viewModel)
            }
        }

        item {
            AccountAccessControls(state, viewModel)
        }
    }
}

@Composable
private fun AccountIdEditor(state: AppState, viewModel: MusicTogetherViewModel) {
    val profile = state.accountProfile ?: return
    var accountId by remember(profile.id) { mutableStateOf(profile.id) }
    var currentPassword by remember(profile.id) { mutableStateOf("") }
    val normalized = accountId.trim().lowercase()
    val valid = Regex("^[a-z0-9_-]{3,32}$").matches(normalized)

    SettingsTitle("账号 ID")
    Spacer(Modifier.height(10.dp))
    AppTextField(
        value = accountId,
        onValueChange = { accountId = it.lowercase().take(32) },
        modifier = Modifier.fillMaxWidth(),
        label = "账号 ID（3-32 位小写字母、数字、_ 或 -）",
    )
    if (profile.hasPassword) {
        AppTextField(
            value = currentPassword,
            onValueChange = { currentPassword = it.take(128) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = "当前密码",
            visualTransformation = PasswordVisualTransformation(),
        )
    }
    AppButton(
        text = "保存账号 ID",
        onClick = { viewModel.updateAccountId(normalized, currentPassword.takeIf { it.isNotBlank() }) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        enabled = !state.accountBusy && valid && normalized != profile.id && (!profile.hasPassword || currentPassword.isNotBlank()),
    )
}

@Composable
private fun AccountAccessControls(state: AppState, viewModel: MusicTogetherViewModel) {
    val profile = state.accountProfile
    var newPassword by remember(profile?.id) { mutableStateOf("") }
    var loginId by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    SettingsTitle("账号安全")
    Spacer(Modifier.height(10.dp))
    if (profile?.hasPassword == true) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Lucide.Lock, null, tint = MiuixTheme.colorScheme.primary)
            Text("当前账号已启用密码", Modifier.weight(1f))
            Button(onClick = viewModel::logoutIdentity, enabled = !state.accountBusy) {
                Icon(Lucide.LogOut, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("退出")
            }
        }
        return
    }

    if (profile != null) {
        AppTextField(
            value = newPassword,
            onValueChange = { newPassword = it.take(128) },
            modifier = Modifier.fillMaxWidth(),
            label = "设置密码（至少 8 位）",
            visualTransformation = PasswordVisualTransformation(),
        )
        AppButton(
            text = "保护当前账号",
            onClick = { viewModel.setInitialPassword(newPassword) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = !state.accountBusy && newPassword.length >= 8,
        )
        HorizontalDivider(Modifier.padding(vertical = 18.dp))
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Lucide.LogIn, null)
        Text("登录已有账号", fontWeight = FontWeight.SemiBold)
    }
    AppTextField(
        value = loginId,
        onValueChange = { loginId = it.take(128) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        label = "账号 ID",
    )
    AppTextField(
        value = loginPassword,
        onValueChange = { loginPassword = it.take(128) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        label = "密码",
        visualTransformation = PasswordVisualTransformation(),
    )
    AppButton(
        text = "登录",
        onClick = { viewModel.loginIdentity(loginId, loginPassword) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        enabled = !state.accountBusy && loginId.isNotBlank() && loginPassword.isNotBlank(),
    )
}

@Composable
internal fun AdminManagementSection(state: AppState, viewModel: MusicTogetherViewModel) {
    var section by remember { mutableStateOf(AdminSection.Users) }
    var confirmation by remember { mutableStateOf<AdminConfirmation?>(null) }
    val passwords = remember { mutableStateMapOf<String, String>() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${state.adminUsers.size} 个账号 · ${state.adminRooms.size} 个活跃房间", Modifier.weight(1f))
            IconButton(onClick = viewModel::loadAdminData, enabled = !state.adminLoading) {
                if (state.adminLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Lucide.RefreshCw, "刷新")
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppChip(selected = section == AdminSection.Users, onClick = { section = AdminSection.Users }, label = { Text("账号") })
            AppChip(selected = section == AdminSection.Rooms, onClick = { section = AdminSection.Rooms }, label = { Text("房间") })
            AppChip(selected = section == AdminSection.Proxy, onClick = { section = AdminSection.Proxy }, label = { Text("代理") })
        }
        when (section) {
            AdminSection.Users -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!state.adminLoading && state.adminUsers.isEmpty()) {
                    item {
                        Text(
                            "暂无账号",
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                items(state.adminUsers, key = { it.id }) { user ->
                    AdminUserCard(
                        user = user,
                        currentUserId = state.accountProfile?.id,
                        password = passwords[user.id].orEmpty(),
                        working = state.adminWorkingId == user.id,
                        onPasswordChange = { passwords[user.id] = it.take(128) },
                        onResetPassword = { viewModel.resetAdminPassword(user.id, passwords[user.id].orEmpty()) },
                        onDelete = { confirmation = AdminConfirmation.DeleteUser(user) },
                    )
                }
            }
            AdminSection.Rooms -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!state.adminLoading && state.adminRooms.isEmpty()) {
                    item {
                        Text(
                            "暂无活跃房间",
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                items(state.adminRooms, key = { it.id }) { room ->
                    AdminRoomCard(
                        room = room,
                        working = state.adminWorkingId == room.id,
                        onDissolve = { confirmation = AdminConfirmation.DissolveRoom(room) },
                    )
                }
            }
            AdminSection.Proxy -> AudioProxyPolicySection(state, viewModel)
        }
    }

    confirmation?.let { action ->
        AppDialog(
            onDismissRequest = { confirmation = null },
            title = if (action is AdminConfirmation.DeleteUser) "删除账号" else "解散房间",
            confirmText = if (action is AdminConfirmation.DeleteUser) "删除" else "解散",
            destructive = true,
            onConfirm = {
                when (action) {
                    is AdminConfirmation.DeleteUser -> viewModel.deleteAdminUser(action.user.id)
                    is AdminConfirmation.DissolveRoom -> viewModel.dissolveAdminRoom(action.room.id)
                }
                confirmation = null
            },
        ) {
            Text(
                action.message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun AudioProxyPolicySection(state: AppState, viewModel: MusicTogetherViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SettingsTitle("音频传输")
        }
        item {
            Text(
                "B站始终通过服务器代理播放，Cookie 仅保留在服务端。",
                style = MiuixTheme.textStyles.paragraph,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        item {
            AudioProxyPolicyRow(
                label = "酷狗强制服务器代理",
                description = "关闭后明文资源优先直连，加密资源仍由服务器代理解密",
                checked = state.audioProxyPolicy.kugouForceProxy,
                enabled = state.adminWorkingId == null,
                onCheckedChange = viewModel::updateKugouForceProxy,
            )
        }
    }
}

@Composable
private fun AudioProxyPolicyRow(
    label: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(description, style = MiuixTheme.textStyles.paragraph, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun AdminUserCard(
    user: AdminUser,
    currentUserId: String?,
    password: String,
    working: Boolean,
    onPasswordChange: (String) -> Unit,
    onResetPassword: () -> Unit,
    onDelete: () -> Unit,
) {
    val canDelete = !working && user.id != currentUserId
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        user.nickname.ifBlank { "未设置昵称" },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        user.id,
                        fontFamily = FontFamily.Monospace,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (user.role == "admin") AppTag("管理员")
                IconButton(onClick = onDelete, enabled = canDelete) {
                    Icon(
                        Lucide.Trash2,
                        "删除账号",
                        tint = MiuixTheme.colorScheme.error.copy(alpha = if (canDelete) 1f else 0.35f),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    modifier = Modifier.weight(1f),
                    label = "新密码（至少 8 位）",
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Button(onClick = onResetPassword, enabled = !working && password.length >= 8) { Text("重置") }
            }
        }
    }
}

@Composable
private fun AdminRoomCard(room: AdminRoom, working: Boolean, onDissolve: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.DoorClosed, null, tint = MiuixTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(room.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${room.id} · ${room.userCount} 人 · ${if (room.hidden) "隐藏" else "公开"} · " +
                        "${if (room.permanent) "永久" else "临时"}${room.currentTrackTitle?.let { " · $it" }.orEmpty()}",
                    style = MiuixTheme.textStyles.paragraph,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(onClick = onDissolve, enabled = !working) { Text("解散") }
        }
    }
}

@Composable
private fun SettingsTitle(text: String) {
    Text(text, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.SemiBold)
}

private sealed interface AdminConfirmation {
    val message: String

    data class DeleteUser(val user: AdminUser) : AdminConfirmation {
        override val message = "确定删除账号 ${user.id}？该操作会同时移除其持久化资料。"
    }

    data class DissolveRoom(val room: AdminRoom) : AdminConfirmation {
        override val message = "确定解散房间 ${room.name}（${room.id}）？"
    }
}
