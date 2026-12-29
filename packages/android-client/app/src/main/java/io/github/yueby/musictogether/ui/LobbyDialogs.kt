package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PasswordDialog(
    roomName: String,
    busy: Boolean = false,
    error: String? = null,
    onDismiss: () -> Unit,
    onInputChange: () -> Unit = {},
    onJoin: (String) -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    val canJoin = password.isNotBlank() && !busy
    val submit = { if (canJoin) onJoin(password) }
    AppDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = "加入 $roomName",
        confirmText = "加入",
        busy = busy,
        onConfirm = submit,
        confirmEnabled = canJoin,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                value = password,
                onValueChange = {
                    password = it.take(32)
                    if (error != null) onInputChange()
                },
                label = "房间密码",
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            if (!busy && error != null) {
                Text(
                    error,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}
