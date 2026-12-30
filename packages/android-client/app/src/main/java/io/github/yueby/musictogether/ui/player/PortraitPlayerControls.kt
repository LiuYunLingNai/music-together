package io.github.yueby.musictogether.ui.player

import androidx.compose.ui.layout.HorizontalAlignmentLine
import com.composables.icons.lucide.Lucide
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.draw.alpha
import com.composables.icons.lucide.ListMusic
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.TrackLikeState
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.player.PlayerUiState
import io.github.yueby.musictogether.ui.designsystem.LocalPlayerDisplaySettings
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

private val StageTint = Color.White.copy(alpha = 0.75f)

@Composable
internal fun MobileSongInfo(
    track: Track?,
    error: String?,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    layoutScale: Float = 1f,
    onOpenArtist: (() -> Unit)? = null,
    like: TrackLikeState? = null,
    onToggleLike: () -> Unit = {},
    chatUnreadCount: Int = 0,
    onOpenChat: (() -> Unit)? = null,
    showActions: Boolean = true,
) {
    val scale = layoutScale.coerceIn(0.5f, 2.2f)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy((8f * scale).dp),
    ) {
        SongHandoff(
            target = PortraitTrackText(
                trackId = track?.id,
                title = track?.title ?: "暂无歌曲",
                subtitle = error ?: track?.artist?.joinToString(" / ") ?: "点击搜索添加歌曲到队列",
                isError = error != null,
            ),
            modifier = Modifier.weight(1f).then(textModifier),
        ) { label ->
            Column(verticalArrangement = Arrangement.spacedBy(if (showActions) 0.dp else (5f * scale).dp)) {
                Text(
                    text = label.title,
                    modifier = Modifier.basicMarquee(),
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = (20f * scale).sp,
                    lineHeight = (25f * scale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((6f * scale).dp),
                ) {
                    Text(
                        text = label.subtitle,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .basicMarquee()
                            .then(
                                if (onOpenArtist != null && !label.isError) {
                                    Modifier.clickable(onClick = onOpenArtist)
                                } else {
                                    Modifier
                                },
                            ),
                        color = if (label.isError) Color(0xFFFF8A80) else Color.White.copy(alpha = if (showActions) 0.50f else 0.70f),
                        fontSize = ((if (showActions) 14f else 15f) * scale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                    if (!label.isError) QualityBadge(track)
                }
            }
        }
        if (showActions) Row(verticalAlignment = Alignment.CenterVertically) {
            LikeButton(
                like = like,
                onToggle = onToggleLike,
                size = (20f * scale).dp,
                modifier = Modifier.size(48.dp),
            )
            if (onOpenChat != null) {
                PlayerChatButton(
                    unreadCount = chatUnreadCount,
                    onClick = onOpenChat,
                    modifier = Modifier.size(48.dp),
                )
            }
        }
    }
}

internal data class TransportSizes(val play: Dp, val action: Dp, val gap: Dp)

internal fun transportSizes(width: Dp, scale: Float, classic: Boolean): TransportSizes {
    if (!classic) return TransportSizes((56f * scale).dp, (36f * scale).dp, (8f * scale).dp)
    val action = minOf(48.dp, (width / 5).coerceAtLeast(0.dp))
    val gap = minOf((8f * scale).dp, ((width - action * 5) / 2).coerceAtLeast(0.dp))
    val play = (56f * scale).dp.coerceIn(action, (width - action * 4 - gap * 2).coerceAtLeast(action))
    return TransportSizes(play, action, gap)
}

internal class StageControls(
    val canControl: () -> Boolean,
    val seek: (Double, String) -> Unit,
    val toggleTime: () -> Unit,
    val setPlayMode: (String) -> Unit,
    val previous: () -> Unit,
    val togglePlayback: () -> Unit,
    val next: () -> Unit,
) {
    constructor(viewModel: MusicTogetherViewModel) : this(
        viewModel::canControl,
        viewModel::seekTrack,
        { viewModel.updatePlayerDisplaySettings { it.copy(showRemainingTime = !it.showRemainingTime) } },
        viewModel::setPlayMode,
        viewModel::previous,
        viewModel::togglePlayback,
        viewModel::next,
    )
}

@Composable
internal fun MobilePlayerControls(
    track: Track?,
    room: RoomState,
    player: PlayerUiState,
    viewModel: MusicTogetherViewModel,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    layoutScale: Float = 1f,
    classicStage: Boolean = false,
) {
    val scale = layoutScale.coerceIn(0.5f, 2.2f)
    val controls = remember(viewModel) { StageControls(viewModel) }
    Column(modifier.fillMaxWidth()) {
        MobileProgressSection(
            track = track,
            player = player,
            controls = controls,
            scale = scale,
        )
        Spacer(Modifier.height((20f * scale).dp))
        MobileTransportSection(
            track = track,
            room = room,
            player = player,
            controls = controls,
            onOpenQueue = onOpenQueue,
            scale = scale,
            classicStage = classicStage,
        )
    }
}

private val TrackCenter = HorizontalAlignmentLine(::minOf)

internal fun Modifier.progressCenterLine(): Modifier = layout { measurable, constraints ->
    val rail = measurable.measure(constraints)
    layout(rail.width, rail.height, alignmentLines = mapOf(TrackCenter to rail.height / 2)) {
        rail.place(0, 0)
    }
}

@Composable
internal fun MobileProgressSection(
    track: Track?,
    player: PlayerUiState,
    controls: StageControls,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    timeAbove: Boolean = false,
    details: Float = 1f,
) {
    val scale = scale.coerceIn(0.5f, 2.2f)
    var seeking by remember(track?.id) { mutableStateOf(false) }
    var seekPosition by remember(track?.id) { mutableDoubleStateOf(player.positionSeconds) }
    LaunchedEffect(player.positionSeconds) {
        if (!seeking) seekPosition = player.positionSeconds
    }
    val reportedDuration = maxOf(track?.duration ?: 0.0, player.durationSeconds)
    val seekRangeDuration = reportedDuration.coerceAtLeast(1.0)
    val hasTrack = track != null
    val displaySettings = LocalPlayerDisplaySettings.current
    val shownPosition = if (track == null) 0.0 else seekPosition
    val timeColor = Color.White.copy(alpha = 0.56f)
    val breath = rememberTransitionBreath(player.transitionCue, displaySettings.transitionCue)

    Column(modifier.fillMaxWidth()) {
        val rail: @Composable () -> Unit = {
            PlayerProgressSlider(
                value = seekPosition.coerceIn(0.0, seekRangeDuration).toFloat(),
                maximumValue = seekRangeDuration.toFloat(),
                seeking = seeking,
                playing = player.playing && hasTrack,
                enabled = hasTrack && controls.canControl(),
                scale = scale,
                onValueChange = {
                    seeking = true
                    seekPosition = it.toDouble()
                },
                onValueChangeFinished = {
                    seeking = false
                    track?.id?.let { controls.seek(seekPosition, it) }
                },
                modifier = if (timeAbove) Modifier.fillMaxWidth().progressCenterLine() else Modifier.fillMaxWidth(),
                bufferedFraction = (player.bufferedPercent / 100f).coerceIn(0f, 1f),
                breath = breath,
                gestureKey = track?.id,
                onValueChangeCancelled = {
                    seeking = false
                    seekPosition = player.positionSeconds
                },
            )
        }
        if (!timeAbove) {
            rail()
            Spacer(Modifier.height((4f * scale).dp))
        }
        val labels = if (timeAbove) Modifier.layout { measurable, constraints ->
            val row = measurable.measure(constraints)
            layout(row.width, (row.height * details).roundToInt()) { row.place(0, 0) }
        }.alpha(details) else Modifier
        if (!timeAbove || details > 0f) {
            Row(labels.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (displaySettings.showRemainingTime) {
                        "-" + formatPlayerTime((reportedDuration - shownPosition).coerceAtLeast(0.0))
                    } else {
                        formatPlayerTime(shownPosition)
                    },
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = if (displaySettings.showRemainingTime) "显示已播放时间" else "显示剩余时间",
                    ) {
                        controls.toggleTime()
                    },
                    color = timeColor,
                    fontSize = (12f * scale).sp,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (timeAbove) {
                        ControlsSpectrum(
                            visible = displaySettings.controlsSpectrum,
                            playing = player.playing,
                            height = 20.dp,
                            modifier = Modifier.padding(horizontal = 24.dp).graphicsLayer {
                                alpha = 1f - breath.shown.value
                            },
                        )
                    }
                    Text(
                        "过渡",
                        modifier = Modifier.graphicsLayer {
                            val shown = breath.shown.value
                            alpha = shown * (0.6f + 0.4f * breath.phase.value)
                            translationY = 3.dp.toPx() * (1f - shown)
                        },
                        color = Color.White,
                        fontSize = (12f * scale).sp,
                        style = androidx.compose.ui.text.TextStyle(
                            shadow = androidx.compose.ui.graphics.Shadow(Color.White.copy(alpha = 0.6f), blurRadius = 10f * scale),
                        ),
                    )
                }
                Text(formatPlayerTime(reportedDuration), color = timeColor, fontSize = (12f * scale).sp)
            }
        }
        if (timeAbove) rail()
        if (!timeAbove || details > 0f) player.localPlaybackStatus?.let { status ->
            Text(status, color = timeColor, fontSize = (12f * scale).sp,
                modifier = labels.padding(top = (6f * scale).dp))
        }
        if (!timeAbove) {
            ControlsSpectrum(
                visible = displaySettings.controlsSpectrum,
                playing = player.playing,
                height = (48f * scale).dp,
                modifier = Modifier.padding(top = (10f * scale).dp),
            )
        }
    }
}

