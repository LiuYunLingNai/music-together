package io.github.yueby.musictogether.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import io.github.yueby.musictogether.dynamicCoverKey
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import io.github.yueby.musictogether.TrackLikeState
import io.github.yueby.musictogether.ui.designsystem.LocalPlayerDisplaySettings
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.lyrics.lyricOffsetKey
import io.github.yueby.musictogether.model.LyricsState
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.model.VoteState
import io.github.yueby.musictogether.player.PlayerUiState

@Composable
internal fun PlayerPane(
    room: RoomState,
    lyrics: LyricsState,
    lyricOffsets: Map<String, Int>,
    activeVote: VoteState?,
    userId: String?,
    chatUnreadCount: Int,
    visualMotionEnabled: Boolean,
    viewModel: MusicTogetherViewModel,
    landscapeLayout: Boolean,
    controlsFraction: Float,
    safeContentPadding: PaddingValues,
    onSurfaceTap: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenArtist: (source: String, id: String) -> Unit,
    lyricCalibrationOpen: Boolean = false,
    onCloseLyricCalibration: () -> Unit = {},
) {
    val player by viewModel.playerState.collectAsStateWithLifecycle()
    val like by viewModel.likeState.collectAsStateWithLifecycle()
    val track = player.track ?: room.currentTrack
    val lyricOffsetMs = lyricOffsetKey(track)?.let { lyricOffsets[it] } ?: 0
    // Player visual is a room-level preference. Changing tracks must not force
    // users out of the lyrics view.
    var lyricsExpanded by remember(room.id) { mutableStateOf(false) }
    LaunchedEffect(track?.id, room.id) { viewModel.refreshLike(track) }
    val videoAllowed = LocalPlayerDisplaySettings.current.dynamicCover
    val dynamicCover by viewModel.dynamicCover.collectAsStateWithLifecycle()
    LaunchedEffect(track?.id, room.id, videoAllowed) { viewModel.refreshDynamicCover(track, videoAllowed) }
    val videoUrl = dynamicCover
        ?.takeIf { videoAllowed && track != null && it.key == dynamicCoverKey(track) }
        ?.url

    MobilePlayerSurface(
        track = track,
        room = room,
        lyrics = lyrics,
        lyricOffsetMs = lyricOffsetMs,
        activeVote = activeVote,
        userId = userId,
        chatUnreadCount = chatUnreadCount,
        visualMotionEnabled = visualMotionEnabled,
        player = player,
        viewModel = viewModel,
        landscapeLayout = landscapeLayout,
        controlsFraction = controlsFraction,
        safeContentPadding = safeContentPadding,
        onSurfaceTap = onSurfaceTap,
        lyricsExpanded = lyricsExpanded,
        onToggleLyrics = { lyricsExpanded = !lyricsExpanded },
        onOpenQueue = onOpenQueue,
        onOpenChat = onOpenChat,
        onOpenArtist = onOpenArtist,
        like = like,
        videoUrl = videoUrl,
        lyricCalibrationOpen = lyricCalibrationOpen,
        onCloseLyricCalibration = onCloseLyricCalibration,
    )
}

internal fun portraitPlayerContentWidth(containerWidth: Dp): Dp {
    val sideGutter = ((containerWidth.value - 600f) * 0.1f)
        .coerceIn(0f, 48f)
        .dp
    return (containerWidth - sideGutter * 2)
        .coerceAtMost(760.dp)
        .coerceAtLeast(0.dp)
}

internal fun portraitPlayerPrimaryContentWidth(
    contentWidth: Dp,
    containerHeight: Dp,
): Dp {
    val heightConstrainedWidth = (containerHeight - 240.dp).coerceAtLeast(280.dp)
    return minOf(contentWidth, heightConstrainedWidth, 560.dp)
        .coerceAtLeast(0.dp)
}

@Composable
private fun MobilePlayerSurface(
    track: Track?,
    room: RoomState,
    lyrics: LyricsState,
    lyricOffsetMs: Int,
    activeVote: VoteState?,
    userId: String?,
    chatUnreadCount: Int,
    visualMotionEnabled: Boolean,
    player: PlayerUiState,
    viewModel: MusicTogetherViewModel,
    landscapeLayout: Boolean,
    controlsFraction: Float,
    safeContentPadding: PaddingValues,
    onSurfaceTap: () -> Unit,
    lyricsExpanded: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenArtist: (source: String, id: String) -> Unit,
    like: TrackLikeState?,
    videoUrl: String?,
    lyricCalibrationOpen: Boolean,
    onCloseLyricCalibration: () -> Unit,
) {
    val minimizeTransition = LocalPlayerMinimizeTransition.current
    val immersiveCover = LocalPlayerDisplaySettings.current.immersiveCover
    val stageVisible = visualMotionEnabled && minimizeTransition?.transitionRunning != true
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF06090F))
            .drawBehind {
                val topLeft = Offset(size.width * 0.10f, size.height * 0.10f)
                val ring = Size(size.width * 0.80f, size.height * 0.80f)
                val radius = CornerRadius(ring.minDimension, ring.minDimension)
                drawRoundRect(Color.White.copy(alpha = 0.012f), topLeft, ring, radius)
                drawRoundRect(Color.White.copy(alpha = 0.06f), topLeft, ring, radius, style = Stroke(1.dp.toPx()))
            },
    ) {
        PlayerBackdrop(
            coverUrl = track?.cover,
            videoUrl = videoUrl,
            playing = player.playing,
            motionAllowed = stageVisible,
            shortestSide = minOf(maxWidth, maxHeight),
            modifier = Modifier.fillMaxSize(),
        )
        if (landscapeLayout) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSurfaceTap,
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(safeContentPadding),
            ) {
                ClassicLandscapeStage(
                    track = track,
                    room = room,
                    lyrics = lyrics,
                    lyricOffsetMs = lyricOffsetMs,
                    activeVote = activeVote,
                    userId = userId,
                    controlsFraction = controlsFraction,
                    player = player,
                    controls = remember(viewModel) { StageControls(viewModel) },
                    onCastVote = viewModel::castVote,
                    onOpenQueue = onOpenQueue,
                    onOpenArtist = onOpenArtist,
                    like = like,
                    onToggleLike = { track?.let(viewModel::toggleLike) },
                    videoUrl = videoUrl,
                    videoActive = stageVisible,
                )
            }
        } else {
            ClassicPortraitStage(
                track = track,
                room = room,
                lyrics = lyrics,
                lyricOffsetMs = lyricOffsetMs,
                player = player,
                viewModel = viewModel,
                activeVote = activeVote,
                userId = userId,
                chatUnreadCount = chatUnreadCount,
                lyricsExpanded = lyricsExpanded,
                // A video cover enters the immersive view by itself (AMLL auto mode).
                immersive = immersiveCover || videoUrl != null,
                videoUrl = videoUrl,
                videoActive = stageVisible,
                onToggleLyrics = onToggleLyrics,
                onOpenQueue = onOpenQueue,
                onOpenChat = onOpenChat,
                onOpenArtist = onOpenArtist,
                like = like,
                onToggleLike = { track?.let(viewModel::toggleLike) },
                contentPadding = safeContentPadding,
            )
        }
        AnimatedVisibility(
            visible = lyricCalibrationOpen && track != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = safeContentPadding.calculateTopPadding())
                .padding(12.dp)
                .widthIn(max = 448.dp),
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
        ) {
            LyricOffsetPanel(
                offsetMs = lyricOffsetMs,
                onDismiss = onCloseLyricCalibration,
                onOffsetChange = { offset -> track?.let { viewModel.setLyricOffset(it, offset) } },
            )
        }
    }
}
