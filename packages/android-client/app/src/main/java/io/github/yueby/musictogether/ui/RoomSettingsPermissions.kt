package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.RoomSettingFields
import io.github.yueby.musictogether.model.RoomState

internal data class RoomSettingsPermissions(
    val canManageAllSettings: Boolean,
    val canAdjustAudioQuality: Boolean,
)

internal fun roomSettingsPermissions(role: String?, isServerAdmin: Boolean): RoomSettingsPermissions {
    val canManageAllSettings = role == "owner" || isServerAdmin
    return RoomSettingsPermissions(
        canManageAllSettings = canManageAllSettings,
        canAdjustAudioQuality = canManageAllSettings || role == "admin",
    )
}

internal fun resolveRoomSettingsPermissions(
    room: RoomState,
    userId: String?,
    accountProfileRole: String?,
): RoomSettingsPermissions {
    val member = room.users.firstOrNull { it.id == userId } ?: return RoomSettingsPermissions(false, false)
    return roomSettingsPermissions(
        role = member.role,
        isServerAdmin = member.isServerAdmin || accountProfileRole == "admin",
    )
}

internal fun canUpdateRoomSetting(field: String, permissions: RoomSettingsPermissions): Boolean =
    permissions.canManageAllSettings ||
        (permissions.canAdjustAudioQuality && field == RoomSettingFields.AUDIO_QUALITY)
