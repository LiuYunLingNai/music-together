package io.github.yueby.musictogether.ui.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val ClassicStageRadius = 24.dp

internal data class LandscapeStageSpec(
    val contentWidth: Dp,
    val leftWidth: Dp,
    val lyricsWidth: Dp,
    val verticalInset: Dp,
    val columnGap: Dp,
    val moduleGap: Dp,
    val horizontalInset: Dp,
)

internal fun landscapeStageSpec(width: Dp, height: Dp): LandscapeStageSpec {
    val safeWidth = width.coerceAtLeast(0.dp)
    val safeHeight = height.coerceAtLeast(0.dp)
    val horizontalInset = (safeWidth * 0.03f).coerceIn(16.dp, 36.dp).coerceAtMost(safeWidth / 2)
    val content = (safeWidth - horizontalInset * 2).coerceAtLeast(0.dp).coerceAtMost(1_280.dp)
    val columnGap = (content * 0.036f).coerceIn(16.dp, 40.dp).coerceAtMost(content)
    val available = (content - columnGap).coerceAtLeast(0.dp)
    val verticalInset = minOf(horizontalInset, (safeHeight * 0.10f - 20.dp).coerceAtLeast(8.dp))
    // Continuous left share so header visibility or window resize never switches layout shape.
    val leftShare = 0.35f + ((safeHeight - 360.dp) / 480.dp).coerceIn(0f, 1f) * 0.07f
    val minimumContent = minOf(240.dp, available * 0.57f)
    val left = (available * leftShare).coerceIn(minimumContent, 420.dp)
    return LandscapeStageSpec(
        contentWidth = content,
        leftWidth = left,
        lyricsWidth = (available - left).coerceAtLeast(0.dp),
        verticalInset = verticalInset,
        columnGap = columnGap,
        moduleGap = (safeHeight * 0.036f).coerceIn(8.dp, 22.dp),
        horizontalInset = horizontalInset,
    )
}

internal fun landscapeContentWidth(width: Dp, height: Dp, gap: Dp, fontScale: Float, scale: Float): Dp {
    val info = maxOf(48.dp, 44.dp * scale * fontScale)
    val squareSpace = height - info - gap
    return minOf(width.coerceAtLeast(0.dp), maxOf(240.dp, squareSpace))
}

internal fun classicCoverRadius(side: Dp, viewportHeight: Dp): Dp =
    maxOf(side * 0.02f, viewportHeight * 0.007f).coerceIn(0.dp, side.coerceAtLeast(0.dp) / 2)

internal fun squareCoverSide(width: Dp, height: Dp): Dp = minOf(width, height).coerceAtLeast(0.dp)

internal fun landscapeLyricAlign(coverCenterY: Float, lyricTop: Float, lyricHeight: Float): Float? {
    if (lyricHeight <= 0f || coverCenterY <= 0f) return null
    return ((coverCenterY - lyricTop) / lyricHeight).coerceIn(0.35f, 0.39f)
}
