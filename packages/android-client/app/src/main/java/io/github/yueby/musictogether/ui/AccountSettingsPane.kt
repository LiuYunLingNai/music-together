package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.DoorClosed
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.LogIn
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.UserRound
import io.github.yueby.musictogether.ui.designsystem.AppTabRow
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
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
            PaddingValues(vertical = 12.dp)
        },
    ) {
        item(key = "profile-header") {
            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 6.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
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
        }

        settingsGroup("个人资料", "profile") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = state.nickname,
                    onValueChange = viewModel::updateNickname,
                    modifier = Modifier.fillMaxWidth(),
                    label = "昵称",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                if (state.nickname.trim() != profile?.nickname && state.nickname.isNotBlank()) {
                    Text("昵称尚未保存，创建或加入房间时会尝试同步。", style = MiuixTheme.textStyles.footnote1)
                }
                AppButton(
                    text = "保存",
                    onClick = viewModel::saveNickname,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !state.accountBusy && state.nickname.isNotBlank() && state.nickname.trim() != profile?.nickname,
                )
                if (profile == null) {
                    Text(
                        "首次保存昵称后会创建正式账号，随后可设置账号 ID、头像和密码。",
                        style = MiuixTheme.textStyles.paragraph,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        if (profile != null) {
            settingsGroup("账号 ID", "account-id") {
                AccountIdEditor(state, viewModel)
            }
        }

        settingsGroup("账号安全", "security") {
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

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppTextField(
            value = accountId,
            onValueChange = { accountId = it.lowercase().take(32) },
            modifier = Modifier.fillMaxWidth(),
            label = "账号 ID",
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                imeAction = if (profile.hasPassword) ImeAction.Next else ImeAction.Done,
            ),
        )
        Text(
            "3–32 位小写字母、数字、_ 或 -",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (profile.hasPassword) {
            AppTextField(
                value = currentPassword,
                onValueChange = { currentPassword = it.take(128) },
                modifier = Modifier.fillMaxWidth(),
                label = "当前密码",
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            )
        }
        AppButton(
            text = "保存账号 ID",
            onClick = { viewModel.updateAccountId(normalized, currentPassword.takeIf { it.isNotBlank() }) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = !state.accountBusy && valid && normalized != profile.id && (!profile.hasPassword || currentPassword.isNotBlank()),
        )
    }
}

@Composable
private fun AccountAccessControls(state: AppState, viewModel: MusicTogetherViewModel) {
    val profile = state.accountProfile
    var confirmLogout by remember(state.selectedServerUrl, profile?.id) { mutableStateOf(false) }
    if (confirmLogout && profile != null) {
        AppDialog(
            title = "退出当前账号",
            confirmText = "退出",
            destructive = true,
            confirmEnabled = !state.accountBusy,
            onDismissRequest = { confirmLogout = false },
            onConfirm = {
                confirmLogout = false
                viewModel.logoutIdentity()
            },
        ) { Text("退出「${profile.nickname}」后将离开房间，清空本机昵称并以访客身份重新连接。") }
    }
    var newPassword by remember(profile?.id) { mutableStateOf("") }
    var loginId by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (profile?.hasPassword == true) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Lucide.Lock, null, tint = MiuixTheme.colorScheme.primary)
                Text("当前账号已启用密码", Modifier.weight(1f))
            }
            AppButton(
                text = "退出当前账号",
                onClick = { confirmLogout = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !state.accountBusy,
                primary = false,
            )
            return@Column
        }

        if (profile != null) {
            AppTextField(
                value = newPassword,
                onValueChange = { newPassword = it.take(128) },
                modifier = Modifier.fillMaxWidth(),
                label = "新密码",
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            )
            Text(
                "至少 8 位",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            AppButton(
                text = "保护当前账号",
                onClick = { viewModel.setInitialPassword(newPassword) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !state.accountBusy && newPassword.length >= 8,
            )
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.LogIn, null)
            Text("登录已有账号", fontWeight = FontWeight.SemiBold)
        }
        AppTextField(
            value = loginId,
            onValueChange = { loginId = it.take(128) },
            modifier = Modifier.fillMaxWidth(),
            label = "账号 ID",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        )
        AppTextField(
            value = loginPassword,
            onValueChange = { loginPassword = it.take(128) },
            modifier = Modifier.fillMaxWidth(),
            label = "密码",
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        )
        AppButton(
            text = "登录",
            onClick = { viewModel.loginIdentity(loginId, loginPassword) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = !state.accountBusy && loginId.isNotBlank() && loginPassword.isNotBlank(),
        )
    }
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
            HapticIconButton(onClick = viewModel::loadAdminData, enabled = !state.adminLoading) {
                if (state.adminLoading) {
                    CircularProgressIndicator(
                        Modifier.size(20.dp).semantics { contentDescription = "正在加载管理数据" },
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Lucide.RefreshCw, "刷新账号与房间")
                }
            }
        }
        AppTabRow(
            tabs = listOf("账号", "房间", "代理"),
            selectedTabIndex = section.ordinal,
            onTabSelected = { section = AdminSection.entries[it] },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        )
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
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        item(key = "audio-proxy-info") {
            Text(
                "B站始终通过服务器代理播放，Cookie 仅保留在服务端。",
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
                style = MiuixTheme.textStyles.paragraph,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        settingsGroup("音频传输", "audio-proxy") {
            SwitchPreference(
                title = "酷狗强制服务器代理",
                summary = "关闭后明文资源优先直连，加密资源仍由服务器代理解密",
                checked = state.audioProxyPolicy.kugouForceProxy,
                enabled = state.adminWorkingId == null,
                onCheckedChange = viewModel::updateKugouForceProxy,
            )
        }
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
                HapticIconButton(onClick = onDelete, enabled = canDelete) {
                    Icon(
                        Lucide.Trash2,
                        "删除账号",
                        tint = MiuixTheme.colorScheme.error.copy(alpha = if (canDelete) 1f else 0.35f),
                    )
                }
            }
            AppTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = "新密码（至少 8 位）",
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            )
            Button(
                onClick = onResetPassword,
                enabled = !working && password.length >= 8,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("重置") }
        }
    }
}

@Composable
private fun AdminRoomCard(room: AdminRoom, working: Boolean, onDissolve: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.DoorClosed, null, tint = MiuixTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(room.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${room.id} · ${room.userCount} 人 · ${if (room.hidden) "隐藏" else "公开"} · " +
                            "${if (room.permanent) "永久" else "临时"}${room.currentTrackTitle?.let { " · $it" }.orEmpty()}",
                        style = MiuixTheme.textStyles.paragraph,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Button(
                onClick = onDissolve,
                enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("解散") }
        }
    }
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
