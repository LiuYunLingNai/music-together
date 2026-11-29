package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.model.Track
import io.github.yueby.musictogether.ui.designsystem.LocalAppIsDark

@Composable
internal fun TrackCover(
    track: Track,
    size: Dp,
    cornerRadius: Dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Lucide.Music,
            contentDescription = null,
            modifier = Modifier.size((size * 0.42f).coerceIn(16.dp, 28.dp)),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
        )
        if (!track.cover.isNullOrBlank()) {
            AsyncImage(
                model = rememberCoverImageRequest(track.cover),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
internal fun TrackPlatformBadge(
    source: String?,
    compact: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val dark = LocalAppIsDark.current
    val badge = platformBadge(source, dark) ?: return
    Text(
        text = badge.label,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(badge.container)
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 1.dp),
        color = badge.content,
        fontSize = if (compact) 9.5.sp else 11.sp,
        lineHeight = if (compact) 11.sp else 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

private data class PlatformBadge(val label: String, val container: Color, val content: Color)

private fun platformBadge(source: String?, dark: Boolean): PlatformBadge? = when (source) {
    "netease" -> if (dark) {
        PlatformBadge("网易", Color(0x33EF4444), Color(0xFFFCA5A5))
    } else {
        PlatformBadge("网易", Color(0x1FEF4444), Color(0xFFB91C1C))
    }
    "tencent" -> if (dark) {
        PlatformBadge("QQ", Color(0x3322C55E), Color(0xFF86EFAC))
    } else {
        PlatformBadge("QQ", Color(0x2222C55E), Color(0xFF15803D))
    }
    "kugou" -> if (dark) {
        PlatformBadge("酷狗", Color(0x333B82F6), Color(0xFF93C5FD))
    } else {
        PlatformBadge("酷狗", Color(0x1F3B82F6), Color(0xFF1D4ED8))
    }
    "kugou_concept" -> if (dark) {
        PlatformBadge("概念", Color(0x330EA5E9), Color(0xFF7DD3FC))
    } else {
        PlatformBadge("概念", Color(0x1F0EA5E9), Color(0xFF0369A1))
    }
    "bilibili" -> if (dark) {
        PlatformBadge("B站", Color(0x33EC4899), Color(0xFFF9A8D4))
    } else {
        PlatformBadge("B站", Color(0x1FEC4899), Color(0xFFBE185D))
    }
    else -> null
}
