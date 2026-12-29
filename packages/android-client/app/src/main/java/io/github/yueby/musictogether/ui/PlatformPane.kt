package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.ui.designsystem.AppLoadingState
import io.github.yueby.musictogether.model.ConnectionStatus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Users
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppListErrorFooter
import io.github.yueby.musictogether.ui.designsystem.AppTextAction
import io.github.yueby.musictogether.ui.designsystem.AppTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.yueby.musictogether.MusicTogetherViewModel
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.MyPlatformAuth
import io.github.yueby.musictogether.model.Playlist
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import io.github.yueby.musictogether.ui.designsystem.AppDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val platformOptions = listOf(
    "netease" to "网易云",
    "tencent" to "QQ 音乐",
    "kugou" to "酷狗",
    "bilibili" to "B站",
)

@Composable
fun PlatformPane(state: AppState, viewModel: MusicTogetherViewModel) {
    val connected = state.connectionStatus == ConnectionStatus.Connected
    LaunchedEffect(state.room?.id, connected) {
        if (connected) viewModel.requestPlatformStatus()
    }
    val hub = state.platformHub
    if (!hub.statusLoaded && (hub.statusError != null || !connected && state.room != null)) {
        AppEmptyState(
            icon = Lucide.Users,
            title = hub.statusError ?: "服务器已断开",
            actionText = "重试",
            onAction = viewModel::requestPlatformStatus,
        )
        return
    }
    if (state.room == null) {
        when {
            !connected -> {
                AppEmptyState(
                    icon = Lucide.Users,
                    title = "连接服务器后管理平台账号",
                    summary = "音乐平台账号跟随你在该服务器上的身份保存，进入房间时可选择是否共享 VIP 播放能力",
                )
                return
            }
            state.platformHub.roomRequired -> {
                AppEmptyState(
                    icon = Lucide.Users,
                    title = "加入房间后管理平台账号",
                    summary = "暂未收到账号状态。旧版服务器可能需要在房间内登录和管理。",
                    actionText = "重试",
                    onAction = viewModel::requestPlatformStatus,
                )
                return
            }
            !state.platformHub.statusLoaded -> {
                AppLoadingState()
                return
            }
        }
    }

    PlatformAccountList(state, viewModel)

    if (state.platformHub.qr.open) {
        QrLoginDialog(state.platformHub.qr, viewModel)
    }
}

