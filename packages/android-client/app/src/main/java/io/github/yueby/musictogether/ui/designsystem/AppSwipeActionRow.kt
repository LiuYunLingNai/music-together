package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Immutable
internal data class AppSwipeAction(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color = Color.White,
    val onClick: () -> Unit,
)

/**
 * Lightweight COUI-style swipe-to-reveal row for lists where drag-reorder or
 * multi-action overflow menus coexist. Swiping left reveals 1-2 compact actions.
 */
@Composable
internal fun AppSwipeActionRow(
    actions: List<AppSwipeAction>,
    modifier: Modifier = Modifier,
    enabled: Boolean = actions.isNotEmpty(),
    content: @Composable () -> Unit,
) {
    if (!enabled || actions.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(horizontal = 6.dp)) { content() }
        return
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val actionWidth = 62.dp
    val maxOffsetPx = with(density) { (actionWidth * actions.size + 12.dp).toPx() }
    val offsetX = remember { Animatable(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        if (offsetX.value < -1f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .matchParentSize()
                    .padding(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { action ->
                    Box(
                        modifier = Modifier
                            .width(actionWidth)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(action.containerColor)
                            .semantics { contentDescription = action.label }
                            .clickable {
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f))
                                }
                                action.onClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Icon(
                                action.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = action.contentColor,
                            )
                            Text(
                                action.label,
                                style = MiuixTheme.textStyles.footnote1,
                                color = action.contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .pointerInput(maxOffsetPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val target = if (offsetX.value < -maxOffsetPx * 0.4f) -maxOffsetPx else 0f
                            scope.launch {
                                offsetX.animateTo(target, spring(dampingRatio = 1f, stiffness = 380f))
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(0f, spring(dampingRatio = 1f, stiffness = 380f))
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            val next = (offsetX.value + dragAmount).coerceIn(-maxOffsetPx, 0f)
                            scope.launch { offsetX.snapTo(next) }
                        },
                    )
                },
        ) {
            content()
        }
    }
}
