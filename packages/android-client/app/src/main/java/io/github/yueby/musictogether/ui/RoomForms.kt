package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.ConnectionStatus
import io.github.yueby.musictogether.model.RoomEntryKind
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CreateRoomForm(state: AppState, viewModel: MusicTogetherViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var serverUrl by rememberSaveable { mutableStateOf(state.selectedServerUrl) }
    val entry = state.roomEntry
    val busy = entry.busy && entry.kind == RoomEntryKind.Create
    val error = entry.error?.takeIf { entry.kind == RoomEntryKind.Create }
    val validServer = state.servers.any { it.url == serverUrl }
    val canSubmit = validServer && !busy
    val submit = {
        if (canSubmit) viewModel.createRoomOnServer(serverUrl, name, password)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        if (state.servers.size > 1) {
            SmallTitle(text = "服务器")
            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                state.servers.forEach { server ->
                    RadioButtonPreference(
                        title = server.url.removePrefix("https://").removePrefix("http://"),
                        summary = when (server.status) {
                            ConnectionStatus.Connected -> "已连接"
                            ConnectionStatus.Connecting -> "连接中"
                            ConnectionStatus.Disconnected -> "未连接，创建时自动连接"
                        },
                        selected = serverUrl == server.url,
                        onClick = {
                            serverUrl = server.url
                            if (error != null) viewModel.clearRoomEntryError()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        SmallTitle(text = "房间信息")
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = name,
                onValueChange = {
                    name = it.take(30)
                    if (error != null) viewModel.clearRoomEntryError()
                },
                label = "房间名（可选）",
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            AppTextField(
                value = password,
                onValueChange = {
                    password = it.take(32)
                    if (error != null) viewModel.clearRoomEntryError()
                },
                label = "房间密码",
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Text(
                "可选，留空即公开加入。",
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                "创建后你将成为房主，可在「房间与同步」里调整音质、可见性和权限。",
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (error != null) {
                Text(
                    error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            AppButton(
                text = "创建房间",
                onClick = submit,
                enabled = validServer,
                busy = busy,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun JoinRoomForm(state: AppState, viewModel: MusicTogetherViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val entry = state.roomEntry
    val busy = entry.busy && entry.kind == RoomEntryKind.Join
    val error = entry.error?.takeIf { entry.kind == RoomEntryKind.Join }
    val canSubmit = input.isNotBlank() && state.servers.isNotEmpty() && !busy
    val submit = {
        if (canSubmit) viewModel.joinRoomInput(input.trim(), password)
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppTextField(
            value = input,
            onValueChange = {
                input = it.take(512)
                if (error != null) viewModel.clearRoomEntryError()
            },
            label = "房间号或邀请链接",
            singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        AppTextField(
            value = password,
            onValueChange = {
                password = it.take(32)
                if (error != null) viewModel.clearRoomEntryError()
            },
            label = "房间密码（没有可留空）",
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        Text(
            "支持粘贴网页邀请链接、应用链接或直接输入房间号。",
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (error != null) {
            Text(
                error,
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
        AppButton(
            text = "加入房间",
            onClick = submit,
            enabled = input.isNotBlank() && state.servers.isNotEmpty(),
            busy = busy,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
