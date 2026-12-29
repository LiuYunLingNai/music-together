package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField

internal const val AppDialogMaxHeightFraction = 0.8f

internal fun appDialogMaxContentHeight(containerHeight: Dp, fraction: Float = AppDialogMaxHeightFraction): Dp =
    if (containerHeight <= 0.dp) 0.dp else (containerHeight * fraction.coerceIn(0f, 1f)).coerceAtLeast(0.dp)

@Composable
fun AppDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    dismissText: String? = "取消",
    busy: Boolean = false,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalPageBackdrop.current
    // WindowDialog/GlassDialog already apply IME and navigation bar padding; keep only a max height cap here.
    val maxContentHeight = with(LocalDensity.current) {
        appDialogMaxContentHeight(LocalWindowInfo.current.containerSize.height.toDp())
    }
    if (backdrop != null && !LocalAppWindowSheet.current) {
        GlassDialog(show = true, title = title, backdrop = backdrop, onDismissRequest = onDismissRequest) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = maxContentHeight),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    CompositionLocalProvider(LocalInGlassSurface provides true) { content() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    dismissText?.let { label ->
                        GlassDialogButton(
                            onClick = onDismissRequest,
                            modifier = Modifier.weight(1f),
                            enabled = !busy,
                        ) { Text(label) }
                    }
                    GlassDialogButton(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).busyState(busy),
                        enabled = confirmEnabled && !busy,
                        role = if (destructive) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Primary,
                    ) {
                        if (busy) ButtonLabel(confirmText, busy = true, glass = true) else Text(confirmText)
                    }
                }
            }
        }
        return
    }
    val confirmColors = if (destructive) {
        ButtonDefaults.textButtonColors(
            color = MiuixTheme.colorScheme.error,
            disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.38f),
            textColor = Color.White,
            disabledTextColor = Color.White.copy(alpha = 0.6f),
        )
    } else {
        ButtonDefaults.textButtonColorsPrimary()
    }
    WindowDialog(
        show = true,
        title = title,
        backgroundColor = appOverlaySurfaceColor(),
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = maxContentHeight),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) { content() }
            Row(Modifier.fillMaxWidth()) {
                dismissText?.let { label ->
                    MiuixTextButton(
                        text = label,
                        onClick = onDismissRequest,
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    MiuixTextButton(
                        text = confirmText,
                        onClick = onConfirm,
                        enabled = confirmEnabled && !busy,
                        modifier = Modifier.fillMaxWidth().busyState(busy),
                        colors = if (busy) confirmColors.copy(disabledTextColor = Color.Transparent) else confirmColors,
                    )
                    if (busy) ButtonProgress()
                }
            }
        }
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    useLabelAsPlaceholder: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    if (LocalInGlassSurface.current) {
        GlassTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.padding(vertical = 2.dp),
            enabled = enabled,
            readOnly = readOnly,
            label = label,
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            singleLine = singleLine,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            trailingIcon = trailingIcon,
        )
        return
    }
    MiuixTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.padding(vertical = 2.dp),
        enabled = enabled,
        readOnly = readOnly,
        label = label,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        singleLine = singleLine,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        trailingIcon = trailingIcon,
    )
}

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    busy: Boolean = false,
) {
    val glass = LocalInGlassSurface.current
    val active = enabled && !busy
    val buttonModifier = modifier.busyState(busy)
    if (glass) {
        GlassDialogButton(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = active,
            role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal,
        ) { ButtonLabel(text, busy, glass) }
    } else {
        Button(
            onClick = onClick,
            modifier = buttonModifier,
            enabled = active,
            minHeight = 48.dp,
            colors = if (primary) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
        ) { ButtonLabel(text, busy, glass) }
    }
}

private fun Modifier.busyState(busy: Boolean): Modifier =
    if (busy) semantics {
        stateDescription = "处理中"
        liveRegion = LiveRegionMode.Polite
    } else this

@Composable
private fun ButtonLabel(text: String, busy: Boolean, glass: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text = text,
            modifier = Modifier.alpha(if (busy) 0f else 1f),
            style = if (glass) MiuixTheme.textStyles.body1 else MiuixTheme.textStyles.button,
        )
        if (busy) ButtonProgress()
    }
}

@Composable
private fun ButtonProgress() {
    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
}
