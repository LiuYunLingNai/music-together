package io.github.yueby.musictogether.notifications

import android.app.Application
import io.github.yueby.musictogether.lyrics.LyricPhraseTokenizer
import io.github.yueby.musictogether.lyrics.lyricOffsetKey
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.overlay.FloatingLyricController
import io.github.yueby.musictogether.player.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Shared lyric output driver feeding both the Android 16 live lyric notification
 * and the optional status-bar / free-floating lyric overlay across Classic and Folia modes.
 * Idles completely when both toggles are disabled.
 */
class LyricSurfaceCoordinator(
    application: Application,
    private val appState: StateFlow<AppState>,
    private val playerState: StateFlow<PlayerUiState>,
    private val scope: CoroutineScope,
) {
    private val liveNotification = LiveLyricNotificationManager(application)
    private val floatingOverlay = FloatingLyricController(application)
    private var tickJob: Job? = null

    private val observeJob = scope.launch(Dispatchers.Main.immediate) {
        combine(
            appState,
            playerState,
        ) { state, player ->
            val settings = state.playerDisplaySettings
            settings.liveLyricNotification || settings.floatingLyricEnabled
        }
            .distinctUntilChanged()
            .collect { anyEnabled ->
                if (anyEnabled) startTicking() else stopAndClear()
            }
    }

    private fun startTicking() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                renderOnce()
                delay(if (playerState.value.playing) 200L else 600L)
            }
        }
    }

    private fun renderOnce() {
        val state = appState.value
        val player = playerState.value
        val settings = state.playerDisplaySettings
        val track = player.track ?: state.room?.currentTrack
        if (track == null) {
            liveNotification.clear()
            floatingOverlay.hide()
            return
        }
        val offsetMs = lyricOffsetKey(track)?.let(state.lyricOffsets::get) ?: 0
        val positionMs = (player.positionSeconds * 1_000.0 - offsetMs).toLong().coerceAtLeast(0L)
        val durationMs = (player.durationSeconds * 1_000.0).toLong().coerceAtLeast(1L)
        val lines = state.lyrics.takeIf { it.trackId == track.id }?.lines.orEmpty()
        val activeLine = lines.lastOrNull { positionMs >= it.startTimeMs && positionMs < it.endTimeMs }
            ?: lines.lastOrNull { positionMs >= it.startTimeMs }
        val phrase = activeLine?.let { LyricPhraseTokenizer.activePhraseAt(it, positionMs) }.orEmpty()
        val fullLine = activeLine?.text.orEmpty()

        if (settings.liveLyricNotification) {
            liveNotification.update(
                phrase = phrase,
                fullLine = fullLine,
                trackTitle = track.title,
                progress = positionMs.coerceIn(0L, durationMs).toInt(),
                maxProgress = durationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            )
        } else {
            liveNotification.clear()
        }

        if (settings.floatingLyricEnabled) {
            val overlayText = if (fullLine.isNotBlank()) fullLine else "${track.title}"
            floatingOverlay.update(
                text = overlayText,
                statusBarMode = settings.floatingLyricStatusBarMode,
                locked = settings.floatingLyricLocked,
            )
        } else {
            floatingOverlay.hide()
        }
    }

    private fun stopAndClear() {
        tickJob?.cancel()
        tickJob = null
        liveNotification.clear()
        floatingOverlay.hide()
    }

    fun release() {
        observeJob.cancel()
        stopAndClear()
    }
}
