package io.github.yueby.musictogether.ui.player

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withTimeoutOrNull
import android.app.ActivityManager
import android.content.Context
import android.graphics.Matrix
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

internal fun coverSeamDurationMs(durationMs: Long): Long =
    if (durationMs < 1_000) 0 else minOf(400L, durationMs / 5)

@OptIn(UnstableApi::class)
private class CoverLayer(context: Context, url: String) : Player.Listener {
    val player = ExoPlayer.Builder(context.applicationContext).build()
    var ready by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var size by mutableStateOf(IntSize.Zero)

    init {
        player.volume = 0f
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.setMediaItem(MediaItem.fromUri(url))
        player.addListener(this)
    }

    override fun onRenderedFirstFrame() { ready = true }
    override fun onPlayerError(error: PlaybackException) { failed = true }
    override fun onVideoSizeChanged(videoSize: VideoSize) {
        size = IntSize(videoSize.width, videoSize.height)
    }

    fun release() {
        player.removeListener(this)
        player.release()
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun CoverVideo(url: String, modifier: Modifier = Modifier, active: Boolean = true) {
    val context = LocalContext.current
    val policy = rememberAmllMotionPolicy()
    val lowRam = remember(context) { context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true }
    var started by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        started = true
        onStopOrDispose { started = false }
    }
    if (!started) return
    key(url) {
        val first = remember { CoverLayer(context, url) }
        var second by remember { mutableStateOf<CoverLayer?>(null) }
        var current by remember { mutableStateOf(first) }
        var mix by remember { mutableFloatStateOf(0f) }
        var single by remember { mutableStateOf(false) }
        val dual = policy.expensiveEffectsEnabled && !lowRam && !single
        val primary = current
        val standby = if (primary === first) second else first
        val failed = primary.failed
        val standbyFailed = standby?.failed == true
        DisposableEffect(first) {
            first.player.prepare()
            onDispose {
                first.release()
                second?.release()
            }
        }
        LaunchedEffect(active, dual, primary, standby, failed, standbyFailed) {
            val playing = primary.player
            try {
                if (failed) {
                    if (standby != null && !standby.failed) {
                        single = true
                        if (standby.player.playbackState == Player.STATE_IDLE) standby.player.prepare()
                        current = standby
                    }
                    return@LaunchedEffect
                }
                if (standbyFailed) single = true
                if (!active) {
                    playing.pause()
                    standby?.player?.pause()
                    return@LaunchedEffect
                }
                if (!dual || standbyFailed) {
                    standby?.let {
                        it.ready = false
                        it.player.stop()
                        it.player.seekTo(0)
                    }
                    mix = if (primary === first) 0f else 1f
                    playing.repeatMode = Player.REPEAT_MODE_ONE
                    if (playing.playbackState == Player.STATE_ENDED) playing.seekTo(0)
                    playing.play()
                    awaitCancellation()
                }
                playing.repeatMode = Player.REPEAT_MODE_OFF
                playing.play()
                val duration = withTimeoutOrNull(5_000L) {
                    while (playing.duration == C.TIME_UNSET && playing.playbackState != Player.STATE_ENDED) delay(100)
                    playing.duration
                } ?: C.TIME_UNSET
                val seam = coverSeamDurationMs(duration)
                if (seam == 0L) {
                    single = true
                    return@LaunchedEffect
                }
                val prepareIn = duration - playing.currentPosition - seam - 1_200L
                if (prepareIn > 0) delay(prepareIn)
                if (standby == null) {
                    second = CoverLayer(context, url)
                    return@LaunchedEffect
                }
                val incoming = standby.player
                if (incoming.playbackState == Player.STATE_IDLE) incoming.prepare()
                while (isActive && playing.playbackState != Player.STATE_ENDED) {
                    val wait = duration - playing.currentPosition - seam
                    if (wait <= 0L) break
                    delay(wait.coerceAtMost(150L))
                }
                incoming.play()
                // Never fade to an empty TextureView, even if the spare decoder stalls.
                val completed = withTimeoutOrNull(seam + 1_500L) {
                    while (!standby.ready && !standby.failed) withFrameNanos { }
                    while (!standby.failed) {
                        val fraction = (incoming.currentPosition.toFloat() / seam).coerceIn(0f, 1f)
                        mix = if (primary === first) fraction else 1f - fraction
                        if (fraction >= 1f) return@withTimeoutOrNull true
                        if (incoming.playbackState == Player.STATE_ENDED) break
                        withFrameNanos { }
                    }
                    false
                }
                if (completed != true) {
                    single = true
                    return@LaunchedEffect
                }
                playing.pause()
                primary.ready = false
                playing.stop()
                playing.seekTo(0)
                current = standby
            } finally {
                playing.pause()
                standby?.player?.pause()
                mix = if (current === first) 0f else 1f
            }
        }
        val reveal by animateFloatAsState(
            if (primary.ready && !failed) 1f else 0f,
            tween(500),
            label = "cover-video-alpha",
        )
        Box(modifier.graphicsLayer { alpha = reveal }) {
            CoverTexture(first, Modifier.fillMaxSize())
            second?.let { layer ->
                CoverTexture(layer, Modifier.fillMaxSize().graphicsLayer { alpha = mix })
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CoverTexture(layer: CoverLayer, modifier: Modifier) {
    AndroidView(
        factory = { context ->
            TextureView(context).apply {
                layer.player.setVideoTextureView(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> centerCrop(layer.size) }
            }
        },
        update = { view -> view.centerCrop(layer.size) },
        modifier = modifier,
    )
}

private fun TextureView.centerCrop(video: IntSize) {
    if (width == 0 || height == 0 || video.width == 0 || video.height == 0) return
    val viewAspect = width.toFloat() / height
    val videoAspect = video.width.toFloat() / video.height
    val matrix = Matrix()
    if (videoAspect > viewAspect) {
        matrix.setScale(videoAspect / viewAspect, 1f, width / 2f, height / 2f)
    } else {
        matrix.setScale(1f, viewAspect / videoAspect, width / 2f, height / 2f)
    }
    setTransform(matrix)
}
