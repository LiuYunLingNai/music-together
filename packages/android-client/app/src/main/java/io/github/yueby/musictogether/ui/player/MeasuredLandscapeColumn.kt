package io.github.yueby.musictogether.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

@Composable
internal fun MeasuredLandscapeColumn(
    gap: Dp,
    artwork: @Composable () -> Unit,
    info: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    var infoHeight by remember { mutableIntStateOf(-1) }
    Layout(
        content = {
            Box(propagateMinConstraints = true) { artwork() }
            Box(Modifier.onSizeChanged { infoHeight = it.height }, propagateMinConstraints = true) { info() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val minWidth = minOf(width, 240.dp.roundToPx())
        val contentWidth = if (infoHeight < 0) {
            landscapeContentWidth(width.toDp(), height.toDp(), gap, fontScale, scale).roundToPx()
        } else {
            (height - infoHeight - gap.roundToPx()).coerceIn(minWidth, width)
        }
        val info = measurables[1].measure(Constraints.fixedWidth(contentWidth).copy(maxHeight = height))
        val gapPx = minOf(gap.roundToPx(), (height - info.height) / 2)
        val side = minOf(contentWidth, height - info.height - gapPx)
        val art = measurables[0].measure(Constraints.fixed(contentWidth, side))
        val y = (height - info.height - gapPx - side) / 2
        val infoY = y + side + gapPx
        layout(width, height) {
            art.placeRelative(0, y)
            info.placeRelative(0, infoY)
        }
    }
}
