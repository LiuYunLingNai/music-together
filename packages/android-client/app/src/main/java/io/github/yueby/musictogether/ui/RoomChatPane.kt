package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Send
import com.composables.icons.lucide.X
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import io.github.yueby.musictogether.ui.designsystem.AppReadableContentMaxWidth
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.ChatMessage

internal data class ChatDraftResult(val draft: String, val error: String?)

internal fun chatDraftAfterSend(draft: String, accepted: Boolean): ChatDraftResult =
    if (accepted) ChatDraftResult("", null) else ChatDraftResult(draft, "消息未发送，请检查连接后重试")

internal fun chatBubbleMaxWidth(availableWidth: Dp): Dp {
    if (availableWidth <= 0.dp) return 0.dp
    val preferred = maxOf(availableWidth * 0.76f, minOf(300.dp, availableWidth))
    return minOf(preferred, 480.dp, availableWidth)
}

@Composable
internal fun ChatPane(
    messages: List<ChatMessage>,
    userId: String?,
    viewModel: MusicTogetherViewModel,
    listState: LazyListState,
    contentPadding: PaddingValues = PaddingValues(),
    onClose: (() -> Unit)? = null,
) {
    var content by rememberSaveable { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }
    val send = {
        if (content.isNotBlank()) {
            val result = chatDraftAfterSend(content, viewModel.sendChat(content))
            content = result.draft
            sendError = result.error
        }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }
    // PageScaffold already pads the page for IME on back pages; only follow the keyboard to keep the last message visible.
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    Column(Modifier.fillMaxSize()) {
        if (onClose != null) Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Lucide.MessageSquare,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                "聊天",
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
            )
            onClose?.let { close ->
                HapticIconButton(onClick = close, modifier = Modifier.size(48.dp)) {
                    Icon(Lucide.X, contentDescription = "关闭聊天")
                }
            }
        }
        if (onClose != null) HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val bubbleMaxWidth = chatBubbleMaxWidth(maxWidth)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = contentPadding.calculateTopPadding() + 14.dp,
                    bottom = 14.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(messages, key = { it.id }) { message ->
                    if (message.type == "system") {
                        Text(
                            message.content,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MiuixTheme.textStyles.paragraph,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        val mine = message.userId == userId
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                        ) {
                            Text(
                                if (mine) formatMessageTime(message.timestamp) else "${message.nickname} · ${formatMessageTime(message.timestamp)}",
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Surface(
                                modifier = Modifier.widthIn(max = bubbleMaxWidth),
                                shape = RoundedCornerShape(16.dp),
                                color = if (mine) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer,
                                contentColor = if (mine) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                            ) {
                                Text(
                                    message.content,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    color = if (mine) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
        sendError?.let { message ->
            Text(
                message,
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                Modifier.fillMaxWidth().widthIn(max = AppReadableContentMaxWidth).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextField(
                    value = content,
                    onValueChange = {
                        content = it.take(500)
                        if (sendError != null) sendError = null
                    },
                    modifier = Modifier.weight(1f),
                    label = "说点什么…",
                    useLabelAsPlaceholder = true,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    trailingIcon = {
                        HapticIconButton(onClick = send, enabled = content.isNotBlank(), modifier = Modifier.size(48.dp)) {
                            Icon(Lucide.Send, "发送")
                        }
                    },
                )
            }
        }
    }
}
