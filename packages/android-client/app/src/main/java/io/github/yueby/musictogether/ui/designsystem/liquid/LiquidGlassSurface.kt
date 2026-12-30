package io.github.yueby.musictogether.ui.designsystem.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Official kyant0/backdrop liquid glass recipe shared across dock capsules and mini player. */
@Composable
internal fun Modifier.liquidGlassSurface(
    backdrop: Backdrop?,
    shape: Shape,
    pressProgress: () -> Float = { 0f },
): Modifier {
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val outline = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    return if (backdrop == null) {
        this
            .graphicsLayer {
                val s = 1f + 0.02f * pressProgress()
                scaleX = s
                scaleY = s
            }
            .background(surfaceContainer, shape)
            .border(0.75.dp, outline, shape)
    } else {
        val tint = surfaceContainer.copy(alpha = 0.4f)
        drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(8.dp.toPx())
                lens(
                    refractionHeight = 24.dp.toPx(),
                    refractionAmount = 24.dp.toPx(),
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow(radius = 10.dp, alpha = 0.2f) },
            layerBlock = {
                val s = lerp(1f, 1f + 10.dp.toPx() / size.width.coerceAtLeast(1f), pressProgress())
                scaleX = s
                scaleY = s
            },
            onDrawSurface = { drawRect(tint) },
        )
    }
}
