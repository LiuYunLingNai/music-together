package io.github.yueby.musictogether.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.R
import io.github.yueby.musictogether.player.AudioSpectrum
import io.github.yueby.musictogether.player.PlayerUiState
import io.github.yueby.musictogether.ui.player.rememberAmllMotionPolicy
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class QueuePlayback(val label: String) {
    Playing("当前曲目，正在播放"), Paused("当前曲目，已暂停"), Waiting("当前曲目，等待播放"), Error("当前曲目，播放失败"),
}

internal fun PlayerUiState.queuePlayback(id: String): QueuePlayback = when {
    track?.id != id || localPlayback -> QueuePlayback.Waiting
    error != null -> QueuePlayback.Error
    interruption != null -> QueuePlayback.Paused
    resumingLocally -> QueuePlayback.Waiting
    playing -> QueuePlayback.Playing
    intendedPlaying -> QueuePlayback.Waiting
    else -> QueuePlayback.Paused
}

@Composable
internal fun QueuePlaybackIndicator(id: String, player: StateFlow<PlayerUiState>, list: LazyListState, index: Int) {
    val playback by remember(id, player) {
        player.map { it.queuePlayback(id) }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = QueuePlayback.Waiting)
    val visible by remember(list, index) {
        derivedStateOf { list.layoutInfo.visibleItemsInfo.any { it.index == index } }
    }
    val tint = MiuixTheme.colorScheme.primary
    if (playback != QueuePlayback.Playing) {
        Icon(
            painterResource(if (playback == QueuePlayback.Paused) R.drawable.ic_music_pause else R.drawable.ic_music_queue_music),
            playback.label,
            Modifier.size(20.dp),
            tint = tint,
        )
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val animate = visible && rememberAmllMotionPolicy().expensiveEffectsEnabled
    val spectrum = remember(id, animate) { mutableStateOf(FloatArray(0)) }
    if (animate) {
        LaunchedEffect(lifecycle, spectrum) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                AudioSpectrum.acquire()
                try {
                    var lastFrame = 0L
                    while (true) {
                        withFrameNanos { now ->
                            if (now - lastFrame >= 32_000_000L) {
                                spectrum.value = AudioSpectrum.latest
                                lastFrame = now
                            }
                        }
                    }
                } finally {
                    AudioSpectrum.release()
                    spectrum.value = FloatArray(0)
                }
            }
        }
    }
    Canvas(Modifier.size(18.dp).semantics { contentDescription = playback.label }) {
        val bins = spectrum.value.takeIf { samples -> samples.any { it > 0f } }
        val bar = size.width / 4f
        repeat(4) { i ->
            val x = (i + 0.5f) * bar
            val span = size.height * queueBarLevel(bins, i) * 0.39f
            drawLine(tint, Offset(x, center.y - span), Offset(x, center.y + span), bar * 0.52f, StrokeCap.Round)
        }
    }
}

internal fun queueBarLevel(bins: FloatArray?, bar: Int): Float {
    if (bins == null || bins.size < 16) return when (bar) { 0 -> 0.35f; 1 -> 0.95f; 2 -> 0.65f; else -> 0.45f }
    val start = bins.size * bar * bar / 16
    val end = bins.size * (bar + 1) * (bar + 1) / 16
    var sum = 0f
    for (i in start until end) sum += bins[i]
    return (sum / (end - start) / 255f).coerceIn(0.12f, 1f)
}
