package io.github.yueby.musictogether.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.ShieldOff
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.UserMinus
import com.composables.icons.lucide.UserRound
import com.composables.icons.lucide.UserX
import com.composables.icons.lucide.Users
import io.github.yueby.musictogether.model.RoomMember
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.canKickRoomMember
import io.github.yueby.musictogether.model.visibleRoomMembers
import io.github.yueby.musictogether.ui.designsystem.AppAnchorMenu
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppDialog
import io.github.yueby.musictogether.ui.designsystem.AppEmptyState
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import io.github.yueby.musictogether.ui.designsystem.AppMenuItem
import io.github.yueby.musictogether.ui.designsystem.AppSectionHeader
import io.github.yueby.musictogether.ui.designsystem.AppSemanticColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private data class MemberAction(val userId: String, val nickname: String, val ban: Boolean?)

private val memberRoleOrder = mapOf("owner" to 0, "admin" to 1, "member" to 2)

@Composable
internal fun MembersPane(
    room: RoomState,
    userId: String?,
    canManageRoles: Boolean,
    onSetRole: (String, String) -> Unit,
    onKick: (String, Boolean) -> Unit,
    onUnban: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    onClose: (() -> Unit)? = null,
) {
    var confirmation by remember(room.id) { mutableStateOf<MemberAction?>(null) }
    val members = remember(room) {
        visibleRoomMembers(room).sortedWith(
            compareByDescending<RoomMember> { it.isOnline }
                .thenByDescending { it.isServerAdmin }
                .thenBy { memberRoleOrder[it.role] ?: 9 },
        )
    }
    val onlineMembers = remember(members) { members.filter { it.isOnline } }
    val offlineMembers = remember(members) { members.filter { !it.isOnline } }

    val listContent: @Composable (PaddingValues) -> Unit = { padding ->
        if (members.isEmpty()) {
            AppEmptyState(
                icon = Lucide.Users,
                title = "暂无房间成员",
                summary = "成员加入后会显示在这里",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().overScrollVertical(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
            ) {
                item(key = "summary") {
                    MembersSummaryStrip(
                        onlineCount = onlineMembers.size,
                        totalCount = members.size,
                        adminCount = members.count { it.isServerAdmin || it.role == "owner" || it.role == "admin" },
                        bannedCount = if (canManageRoles) room.bannedMembers?.size ?: 0 else 0,
                    )
                }
                if (onlineMembers.isNotEmpty()) {
                    item(key = "online-title") {
                        AppSectionHeader("在线 · ${onlineMembers.size}")
                    }
                    item(key = "online") {
                        MemberGroupCard(
                            members = onlineMembers,
                            room = room,
                            userId = userId,
                            canManageRoles = canManageRoles,
                            onSetRole = onSetRole,
                            onConfirmAction = { confirmation = it },
                        )
                    }
                }
                if (offlineMembers.isNotEmpty()) {
                    item(key = "offline-title") {
                        AppSectionHeader("离线 · ${offlineMembers.size}")
                    }
                    item(key = "offline") {
                        MemberGroupCard(
                            members = offlineMembers,
                            room = room,
                            userId = userId,
                            canManageRoles = canManageRoles,
                            onSetRole = onSetRole,
                            onConfirmAction = { confirmation = it },
                        )
                    }
                }
                if (canManageRoles) {
                    val banned = room.bannedMembers
                    if (banned == null) {
                        item(key = "no-ban-api") {
                            Text(
                                "当前服务端未提供成员移出与封禁管理能力",
                                Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    } else if (banned.isNotEmpty()) {
                        item(key = "bans-title") { AppSectionHeader("已封禁 · ${banned.size}") }
                        item(key = "bans") {
                            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                banned.forEachIndexed { index, ban ->
                                    if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp))
                                    BasicComponent(
                                        modifier = Modifier.fillMaxWidth(),
                                        title = ban.nickname,
                                        endActions = {
                                            AppButton(
                                                text = "解封",
                                                onClick = { confirmation = MemberAction(ban.id, ban.nickname, null) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                                primary = false,
                                            )
                                        },
                                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        onClose?.let { close ->
            RoomPanelHeader(
                title = "房间成员 (${onlineMembers.size}/${members.size})",
                closeDescription = "关闭成员列表",
                onDismiss = close,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            listContent(contentPadding)
        }
    }

    confirmation?.let { action ->
        AppDialog(
            title = if (action.ban == null) "解除封禁" else if (action.ban) "移出并封禁成员" else "移出成员",
            onDismissRequest = { confirmation = null },
            confirmText = if (action.ban == null) "解封" else if (action.ban) "封禁" else "移出",
            destructive = action.ban != null,
            onConfirm = {
                if (action.ban == null) onUnban(action.userId) else onKick(action.userId, action.ban)
                confirmation = null
            },
        ) {
            Text(
                when (action.ban) {
                    null -> "允许 ${action.nickname} 再次加入本房间？"
                    true -> "移出 ${action.nickname} 的所有连接，并禁止再次加入本房间？"
                    false -> "将 ${action.nickname} 移出本房间？对方仍可重新加入。"
                },
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun MembersSummaryStrip(
    onlineCount: Int,
    totalCount: Int,
    adminCount: Int,
    bannedCount: Int,
) {
    AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SummaryMetric(
                label = "在线",
                value = "$onlineCount",
                dotColor = AppSemanticColors.online,
            )
            SummaryMetric(label = "成员", value = "$totalCount")
            SummaryMetric(label = "管理", value = "$adminCount")
            if (bannedCount > 0) {
                SummaryMetric(
                    label = "已封禁",
                    value = "$bannedCount",
                    dotColor = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, dotColor: Color? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            dotColor?.let {
                Box(Modifier.size(7.dp).clip(CircleShape).background(it))
            }
            Text(
                value,
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun MemberGroupCard(
    members: List<RoomMember>,
    room: RoomState,
    userId: String?,
    canManageRoles: Boolean,
    onSetRole: (String, String) -> Unit,
    onConfirmAction: (MemberAction) -> Unit,
) {
    AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        members.forEachIndexed { index, member ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 70.dp))
            MemberRow(
                member = member,
                room = room,
                userId = userId,
                canManageRoles = canManageRoles,
                onSetRole = onSetRole,
                onConfirmAction = onConfirmAction,
            )
        }
    }
}

@Composable
private fun MemberRow(
    member: RoomMember,
    room: RoomState,
    userId: String?,
    canManageRoles: Boolean,
    onSetRole: (String, String) -> Unit,
    onConfirmAction: (MemberAction) -> Unit,
) {
    val canEditRole = canManageRoles &&
        !member.isServerAdmin &&
        member.role != "owner" &&
        member.id != userId
    val canKick = canKickRoomMember(room, userId, member, canManageRoles)
    var menuOpen by remember(member.id) { mutableStateOf(false) }

    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        startAction = { MemberAvatar(member, room.creatorId) },
        endActions = {
            if (canEditRole || canKick) {
                AppAnchorMenu(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    icon = Lucide.EllipsisVertical,
                    contentDescription = "${member.nickname}的成员操作",
                    iconTint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                ) {
                    if (canEditRole) {
                        val isAdmin = member.role == "admin"
                        add(
                            AppMenuItem(
                                text = if (isAdmin) "取消管理员" else "设为管理员",
                                icon = if (isAdmin) Lucide.ShieldOff else Lucide.ShieldCheck,
                                onClick = { onSetRole(member.id, if (isAdmin) "member" else "admin") },
                            ),
                        )
                    }
                    if (canKick) {
                        add(
                            AppMenuItem(
                                text = "移出房间",
                                icon = Lucide.UserMinus,
                                onClick = { onConfirmAction(MemberAction(member.id, member.nickname, false)) },
                            ),
                        )
                        add(
                            AppMenuItem(
                                text = "移出并封禁",
                                icon = Lucide.UserX,
                                destructive = true,
                                onClick = { onConfirmAction(MemberAction(member.id, member.nickname, true)) },
                            ),
                        )
                    }
                }
            }
        },
        insideMargin = PaddingValues(start = 16.dp, end = if (canEditRole || canKick) 6.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        onClick = if (canEditRole || canKick) ({ menuOpen = true }) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    member.nickname,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = if (member.isOnline) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (member.id == userId) {
                    MemberBadge("你", MiuixTheme.colorScheme.secondaryContainer, MiuixTheme.colorScheme.onSecondaryContainer)
                }
                when {
                    member.isServerAdmin -> MemberBadge("服管", MiuixTheme.colorScheme.primary.copy(alpha = 0.14f), MiuixTheme.colorScheme.primary)
                    member.role == "owner" -> MemberBadge("房主", AppSemanticColors.owner.copy(alpha = 0.16f), AppSemanticColors.owner)
                    member.role == "admin" -> MemberBadge("管理员", MiuixTheme.colorScheme.primary.copy(alpha = 0.14f), MiuixTheme.colorScheme.primary)
                }
            }
            MemberClients(member)
        }
    }
}

@Composable
private fun MemberBadge(label: String, container: Color, content: Color) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(container)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = content,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
    )
}

@Composable
private fun MemberAvatar(member: RoomMember, creatorId: String) {
    val isOwner = member.id == creatorId
    val fallbackBg = when {
        isOwner -> AppSemanticColors.owner.copy(alpha = 0.16f)
        member.isOnline -> MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val fallbackTint = when {
        isOwner -> AppSemanticColors.owner
        member.isOnline -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val initial = member.nickname.trim().firstOrNull()?.uppercase()
    Box(Modifier.size(42.dp)) {
        Box(
            modifier = Modifier.fillMaxSize().clip(CircleShape).background(fallbackBg),
            contentAlignment = Alignment.Center,
        ) {
            if (!initial.isNullOrBlank()) {
                Text(
                    initial,
                    color = fallbackTint,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Icon(
                    Lucide.UserRound,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = fallbackTint,
                )
            }
            if (!member.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = member.avatarUrl,
                    contentDescription = "${member.nickname}头像",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(11.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .padding(2.dp)
                .clip(CircleShape)
                .background(if (member.isOnline) AppSemanticColors.online else MiuixTheme.colorScheme.outline),
        )
    }
}

@Composable
private fun MemberClients(member: RoomMember) {
    val clients = member.clients.ifEmpty { listOfNotNull(member.client) }
    if (clients.isEmpty()) {
        Text(
            if (member.isOnline) "在线" else "离线",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!member.isOnline) {
            Text(
                "上次使用",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        clients.take(3).forEach { client ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = when (client.kind) {
                        "android" -> Lucide.Smartphone
                        "windows", "desktop" -> Lucide.Monitor
                        else -> Lucide.Globe
                    },
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = buildString {
                        append(client.label)
                        client.count?.takeIf { it > 1 }?.let { append(" ×$it") }
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
