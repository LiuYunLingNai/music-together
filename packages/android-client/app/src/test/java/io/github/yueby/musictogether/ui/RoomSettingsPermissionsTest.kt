package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.RoomSettingFields
import io.github.yueby.musictogether.network.toRoomState
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSettingsPermissionsTest {
    @Test
    fun ownerCanManageAllSettings() {
        val permissions = roomSettingsPermissions(role = "owner", isServerAdmin = false)

        assertTrue(permissions.canManageAllSettings)
        assertTrue(permissions.canAdjustAudioQuality)
    }

    @Test
    fun roomAdminCanOnlyAdjustAudioQuality() {
        val permissions = roomSettingsPermissions(role = "admin", isServerAdmin = false)

        assertFalse(permissions.canManageAllSettings)
        assertTrue(permissions.canAdjustAudioQuality)
    }

    @Test
    fun serverAdminCanManageAllSettings() {
        val permissions = roomSettingsPermissions(role = "member", isServerAdmin = true)

        assertTrue(permissions.canManageAllSettings)
        assertTrue(permissions.canAdjustAudioQuality)
    }

    @Test
    fun memberCannotManageRoomSettings() {
        val permissions = roomSettingsPermissions(role = "member", isServerAdmin = false)

        assertFalse(permissions.canManageAllSettings)
        assertFalse(permissions.canAdjustAudioQuality)
    }

    @Test
    fun temporaryAdminAndMemberRolesFollowRoomUserSnapshot() {
        val room = JSONObject("""{
          "id":"r1","creatorId":"owner","hostId":"temp-admin","audioQuality":"320",
          "hasPassword":false,"permanent":false,"playMode":"sequential",
          "users":[
            {"id":"owner","role":"owner"},
            {"id":"temp-admin","role":"admin"},
            {"id":"member","role":"member"},
            {"id":"srv","role":"member","isServerAdmin":true}
          ],
          "queue":[],"playState":{}
        }""").toRoomState()

        val tempAdmin = resolveRoomSettingsPermissions(room, "temp-admin", null)
        assertTrue(tempAdmin.canAdjustAudioQuality)
        assertFalse(tempAdmin.canManageAllSettings)
        assertTrue(canUpdateRoomSetting(RoomSettingFields.AUDIO_QUALITY, tempAdmin))
        assertFalse(canUpdateRoomSetting(RoomSettingFields.HIDDEN, tempAdmin))
        assertFalse(canUpdateRoomSetting(RoomSettingFields.ROAMING_ENABLED, tempAdmin))

        // hostId is playback conductor only; an ordinary member must not gain settings access.
        val member = resolveRoomSettingsPermissions(room, "member", null)
        assertFalse(member.canAdjustAudioQuality)
        assertFalse(canUpdateRoomSetting(RoomSettingFields.AUDIO_QUALITY, member))

        assertTrue(resolveRoomSettingsPermissions(room, "srv", "admin").canManageAllSettings)
        assertTrue(resolveRoomSettingsPermissions(room, "member", "admin").canManageAllSettings)
        assertFalse(resolveRoomSettingsPermissions(room, null, "admin").canManageAllSettings)
        assertFalse(resolveRoomSettingsPermissions(room, "missing", null).canManageAllSettings)
    }
}
