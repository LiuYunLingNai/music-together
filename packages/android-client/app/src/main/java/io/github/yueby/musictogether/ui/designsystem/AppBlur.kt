package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
fun rememberAppBlurBackdrop(enabled: Boolean, backgroundColor: Color? = null): LayerBackdrop? {
    if (!enabled || !isRuntimeShaderSupported()) return null
    return rememberModernBlurBackdrop(backgroundColor)
}
