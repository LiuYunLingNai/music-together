package io.github.yueby.musictogether.ui

import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.logging.AppLogger
import io.github.yueby.musictogether.model.RoomShareState
import io.github.yueby.musictogether.share.ShareCardMetrics
import io.github.yueby.musictogether.share.shareImageIntent
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.appRaisedSurfaceColor

@Composable
internal fun RoomShareDialog(state: RoomShareState, viewModel: MusicTogetherViewModel) {
    if (!state.visible) return
    val context = LocalContext.current
    AppDialog(
        title = "分享房间",
        onDismissRequest = viewModel::dismissRoomShare,
        confirmText = "分享图片",
        confirmEnabled = state.imageUri != null,
        onConfirm = {
            val uri = state.imageUri ?: return@AppDialog
            val shareIntent = shareImageIntent(Uri.parse(uri), state.link)
            try {
                val chooser = Intent.createChooser(shareIntent, "分享房间").apply {
                    // Keep the FileProvider grant on the chooser as well as on
                    // the send intent. This is required by some Android 12+
                    // and vendor chooser implementations.
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(chooser)
                viewModel.dismissRoomShare()
            } catch (error: ActivityNotFoundException) {
                AppLogger.warn("Share", "no activity can share room card")
                viewModel.copyRoomAppLink()
            } catch (error: SecurityException) {
                AppLogger.error("Share", "room card URI permission rejected", error)
                viewModel.copyRoomAppLink()
            } catch (error: IllegalArgumentException) {
                AppLogger.error("Share", "invalid room card URI", error)
                viewModel.copyRoomAppLink()
            } catch (error: RuntimeException) {
                // Sharing is an optional system integration. A broken or
                // incompatible target must never bring down the room screen.
                AppLogger.error("Share", "start room card share failed", error)
                viewModel.copyRoomAppLink()
            }
        },
        dismissText = "关闭",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(SHARE_CARD_ASPECT_RATIO)
                    .clip(RoundedCornerShape(14.dp))
                    .background(appRaisedSurfaceColor()),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    state.imageUri != null -> AsyncImage(
                        model = state.imageUri,
                        contentDescription = "房间分享图片预览",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )

                    state.loading -> CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)

                    else -> Text(
                        text = state.error ?: "分享图片不可用",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (state.error != null && state.imageUri != null) {
                Text(
                    text = state.error,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Text(
                text = state.link,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            AppButton(
                text = "复制 App 房间链接",
                onClick = viewModel::copyRoomAppLink,
                modifier = Modifier.fillMaxWidth(),
                primary = false,
            )
        }
    }
}

private const val SHARE_CARD_ASPECT_RATIO =
    ShareCardMetrics.WIDTH.toFloat() / ShareCardMetrics.HEIGHT.toFloat()
