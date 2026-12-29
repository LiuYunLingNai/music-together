package io.github.yueby.musictogether.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PlatformRequestTest {
    @Test
    fun timeoutOnlyAffectsTheRequestedPlatformAndKeepsExistingPlaylists() {
        val state = PlatformHubState(
            playlists = mapOf("netease" to listOf(Playlist("1", "旧歌单", "", 10, "netease"))),
            playlistsLoading = setOf("netease", "tencent"),
            playlistsError = mapOf("bilibili" to "离线"),
        )
        val timedOut = state.playlistRequestFailed("netease", "超时")
        assertEquals(setOf("tencent"), timedOut.playlistsLoading)
        assertEquals(mapOf("bilibili" to "离线", "netease" to "超时"), timedOut.playlistsError)
        assertEquals(state.playlists, timedOut.playlists)
        assertSame(timedOut, timedOut.playlistRequestFailed("netease", "晚到的失败"))
    }
}
