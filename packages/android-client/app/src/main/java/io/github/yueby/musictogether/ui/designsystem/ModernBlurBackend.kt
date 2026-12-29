package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.runtime.Composable
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun rememberModernBlurBackdrop(): LayerBackdrop {
    val surface = LocalAppPageBackground.current.takeIf { it != Color.Unspecified } ?: MiuixTheme.colorScheme.background
    return rememberLayerBackdrop(backgroundColor = surface)
}
