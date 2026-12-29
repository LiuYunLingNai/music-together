package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.ui.designsystem.AppSemanticColors
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.SmallTitle
import io.github.yueby.musictogether.ui.designsystem.AppGroupCard
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.UserRound
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.X
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.yueby.musictogether.model.RoomMember
import io.github.yueby.musictogether.model.RoomState
import io.github.yueby.musictogether.model.visibleRoomMembers
import io.github.yueby.musictogether.model.canKickRoomMember
import io.github.yueby.musictogether.ui.designsystem.AppButton
import io.github.yueby.musictogether.ui.designsystem.AppDialog

private data class MemberAction(val userId: String, val nickname: String, val ban: Boolean?)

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
    val roleOrder = mapOf("owner" to 0, "admin" to 1, "member" to 2)
    val members = visibleRoomMembers(room).sortedWith(
        compareByDescending<RoomMember> { it.isServerAdmin }
            .thenBy { roleOrder[it.role] ?: 9 }
            .thenByDescending { it.isOnline },
    )
    Column(Modifier.fillMaxSize()) {
        if (onClose != null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Lucide.Users, contentDescription = null, Modifier.size(20.dp))
            Text(
                "房间成员 (${room.users.size}/${members.size})",
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.SemiBold,
            )
            onClose?.let { close ->
                HapticIconButton(onClick = close, modifier = Modifier.size(48.dp)) {
                    Icon(Lucide.X, contentDescription = "关闭成员列表")
                }
            }
        }
        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f))
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().overScrollVertical(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item(key = "members") {
            AppGroupCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            members.forEachIndexed { index, member ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = 66.dp))
                val canEditRole = canManageRoles &&
                    !member.isServerAdmin &&
                    member.role != "owner" &&
                    member.id != userId
                val canKick = canKickRoomMember(room, userId, member, canManageRoles)
                val kickActions: (@Composable () -> Unit)? = if (canKick) {
                    {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppButton(
                                text = "移出",
                                onClick = { confirmation = MemberAction(member.id, member.nickname, false) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                primary = false,
                            )
                            AppButton(
                                text = "移出并封禁",
                                onClick = { confirmation = MemberAction(member.id, member.nickname, true) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                primary = false,
                            )
                        }
                    }
                } else {
                    null
                }
                BasicComponent(
                    modifier = Modifier.fillMaxWidth(),
                    startAction = { MemberAvatar(member, room.creatorId) },
                    endActions = {
                        if (canEditRole) {
                            AdminRoleSwitch(
                                member = member,
                                onCheckedChange = { enabled ->
                                    onSetRole(member.id, if (enabled) "admin" else "member")
                                },
                            )
                        } else {
                            MemberRoleLabel(member)
                        }
                    },
                    bottomAction = kickActions,
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = null,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            member.nickname,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 14.sp,
                        )
                        if (member.id == userId) {
                            Text(
                                "你",
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MiuixTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                color = MiuixTheme.colorScheme.onSecondaryContainer,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    MemberClients(member)
                }
            }
            }
            }
            if (canManageRoles) {
                val banned = room.bannedMembers
                if (banned == null) {
                    item {
                        Text(
                            "当前服务端未提供成员移出与封禁管理能力",
                            Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else if (banned.isNotEmpty()) {
                    item(key = "bans-title") { SmallTitle("已封禁成员") }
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
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    confirmation?.let { action ->
        AppDialog(
            title = if (action.ban == null) "解除封禁" else if (action.ban) "移出并封禁成员" else "移出成员",
            onDismissRequest = { confirmation = null },
            confirmText = "确认",
            onConfirm = {
                if (action.ban == null) onUnban(action.userId) else onKick(action.userId, action.ban)
                confirmation = null
            },
        ) {
            Text(when (action.ban) {
                null -> "允许 ${action.nickname} 再次加入本房间？"
                true -> "移出 ${action.nickname} 的所有连接，并禁止再次加入本房间？"
                false -> "将 ${action.nickname} 移出本房间？对方仍可重新加入。"
            })
        }
    }
}

@Composable
private fun MemberAvatar(member: RoomMember, creatorId: String) {
    Box(Modifier.size(40.dp)) {
        if (member.avatarUrl.isNullOrBlank()) {
            Icon(
                Lucide.UserRound,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                tint = if (member.id == creatorId) AppSemanticColors.owner else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        } else {
            AsyncImage(
                model = member.avatarUrl,
                contentDescription = "${member.nickname}头像",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(9.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainer)
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(if (member.isOnline) AppSemanticColors.online else MiuixTheme.colorScheme.outline),
        )
    }
}

@Composable
private fun MemberClients(member: RoomMember) {
    val clients = member.clients.ifEmpty { listOfNotNull(member.client) }
    if (clients.isEmpty()) return
    Column(
        modifier = Modifier.padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        if (!member.isOnline) {
            Text("上次使用：", color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 11.sp)
        }
        clients.forEach { client ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = when (client.kind) {
                        "android" -> Lucide.Smartphone
                        "windows", "desktop" -> Lucide.Monitor
                        else -> Lucide.Globe
                    },
                    contentDescription = null,
                    modifier = Modifier.padding(top = 1.dp).size(14.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = buildString {
                        append(client.label)
                        client.count?.takeIf { it > 1 }?.let { append(" ×$it") }
                    },
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun MemberRoleLabel(member: RoomMember) {
    val label = if (member.isServerAdmin) "服务器管理员" else roleLabel(member.role)
    Text(
        label,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AdminRoleSwitch(member: RoomMember, onCheckedChange: (Boolean) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "管理员",
            maxLines = 1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 11.sp,
        )
        Switch(
            checked = member.role == "admin",
            onCheckedChange = onCheckedChange,
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .semantics {
                    contentDescription = "设置${member.nickname}为管理员"
                },
        )
    }
}
