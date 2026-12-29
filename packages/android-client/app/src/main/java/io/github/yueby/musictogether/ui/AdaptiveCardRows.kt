package io.github.yueby.musictogether.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.ui.designsystem.AppSpacing

internal val AdaptiveCardMinWidth = 280.dp
internal val AdaptiveCardSpacing = 12.dp

internal fun adaptiveCardColumnCount(
    availableWidth: Dp,
    minCardWidth: Dp = AdaptiveCardMinWidth,
    horizontalPadding: Dp = AppSpacing.CardHorizontal * 2,
    spacing: Dp = AdaptiveCardSpacing,
): Int {
    val usable = availableWidth - horizontalPadding
    if (usable < minCardWidth || minCardWidth <= 0.dp) return 1
    val stride = (minCardWidth + spacing).value
    if (stride <= 0f) return 1
    return ((usable + spacing).value / stride).toInt().coerceAtLeast(1)
}

internal fun roomCardColumnCount(
    availableWidth: Dp,
    availableHeight: Dp,
    fontScale: Float,
): Int {
    if (availableWidth <= availableHeight || fontScale > 1.3f) return 1
    return adaptiveCardColumnCount(availableWidth, minCardWidth = 400.dp).coerceAtMost(2)
}

internal fun <T> LazyListScope.adaptiveCardRows(
    items: List<T>,
    columns: Int,
    keyPrefix: String,
    itemKey: (T) -> Any,
    horizontalPadding: Dp = AppSpacing.CardHorizontal,
    horizontalSpacing: Dp = AdaptiveCardSpacing,
    verticalSpacing: Dp = 8.dp,
    equalizeHeight: Boolean = true,
    itemContent: @Composable (T) -> Unit,
) {
    require(columns >= 1) { "columns must be >= 1" }
    items.chunked(columns).forEach { rowItems ->
        val rowKey = rowItems.joinToString(separator = ":") { itemKey(it).toString() }
        item(key = "$keyPrefix:$rowKey") {
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .padding(bottom = verticalSpacing),
                content = {
                    rowItems.forEach { itemContent(it) }
                },
            ) { measurables, constraints ->
                val count = measurables.size
                if (count == 0) {
                    layout(constraints.minWidth, constraints.minHeight) {}
                } else {
                    val spacingPx = horizontalSpacing.roundToPx().coerceAtLeast(0)
                    val totalSpacing = spacingPx * (columns - 1)
                    val cellWidth = ((constraints.maxWidth - totalSpacing) / columns).coerceAtLeast(0)
                    val rowHeight = if (equalizeHeight) {
                        measurables.maxOf { it.minIntrinsicHeight(cellWidth) }
                            .coerceIn(constraints.minHeight, constraints.maxHeight)
                    } else null
                    val cellConstraints = Constraints(
                        minWidth = cellWidth,
                        maxWidth = cellWidth,
                        minHeight = rowHeight ?: constraints.minHeight,
                        maxHeight = rowHeight ?: constraints.maxHeight,
                    )
                    val cells = measurables.map { it.measure(cellConstraints) }
                    layout(
                        width = constraints.maxWidth.coerceAtLeast(constraints.minWidth),
                        height = rowHeight ?: cells.maxOf { it.height },
                    ) {
                        cells.forEachIndexed { index, placeable ->
                            placeable.place(index * (cellWidth + spacingPx), 0)
                        }
                    }
                }
            }
        }
    }
}
