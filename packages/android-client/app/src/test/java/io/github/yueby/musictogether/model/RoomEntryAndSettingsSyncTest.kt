package io.github.yueby.musictogether.model

import io.github.yueby.musictogether.network.toRoomState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomEntryAndSettingsSyncTest {
    @Test
    fun lateConnectionSkipsExpiredOrMismatchedAttemptsButRejoinsCurrentRoom() {
        val entry = roomEntryAttempt(RoomEntryKind.Join, RoomEntrySurface.Form, "server", "target", 10)
        assertTrue(entry.shouldJoinOnConnect("server", "target", null))
        assertFalse(entry.shouldJoinOnConnect("other", "target", null))
        assertFalse(entry.shouldJoinOnConnect("server", "old", "old"))
        assertFalse(entry.failed("超时").shouldJoinOnConnect("server", "target", null))
        assertTrue(RoomEntryState().shouldJoinOnConnect("server", "old", "old"))
    }

    private fun room() = JSONObject("""{
      "id":"room-1","creatorId":"u1","audioQuality":"320","hasPassword":false,"permanent":false,
      "hidden":true,"allowTemporaryAdminTrackRemoval":true,"roamingEnabled":false,
      "roamingSource":"netease","roamingMode":"DEFAULT","users":[],"queue":[],"playState":{}
    }""").toRoomState()

    @Test
    fun `room entry attempts stay isolated by kind target and attempt id`() {
        val attempt = roomEntryAttempt(RoomEntryKind.Join, RoomEntrySurface.Lobby, "https://a", "r1", 7L)
        assertTrue(attempt.busy)
        assertTrue(attempt.isCurrentAttempt(RoomEntryKind.Join, 7L))
        assertFalse(attempt.isCurrentAttempt(RoomEntryKind.Create, 7L))
        assertFalse(attempt.isCurrentAttempt(RoomEntryKind.Join, 8L))
        assertTrue(attempt.matches(RoomEntryKind.Join, "https://a", "r1"))

        val failed = attempt.failed("密码错误", "WRONG_PASSWORD")
        assertFalse(failed.busy)
        assertEquals("密码错误", failed.error)
        assertEquals("WRONG_PASSWORD", failed.errorCode)
        assertFalse(failed.isCurrentAttempt(RoomEntryKind.Join, 7L))
    }

    @Test
    fun `settings pending clears only when authoritative snapshot matches expected value`() {
        val current = room()
        var sync = RoomSettingsSyncState()
            .begin(RoomSettingFields.HIDDEN, "false")
            .begin(RoomSettingFields.AUDIO_QUALITY, "999")

        // Unrelated or stale broadcasts with old values must not clear pending.
        val stale = sync.reconcile(current)
        assertEquals(sync, stale)

        val confirmedHidden = current.copy(hidden = false)
        sync = sync.reconcile(confirmedHidden)
        assertFalse(sync.isPending(RoomSettingFields.HIDDEN))
        assertTrue(sync.isPending(RoomSettingFields.AUDIO_QUALITY))

        val confirmedQuality = confirmedHidden.copy(audioQuality = "999")
        sync = sync.reconcile(confirmedQuality)
        assertTrue(sync.pending.isEmpty())
    }

    @Test
    fun `settings failure clears pending and records field error until next attempt`() {
        val sync = RoomSettingsSyncState()
            .begin(RoomSettingFields.PERMANENT, "true")
            .fail(setOf(RoomSettingFields.PERMANENT), "只有房主可以修改")

        assertFalse(sync.isPending(RoomSettingFields.PERMANENT))
        assertEquals("只有房主可以修改", sync.errorFor(RoomSettingFields.PERMANENT))

        val retried = sync.begin(RoomSettingFields.PERMANENT, "true")
        assertTrue(retried.isPending(RoomSettingFields.PERMANENT))
        assertEquals(null, retried.errorFor(RoomSettingFields.PERMANENT))
    }
}