@Composable
internal fun MobileTransportSection(
    track: Track?,
    room: RoomState,
    player: PlayerUiState,
    controls: StageControls,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    classicStage: Boolean = false,
    landscapeDetails: Float? = null,
    like: TrackLikeState? = null,
    onToggleLike: () -> Unit = {},
) {
    val scale = scale.coerceIn(0.5f, 2.2f)
    var transportCoolingDown by remember(track?.id) { mutableStateOf(false) }
    LaunchedEffect(transportCoolingDown) {
        if (transportCoolingDown) {
            kotlinx.coroutines.delay(500)
            transportCoolingDown = false
        }
    }
    fun transport(action: () -> Unit) {
        if (transportCoolingDown) return
        transportCoolingDown = true
        action()
    }
    val hasTrack = track != null
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val mainWidth = (56f * scale).dp
        val sizes = transportSizes(maxWidth, scale, classicStage)
        val playTouch = if (landscapeDetails != null) 48.dp else sizes.play
        val otherTouch = if (landscapeDetails != null) 48.dp else sizes.action
        val mode: @Composable () -> Unit = {
            PlayModeButton(
                playMode = room.playMode,
                scale = scale,
                touchSize = otherTouch,
                classicStage = classicStage,
                onModeSelected = controls.setPlayMode,
            )
        }
        val previous: @Composable () -> Unit = {
            StageButton(
                onClick = { transport(controls.previous) },
                enabled = hasTrack,
                classicFeedback = classicStage,
                modifier = Modifier.size(otherTouch),
            ) {
                Icon(StageSkipBackIcon, "上一首", Modifier.size((20f * scale).dp), tint = StageTint)
            }
        }
        val play: @Composable () -> Unit = {
            StageButton(
                onClick = { transport(controls.togglePlayback) },
                enabled = hasTrack,
                pressScale = 0.92f,
                classicFeedback = classicStage,
                background = if (classicStage) Color.Transparent else Color.White.copy(alpha = 0.20f),
                modifier = Modifier.size(playTouch),
            ) {
                Box(
                    if (classicStage) Modifier.size(mainWidth.coerceAtMost(playTouch)).background(Color.White.copy(alpha = 0.20f), CircleShape) else Modifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (player.controlPlaying) StagePauseIcon else StagePlayIcon,
                        contentDescription = player.controlDescription,
                        modifier = Modifier
                            .offset(x = if (player.controlPlaying) 0.dp else (2f * scale).dp)
                            .size((28f * scale).dp),
                        tint = Color.White,
                    )
                }
            }
        }
        val next: @Composable () -> Unit = {
            StageButton(
                onClick = { transport(controls.next) },
                enabled = hasTrack,
                classicFeedback = classicStage,
                modifier = Modifier.size(otherTouch),
            ) {
                Icon(StageSkipForwardIcon, "下一首", Modifier.size((20f * scale).dp), tint = StageTint)
            }
        }
        val queue: @Composable () -> Unit = {
            StageButton(
                onClick = onOpenQueue,
                classicFeedback = classicStage,
                modifier = Modifier.size(otherTouch),
            ) {
                Icon(
                    Lucide.ListMusic,
                    contentDescription = if (classicStage && room.queue.isNotEmpty()) {
                        "打开播放队列，共 ${room.queue.size} 首"
                    } else {
                        "打开播放队列"
                    },
                    modifier = Modifier.size((20f * scale).dp),
                    tint = StageTint,
                )
                if (room.queue.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .then(
                                if (classicStage) {
                                    Modifier.clearAndSetSemantics {}.padding(top = 1.dp, end = 1.dp)
                                        .heightIn(min = 18.dp).widthIn(min = 18.dp)
                                } else {
                                    Modifier.offset(x = (6f * scale).dp, y = (-6f * scale).dp)
                                        .height((16f * scale).dp).widthIn(min = (16f * scale).dp)
                                },
                            )
                            .background(Color.White.copy(alpha = 0.90f), CircleShape)
                            .padding(horizontal = (4f * scale).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (room.queue.size > 99) "99+" else room.queue.size.toString(),
                            color = Color.Black,
                            fontSize = (if (classicStage) 10f else 10f * scale).sp,
                            lineHeight = (if (classicStage) 14f else 10f * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (landscapeDetails == null) {
            // Pull outer glyphs visually flush with the progress bar edges while keeping full touch targets.
            val edgeTrim = ((otherTouch - (22f * scale).dp) / 2).coerceAtLeast(0.dp)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        val trim = edgeTrim.roundToPx().coerceAtMost(p.width / 2)
                        layout(p.width - trim, p.height) { p.place(-trim, 0) }
                    },
                    contentAlignment = Alignment.Center,
                ) { mode() }
                previous()
                play()
                next()
                Box(
                    Modifier.layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        val trim = edgeTrim.roundToPx().coerceAtMost(p.width / 2)
                        layout(p.width - trim, p.height) { p.place(0, 0) }
                    },
                    contentAlignment = Alignment.Center,
                ) { queue() }
            }
        } else {
            LandscapeControlRow(
                details = landscapeDetails,
                leading = {
                    mode()
                    previous()
                },
                leadingInset = (otherTouch - (16f * scale).dp) / 2,
                play = play,
                next = next,
                progress = {
                    MobileProgressSection(track, player, controls, scale = scale, timeAbove = true, details = landscapeDetails)
                },
                trailing = {
                    LikeButton(like, onToggleLike, (20f * scale).dp, Modifier.size(48.dp))
                    queue()
                },
            )
        }
    }
}

