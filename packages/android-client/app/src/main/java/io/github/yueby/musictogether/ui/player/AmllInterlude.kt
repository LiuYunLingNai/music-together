package io.github.yueby.musictogether.ui.player

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import io.github.yueby.musictogether.lyrics.AmllInterlude
import io.github.yueby.musictogether.lyrics.AmllInterludeMinimumDurationMs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val AmllInterludeDotSizeScale = 0.62f
internal const val AmllInterludeLineGapScale = 0.4f

internal fun amllInterludeReservedHeight(fontSizePx: Float): Float =
    fontSizePx * (AmllInterludeDotSizeScale + AmllInterludeLineGapScale)

internal data class AmllInterludeVisualState(
    val scale: Float,
    val dotAlphas: List<Float>,
)

private val DotLight = CubicBezierEasing(0.56f, 0.01f, 0.45f, 1f)
private val DotEntrance = CubicBezierEasing(0.59f, 0.02f, 0.07f, 1f)
private val DotExpand = CubicBezierEasing(0.14f, 0.06f, 0.25f, 1f)
private val DotShrink = CubicBezierEasing(0.29f, 0.03f, 1f, 0.38f)
private val DotExit = CubicBezierEasing(0.43f, 0.08f, 0.83f, 0.31f)
private val StaticInterlude = AmllInterludeVisualState(0.7f, listOf(0.75f, 0.75f, 0.75f))

internal fun amllInterludeVisualState(
    interlude: AmllInterlude,
    positionMs: Float,
): AmllInterludeVisualState {
    val duration = (interlude.endTimeMs - interlude.startTimeMs).coerceAtLeast(1L).toFloat()
    val elapsed = (positionMs - interlude.startTimeMs).coerceIn(0f, duration)
    val remaining = (duration - elapsed).coerceAtLeast(0f)
    val enterHoldMs = if (interlude.anchorGroupIndex == -1) 0f else 500f
    val body = duration - enterHoldMs - 1_000f
    if (body < (AmllInterludeMinimumDurationMs - 1_500L).toFloat() || elapsed < enterHoldMs || (enterHoldMs > 0f && elapsed == enterHoldMs) || remaining <= 0f) {
        return AmllInterludeVisualState(0f, listOf(0f, 0f, 0f))
    }
    val time = elapsed - enterHoldMs
    val period = body / (body / 4_000f).toInt().coerceAtLeast(1)
    val scale = when {
        remaining < 250f -> 1.25f - 0.85f * DotShrink.transform(1f - remaining / 250f)
        remaining < 1_000f -> 1f + 0.25f * DotExpand.transform((1_000f - remaining) / 750f)
        body < 3_000f -> 1f
        else -> interludeBreath(time % period / period)
    }
    val opacity = DotEntrance.transform((time / 180f).coerceAtMost(1f)) *
        (1f - DotExit.transform((1f - remaining / 250f).coerceAtLeast(0f)))
    val segment = ((body + 750f) / 3f).roundToInt().toFloat()
    val lastDuration = body - segment * 2
    val lastTarget = lastDuration / segment
    val dotAlphas = List(3) { index ->
        val enter = ((time - index * 80f) / 750f).coerceIn(0f, 1f)
        val fraction = when {
            body < 3_000f || (index < 2 && time >= body) -> 1f
            index < 2 -> DotLight.transform((time / segment - index).coerceIn(0f, 1f))
            time < body -> lastTarget * DotLight.transform(((time - 2f * segment) / lastDuration).coerceIn(0f, 1f))
            else -> lastTarget + (1f - lastTarget) * ((time - body) / 750f).coerceAtMost(1f)
        }
        (0.2f + 0.7f * fraction) * enter * enter * opacity
    }
    return AmllInterludeVisualState(0.7f * scale, dotAlphas)
}

@Composable
internal fun AmllInterludeOverlay(
    interlude: AmllInterlude,
    positionMs: State<Float>,
    anchorBoundsInRoot: Rect?,
    fontSize: Float,
    horizontalPaddingPx: Float,
    modifier: Modifier = Modifier,
) {
    val animate = LocalAmllExpensiveEffectsEnabled.current
    val density = LocalDensity.current
    val dotSize = with(density) { (fontSize * AmllInterludeDotSizeScale).sp.toDp() }
    val dotGap = with(density) { (fontSize * 0.25f).sp.toDp() }
    val verticalGapPx = with(density) { (fontSize * AmllInterludeLineGapScale).sp.toPx() }
    val dotSizePx = with(density) { dotSize.toPx() }
    val dotGapPx = with(density) { dotGap.toPx() }
    val canvasWidth = dotSize * 3 + dotGap * 2
    var containerBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val anchor = anchorBoundsInRoot ?: return
    val x = if (interlude.isNextDuet) {
        containerBoundsInRoot.width - horizontalPaddingPx -
            with(density) { canvasWidth.toPx() }
    } else {
        horizontalPaddingPx
    }
    val y = anchor.top - containerBoundsInRoot.top - verticalGapPx - dotSizePx

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerBoundsInRoot = coordinates.boundsInRoot()
            },
    ) {
        val visual = if (animate) amllInterludeVisualState(interlude, positionMs.value) else StaticInterlude
        val rowWidthPx = dotSizePx * 3f + dotGapPx * 2f
        val centerX = x + rowWidthPx / 2f
        val centerY = y + dotSizePx / 2f
        repeat(3) { index ->
            val baseX = x + dotSizePx / 2f + index * (dotSizePx + dotGapPx)
            val scaledX = centerX + (baseX - centerX) * visual.scale
            drawCircle(
                color = Color.White.copy(alpha = visual.dotAlphas[index] * 0.22f),
                radius = dotSizePx * 0.72f * visual.scale,
                center = androidx.compose.ui.geometry.Offset(scaledX, centerY),
            )
            drawCircle(
                color = Color.White.copy(alpha = visual.dotAlphas[index]),
                radius = dotSizePx / 2f * visual.scale,
                center = androidx.compose.ui.geometry.Offset(scaledX, centerY),
            )
        }
    }
}

private fun interludeBreath(t: Float): Float {
    val angle = 4f * PI.toFloat() * t
    val s = sin(angle)
    val c = cos(angle)
    val phase = t - 0.084f * s + 0.008f * (1f - c) + 0.0046f * s * (c - s)
    return 1.25f - 0.5f * abs(phase - 0.5f)
}
