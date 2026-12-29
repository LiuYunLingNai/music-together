package io.github.yueby.musictogether.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Key
import com.composables.icons.lucide.Star
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.MyPlatformAuth
import io.github.yueby.musictogether.model.PlatformAuthStatus
import io.github.yueby.musictogether.model.QrLoginState
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.appRaisedSurfaceColor
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val platformOptions = listOf(
    "netease" to "网易云",
    "tencent" to "QQ 音乐",
    "kugou" to "酷狗",
    "bilibili" to "B站",
)

@Composable
internal fun PlatformLoginCard(
    platform: String,
    myAuth: MyPlatformAuth?,
    roomAuth: PlatformAuthStatus?,
    statusLoaded: Boolean,
    onQrLogin: () -> Unit,
    onCookieLogin: () -> Unit,
    onLogout: () -> Unit,
    compactLabel: String?,
    onClaimConceptVip: (() -> Unit)?,
    isClaimingConceptVip: Boolean,
) {
    val loggedIn = myAuth?.loggedIn == true
    val displayedVipType = if (loggedIn) myAuth.vipType else roomAuth?.maxVipType ?: 0
    val displayedVipLabel = if (loggedIn) myAuth?.vipLabel else roomAuth?.maxVipLabel
    MiuixPlatformLoginCard(
        platform = platform,
        myAuth = myAuth,
        roomAuth = roomAuth,
        statusLoaded = statusLoaded,
        loggedIn = loggedIn,
        displayedVipType = displayedVipType,
        displayedVipLabel = displayedVipLabel,
        compactLabel = compactLabel,
        onQrLogin = onQrLogin,
        onCookieLogin = onCookieLogin,
        onLogout = onLogout,
        onClaimConceptVip = onClaimConceptVip,
        isClaimingConceptVip = isClaimingConceptVip,
    )
}

@Composable
private fun MiuixPlatformLoginCard(
    platform: String,
    myAuth: MyPlatformAuth?,
    roomAuth: PlatformAuthStatus?,
    statusLoaded: Boolean,
    loggedIn: Boolean,
    displayedVipType: Int,
    displayedVipLabel: String?,
    compactLabel: String?,
    onQrLogin: () -> Unit,
    onCookieLogin: () -> Unit,
    onLogout: () -> Unit,
    onClaimConceptVip: (() -> Unit)?,
    isClaimingConceptVip: Boolean,
) {
    val title = compactLabel?.let { "$it · " }.orEmpty() + when {
        loggedIn -> myAuth?.nickname ?: "已登录"
        !statusLoaded -> "验证登录中…"
        else -> "未登录"
    }
    val roomSummary = if ((roomAuth?.loggedInCount ?: 0) > 0) {
        "房间内 ${roomAuth?.loggedInCount} 人已登录${if (roomAuth?.hasVip == true) "，VIP 可用" else ""}"
    } else {
        "房间暂无人登录${platformLabel(platform)}"
    }
    AppGroupCard(Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = title,
            summary = if (displayedVipType > 0) "$roomSummary · ${vipLabel(displayedVipType, displayedVipLabel)}" else roomSummary,
            startAction = {
                MiuixIcon(
                    imageVector = if (loggedIn) Lucide.Star else Lucide.Key,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                )
            },
        )
        if (loggedIn) {
            if (onClaimConceptVip != null) {
                MiuixTextButton(
                    text = if (isClaimingConceptVip) "领取中…" else "领取每日畅听权益",
                    onClick = onClaimConceptVip,
                    enabled = !isClaimingConceptVip,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
            MiuixTextButton(
                text = "退出登录",
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
        } else if (statusLoaded) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiuixTextButton(
                    text = "扫码登录",
                    onClick = onQrLogin,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                MiuixTextButton(text = "Cookie", onClick = onCookieLogin, modifier = Modifier.weight(1f))
            }
        }
    }
}


@Composable
internal fun QrLoginDialog(qr: QrLoginState, viewModel: MusicTogetherViewModel) {
    key(qr.platform, qr.key, qr.imageData) { QrDialogContent(qr, viewModel) }
}

@Composable
private fun QrDialogContent(qr: QrLoginState, viewModel: MusicTogetherViewModel) {
    val data = qr.imageData
    val inline = data?.contains("base64,") == true
    var imageFailed by remember { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(null, data) {
        if (inline && data != null) {
            value = withContext(Dispatchers.Default) { decodeDataImage(data) }
            imageFailed = value == null
        }
    }
    val statusText = when (qr.status) {
        800 -> qr.message?.takeIf { it.isNotBlank() } ?: "二维码已过期"
        801 -> "等待扫码"
        802 -> "已扫码，请在手机上确认"
        803 -> "登录成功"
        else -> qr.message ?: if (qr.loading) "正在生成二维码…" else "二维码生成失败"
    }
    val canRefresh = imageFailed || qr.status == 800 || (!qr.loading && qr.imageData == null)
    AppDialog(
        onDismissRequest = viewModel::closeQrLogin,
        title = "${platformLabel(qr.platform)}扫码登录",
        confirmText = if (canRefresh) "重新获取" else "关闭",
        onConfirm = if (canRefresh) ({ viewModel.requestQrLogin(qr.platform) }) else viewModel::closeQrLogin,
        dismissText = if (canRefresh) "关闭" else null,
    ) {
        val hasQrImage = !qr.loading && !imageFailed && (bitmap != null || !qr.imageData.isNullOrBlank())
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (qr.platform == "tencent") "使用手机 QQ 扫描二维码" else "使用${platformLabel(qr.platform)} App 扫描二维码",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Box(
                Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (hasQrImage) Color.White else appRaisedSurfaceColor()),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    imageFailed -> Text("二维码加载失败，请重新获取", color = MiuixTheme.colorScheme.error)
                    qr.loading || (inline && bitmap == null) -> CircularProgressIndicator()
                    bitmap != null -> Image(
                        bitmap = requireNotNull(bitmap),
                        contentDescription = "登录二维码",
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                    )
                    !qr.imageData.isNullOrBlank() -> AsyncImage(
                        model = qr.imageData,
                        onError = { imageFailed = true },
                        contentDescription = "登录二维码",
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        contentScale = ContentScale.Fit,
                    )
                    else -> Text(
                        "二维码生成失败",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Text(
                if (imageFailed) "二维码不可用" else statusText,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MiuixTheme.textStyles.body2,
                color = if (qr.status == 800) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun decodeDataImage(value: String): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val encoded = value.substringAfter("base64,", "")
    if (encoded.isBlank()) return@runCatching null
    val bytes = Base64.decode(encoded, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()