@Composable
internal fun LandscapeControlRow(
    details: Float,
    leading: @Composable () -> Unit,
    play: @Composable () -> Unit,
    next: @Composable () -> Unit,
    progress: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    leadingInset: Dp = 0.dp,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 440.dp
        val reveal = Modifier.layout { measurable, constraints ->
            val group = measurable.measure(constraints.copy(minWidth = 0))
            layout((group.width * details).roundToInt(), group.height) { group.place(0, 0) }
        }.graphicsLayer {
            transformOrigin = TransformOrigin(0f, 0.5f)
            scaleX = details
            scaleY = details
            alpha = details
        }
        Column(Modifier.fillMaxWidth()) {
            val aligned = Modifier.fillMaxWidth().layout { measurable, constraints ->
                val inset = (leadingInset * details).roundToPx()
                val row = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + inset))
                layout(constraints.maxWidth, row.height) { row.placeRelative(-inset, 0) }
            }
            Row(aligned, verticalAlignment = Alignment.CenterVertically) {
                val center = Modifier.alignBy { it.measuredHeight / 2 }
                if (details > 0f) Row(center.then(reveal)) { leading() }
                Box(center) { play() }
                if (details > 0f) Row(center.then(reveal)) { next() }
                Box(Modifier.weight(1f).alignBy(TrackCenter).padding(horizontal = 8.dp)) {
                    if (!stacked) progress()
                }
                if (details > 0f) Row(center.then(reveal)) { trailing() }
            }
            if (stacked) progress()
        }
    }
}