@Composable
private fun PlatformAccountList(state: AppState, viewModel: MusicTogetherViewModel) {
    val navigator = LocalAppNavigator.current
    var platform by remember { mutableStateOf("netease") }
    var logout by remember(state.selectedServerUrl, state.userId) { mutableStateOf<String?>(null) }
    logout?.let { target ->
        AppDialog(
            title = "退出${platformLabel(target)}账号",
            confirmText = "退出",
            destructive = true,
            onDismissRequest = { logout = null },
            onConfirm = {
                logout = null
                viewModel.logoutPlatform(target)
            },
        ) { Text("将清除本机为当前服务器保存的该平台登录信息，并请求停止账号共享。") }
    }
    var cookieDialogOpen by remember { mutableStateOf(false) }
    var cookiePlatform by remember { mutableStateOf("netease") }
    var cookieText by remember { mutableStateOf("") }
    val hub = state.platformHub
    val myAuth = hub.myAuth.firstOrNull { it.platform == platform }
    val roomAuth = hub.authStatus.firstOrNull { it.platform == platform }
    val conceptAuth = hub.myAuth.firstOrNull { it.platform == "kugou_concept" }
    val conceptRoomAuth = hub.authStatus.firstOrNull { it.platform == "kugou_concept" }

    fun openCookieLogin(targetPlatform: String) {
        cookiePlatform = targetPlatform
        cookieText = ""
        cookieDialogOpen = true
    }

    BoxWithConstraints {
        val columns = adaptiveCardColumnCount(maxWidth)
        LazyColumn(
        modifier = Modifier.fillMaxSize().overScrollVertical(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        hub.statusError?.let { message ->
            item { AppListErrorFooter(message, onRetry = viewModel::requestPlatformStatus) }
        }
        item(key = "intro") {
            MiuixText(
                "登录后可浏览个人歌单，并选择是否为房间共享 VIP 播放能力。",
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
            )
        }
        settingsGroup(null, "platform") {
            AppDropdownPreference(
                title = "音乐平台",
                items = platformOptions.map { it.second },
                selectedIndex = platformOptions.indexOfFirst { it.first == platform }.coerceAtLeast(0),
                onSelectedIndexChange = { index -> platformOptions.getOrNull(index)?.let { platform = it.first } },
            )
        }
        item(key = "login") {
            Box(Modifier.padding(horizontal = 12.dp)) {
                PlatformLoginCard(
                    platform = platform,
                    myAuth = myAuth,
                    roomAuth = roomAuth,
                    statusLoaded = hub.statusLoaded,
                    onQrLogin = { viewModel.requestQrLogin(platform) },
                    onCookieLogin = { openCookieLogin(platform) },
                    onLogout = { logout = platform },
                    compactLabel = if (platform == "kugou") "标准版" else null,
                    onClaimConceptVip = null,
                    isClaimingConceptVip = hub.claimingKugouConceptVip,
                )
            }
        }

        if (myAuth?.loggedIn == true) {
            item(key = "privacy") {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    PlatformPrivacyPreferences(myAuth, hub.pendingPreferences, viewModel)
                }
            }
        }

        if (platform == "kugou") {
            item(key = "concept-login") {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    PlatformLoginCard(
                        platform = "kugou_concept",
                        myAuth = conceptAuth,
                        roomAuth = conceptRoomAuth,
                        statusLoaded = hub.statusLoaded,
                        onQrLogin = { viewModel.requestQrLogin("kugou_concept") },
                        onCookieLogin = { openCookieLogin("kugou_concept") },
                        onLogout = { logout = "kugou_concept" },
                        compactLabel = "概念版",
                        onClaimConceptVip = viewModel::claimKugouConceptVip,
                        isClaimingConceptVip = hub.claimingKugouConceptVip,
                    )
                }
            }
        }

        if (platform == "kugou" && conceptAuth?.loggedIn == true) {
            item(key = "concept-privacy") {
                Box(Modifier.padding(horizontal = 12.dp)) {
                    PlatformPrivacyPreferences(conceptAuth, hub.pendingPreferences, viewModel)
                }
            }
        }

        platformPlaylistItems(
            platform = platform,
            auth = myAuth,
            statusLoaded = hub.statusLoaded,
            playlists = hub.playlists[platform].orEmpty(),
            loading = platform in hub.playlistsLoading,
            error = hub.playlistsError[platform],
            title = "我的${platformCollectionLabel(platform)}",
            showLoggedOutHint = true,
            columns = columns,
            viewModel = viewModel,
            onOpen = navigator::openPlaylist,
        )

        if (platform == "kugou" && conceptAuth?.loggedIn == true) {
            item(key = "concept-divider") { HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
            platformPlaylistItems(
                platform = "kugou_concept",
                auth = conceptAuth,
                statusLoaded = hub.statusLoaded,
                playlists = hub.playlists["kugou_concept"].orEmpty(),
                loading = "kugou_concept" in hub.playlistsLoading,
                error = hub.playlistsError["kugou_concept"],
                title = "概念版歌单",
                showLoggedOutHint = false,
                columns = columns,
                viewModel = viewModel,
                onOpen = navigator::openPlaylist,
            )
        }
    }
    }

    if (cookieDialogOpen) {
        AppDialog(
            onDismissRequest = { cookieDialogOpen = false },
            title = "${platformLabel(cookiePlatform)} Cookie 登录",
            confirmText = "登录",
            onConfirm = {
                viewModel.loginWithPlatformCookie(cookiePlatform, cookieText)
                cookieText = ""
                cookieDialogOpen = false
            },
            confirmEnabled = cookieText.isNotBlank(),
        ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cookie 只会按当前服务端 URL 单独保存在本机，不会写入日志。")
                    AppTextField(
                        value = cookieText,
                        onValueChange = { cookieText = it.take(8000) },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        label = "粘贴平台 Cookie",
                useLabelAsPlaceholder = true,
                        maxLines = 8,
                    )
                }
        }
    }
}

private fun LazyListScope.platformPlaylistItems(
    platform: String,
    auth: MyPlatformAuth?,
    statusLoaded: Boolean,
    playlists: List<Playlist>,
    loading: Boolean,
    error: String?,
    title: String,
    showLoggedOutHint: Boolean,
    columns: Int,
    viewModel: MusicTogetherViewModel,
    onOpen: (Playlist) -> Unit,
) {
    if (auth?.loggedIn == true) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                )
                AppTextAction(
                    onClick = { viewModel.fetchMyPlaylists(platform) },
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            Modifier.size(16.dp).semantics { contentDescription = "正在刷新歌单" },
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Lucide.RefreshCw, null, Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("刷新")
                }
            }
        }
        if (error != null) {
            item { AppListErrorFooter(error, onRetry = { viewModel.fetchMyPlaylists(platform) }) }
        }
        when {
            error != null && playlists.isEmpty() -> Unit
            loading && playlists.isEmpty() -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = "正在加载歌单" })
                }
            }
            playlists.isEmpty() -> item {
                Text(
                    "暂无${platformCollectionLabel(platform)}",
                    Modifier.fillMaxWidth().padding(horizontal = 44.dp, vertical = 32.dp),
                    textAlign = TextAlign.Center,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            else -> adaptiveCardRows(
                items = playlists,
                columns = columns,
                keyPrefix = "platform-playlists:$platform",
                itemKey = { "${it.source}:${it.id}" },
                horizontalSpacing = 8.dp,
                verticalSpacing = 0.dp,
            ) { playlist ->
                Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                    PlaylistRow(playlist) { onOpen(playlist) }
                }
            }
        }
    } else if (showLoggedOutHint) {
        item {
            Text(
                if (statusLoaded) {
                    "登录后即可查看这个平台的个人${platformCollectionLabel(platform)}"
                } else {
                    "正在获取登录状态…"
                },
                Modifier.fillMaxWidth().padding(horizontal = 44.dp, vertical = 32.dp),
                textAlign = TextAlign.Center,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
