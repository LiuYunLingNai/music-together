package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.DownloadPermissionRequest
import io.github.yueby.musictogether.model.DownloadQualityOption
import io.github.yueby.musictogether.model.MusicDownloadState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MusicDownloadStatusTest {
    private val options = listOf(DownloadQualityOption("320"), DownloadQualityOption("flac"))

    @Test
    fun `permission context is bound to track and rejects duplicate launch while awaiting`() {
        val initial = MusicDownloadState(trackId = "t1", options = options)
        val requested = beginMusicDownloadPermission(initial, "t1", "flac")
        assertNotNull(requested)
        assertEquals("flac", requested!!.permissionRequest?.quality)
        assertNull(beginMusicDownloadPermission(requested, "t1", "320"))
        assertNull(beginMusicDownloadPermission(MusicDownloadState(trackId = "other", options = options), "t1", "flac"))
    }

    @Test
    fun `permission grant after rotation for same track resumes exact quality`() {
        val awaiting = MusicDownloadState(
            trackId = "t1",
            options = options,
            permissionRequest = DownloadPermissionRequest("t1", "flac"),
        )
        val resolved = resolveMusicDownloadPermission(awaiting, "t1", granted = true)
        assertEquals("flac", resolved.startQuality)
        assertNull(resolved.state.permissionRequest)
        assertNull(resolved.state.permissionError)
    }

    @Test
    fun `permission grant after switching track or losing option never starts wrong download`() {
        val awaiting = MusicDownloadState(
            trackId = "t1",
            options = options,
            permissionRequest = DownloadPermissionRequest("t1", "flac"),
        )
        val switched = resolveMusicDownloadPermission(awaiting, "t2", granted = true)
        assertNull(switched.startQuality)
        assertNotNull(switched.state.permissionError)

        val missingQuality = awaiting.copy(options = listOf(DownloadQualityOption("320")))
        val unavailable = resolveMusicDownloadPermission(missingQuality, "t1", granted = true)
        assertNull(unavailable.startQuality)
        assertNotNull(unavailable.state.permissionError)
    }

    @Test
    fun `permission denial is persisted and visible alongside download error even without options`() {
        val awaiting = MusicDownloadState(trackId = "t1", options = emptyList(), permissionRequest = DownloadPermissionRequest("t1", "320"))
        val denied = resolveMusicDownloadPermission(awaiting, "t1", granted = false).state
        assertEquals("320", denied.permissionRequest?.quality)
        assertEquals(false, denied.permissionRequest?.awaitingResult)

        val combined = denied.copy(downloadError = "网络中断", lastFailedQuality = "320")
        val issues = musicDownloadIssues(combined)
        assertEquals(2, issues.size)
        assertEquals(MusicDownloadRetryTarget.Download, issues[0].retryTarget)
        assertEquals("320", issues[0].quality)
        assertEquals("网络中断", issues[1].message)

        val optionsErrorState = combined.copy(optionsError = "获取失败")
        assertEquals(2, musicDownloadIssues(optionsErrorState).size)
    }

    @Test
    fun `download error without quality has null quality for option reload fallback`() {
        val issues = musicDownloadIssues(MusicDownloadState(trackId = "t1", downloadError = "失败"))
        assertEquals(MusicDownloadRetryTarget.Download, issues.single().retryTarget)
        assertNull(issues.single().quality)
    }
}
