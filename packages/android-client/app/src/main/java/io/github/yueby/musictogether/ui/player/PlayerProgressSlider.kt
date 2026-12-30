package io.github.yueby.musictogether.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.State
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import io.github.yueby.musictogether.player.TransitionCue
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.tanh

/** Web transition hint: [phase] loops 0..1..0 with the outgoing beat, [shown] fades the hint in and out. */
internal class TransitionBreath(val phase: State<Float>, val shown: State<Float>)

@Composable
internal fun rememberTransitionBreath(cue: TransitionCue?, enabled: Boolean): TransitionBreath {
    val active = enabled && cue != null && cue.seconds >= 1.0
    // Four beats per breath; 2.4s when the tempo is unknown.
    val periodMs = (((cue?.periodSec ?: 0.6) * 4).coerceIn(1.4, 3.2) * 1000).toInt()
    val phase = remember { Animatable(0f) }
    LaunchedEffect(active, periodMs) {
        if (!active) {
            phase.animateTo(0f, tween(600, easing = EaseOut))
        } else {
            while (true) {
                phase.animateTo(1f, tween(periodMs / 2, easing = EaseInOut))
                phase.animateTo(0f, tween(periodMs / 2, easing = EaseInOut))
            }
        }
    }
    val shown = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(if (active) 900 else 1100, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        label = "transition-cue",
    )
    return remember(phase, shown) { TransitionBreath(phase.asState(), shown) }
}

private const val SliderMaxHeight = 20f
private const val SliderRestInset = 6f
private const val SliderMaxBounce = 12f
private val SliderBounceSpring = spring<Float>(dampingRatio = 0.35f, stiffness = 300f)
private val SliderCollapseSpring = spring<Float>(dampingRatio = 0.42f, stiffness = 200f)

/**
 * Web / AMLL `BouncingSlider`: an 8px thumbless rail that swells to 20px while held, rubber-bands
 * when dragged past either end, and extrapolates between player clock updates on the frame clock.
 */
@Composable
internal fun PlayerProgressSlider(
    value: Float,
    maximumValue: Float,
    seeking: Boolean,
    playing: Boolean,
    enabled: Boolean,
    scale: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    bufferedFraction: Float = 0f,
    breath: TransitionBreath? = null,
    gestureKey: Any? = null,
    onValueChangeCancelled: () -> Unit = {},
) {
    val latestChange by rememberUpdatedState(onValueChange)
    val latestFinished by rememberUpdatedState(onValueChangeFinished)
    val latestCancelled by rememberUpdatedState(onValueChangeCancelled)
    val range = maximumValue.coerceAtLeast(0.0001f)
    val currentValue = value.coerceIn(0f, range)
    val keyStep = (range / 100f).coerceAtLeast(1f)
    val touchHeight = maxOf(48f, 24f * scale).dp
    val scope = rememberCoroutineScope()
    val inset = remember { Animatable(SliderRestInset) }
    val bounce = remember { Animatable(0f) }
    val local = remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) { local.floatValue = value }
    LaunchedEffect(playing, seeking, range) {
        if (!playing || seeking) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    local.floatValue = (local.floatValue + (now - last) / 1_000_000_000f).coerceAtMost(range)
                }
                last = now
            }
        }
    }

    fun commitSeek(target: Float): Boolean {
        if (!enabled) return false
        val clamped = target.coerceIn(0f, range)
        if (clamped == currentValue) return false
        latestChange(clamped)
        latestFinished()
        return true
    }

    Box(
        modifier = modifier
            .height(touchHeight)
            .semantics {
                contentDescription = "播放进度"
                progressBarRangeInfo = ProgressBarRangeInfo(currentValue, 0f..range)
                if (enabled) {
                    setProgress { target -> commitSeek(target) }
                } else {
                    disabled()
                }
            }
            .onKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val target = when (event.key) {
                    Key.DirectionLeft, Key.DirectionDown -> currentValue - keyStep
                    Key.DirectionRight, Key.DirectionUp -> currentValue + keyStep
                    Key.PageDown -> currentValue - keyStep * 10f
                    Key.PageUp -> currentValue + keyStep * 10f
                    Key.MoveHome -> 0f
                    Key.MoveEnd -> range
                    else -> return@onKeyEvent false
                }
                commitSeek(target)
                true
            }
            .focusable(enabled = enabled)
            .drawBehind {
                // Web `.mt-transition-glow`: a soft band behind the rail that breathes with the blend.
                val shown = breath?.shown?.value ?: 0f
                if (shown <= 0.001f) return@drawBehind
                val glowHeight = 12f * scale * density * (0.7f + 0.3f * shown)
                val level = shown * (0.35f + 0.65f * breath!!.phase.value)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.14f to Color.White.copy(alpha = 0.30f * level),
                        0.76f to Color.White.copy(alpha = 0.16f * level),
                        1f to Color.Transparent,
                    ),
                    topLeft = Offset(0f, (size.height - glowHeight) / 2f),
                    size = Size(size.width, glowHeight),
                    cornerRadius = CornerRadius(glowHeight / 2f),
                )
            }
            .pointerInput(enabled, range, gestureKey) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun update(x: Float) {
                        val rel = x / size.width
                        val target = when {
                            rel < 0f -> tanh(rel * 2f) * SliderMaxBounce
                            rel > 1f -> tanh((rel - 1f) * 2f) * SliderMaxBounce
                            else -> 0f
                        }
                        scope.launch { bounce.animateTo(target, SliderBounceSpring) }
                        latestChange(rel.coerceIn(0f, 1f) * range)
                    }
                    scope.launch { inset.animateTo(0f, tween(280, easing = EaseOut)) }
                    update(down.position.x)
                    var completed = false
                    try {
                        completed = drag(down.id) { change ->
                            change.consume()
                            update(change.position.x)
                        }
                        if (completed) latestFinished()
                    } finally {
                        scope.launch { inset.animateTo(SliderRestInset, SliderCollapseSpring) }
                        scope.launch { bounce.animateTo(0f, SliderBounceSpring) }
                        if (!completed) latestCancelled()
                    }
                }
            },
    ) {
        val railPath = remember { Path() }
        val buffered = bufferedFraction.coerceIn(0f, 1f)
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = bounce.value * scale * density
                    alpha = if (enabled) 1f else 0.5f
                },
        ) {
            val phase = breath?.phase?.value ?: 0f
            val barHeight =
                (SliderMaxHeight - 2f * inset.value).coerceAtLeast(1f) * scale * density * (1f + 0.3f * phase)
            val top = (size.height - barHeight) / 2f
            val fraction = ((if (seeking) value else local.floatValue) / range).coerceIn(0f, 1f)
            railPath.reset()
            railPath.addRoundRect(RoundRect(0f, top, size.width, top + barHeight, CornerRadius(barHeight / 2f)))
            clipPath(railPath) {
                drawRect(Color.White.copy(alpha = 0.15f), Offset(0f, top), Size(size.width, barHeight))
                if (buffered > fraction) {
                    drawRect(Color.White.copy(alpha = 0.22f), Offset(0f, top), Size(size.width * buffered, barHeight))
                }
                drawRect(Color.White.copy(alpha = 0.42f + 0.15f * phase), Offset(0f, top), Size(size.width * fraction, barHeight))
            }
        }
    }
}
