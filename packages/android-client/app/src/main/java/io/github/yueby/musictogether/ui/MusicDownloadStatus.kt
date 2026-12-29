package io.github.yueby.musictogether.ui

import io.github.yueby.musictogether.model.DownloadPermissionRequest
import io.github.yueby.musictogether.model.MusicDownloadState

internal enum class MusicDownloadRetryTarget {
    Options,
    Download,
}

internal data class MusicDownloadIssue(
    val message: String,
    val retryTarget: MusicDownloadRetryTarget,
    val quality: String? = null,
)

internal data class DownloadPermissionResult(
    val state: MusicDownloadState,
    val startQuality: String? = null,
)

internal fun beginMusicDownloadPermission(
    current: MusicDownloadState,
    currentTrackId: String?,
    quality: String,
): MusicDownloadState? {
    val trackId = currentTrackId ?: return null
    if (current.permissionRequest?.awaitingResult == true) return null
    if (current.trackId != trackId) return null
    return current.copy(
        permissionRequest = DownloadPermissionRequest(trackId = trackId, quality = quality),
        permissionError = null,
    )
}

internal fun resolveMusicDownloadPermission(
    current: MusicDownloadState,
    currentTrackId: String?,
    granted: Boolean,
): DownloadPermissionResult {
    val request = current.permissionRequest ?: return DownloadPermissionResult(current)
    if (granted) {
        val cleared = current.copy(permissionRequest = null, permissionError = null)
        if (currentTrackId == null || currentTrackId != request.trackId || current.trackId != request.trackId) {
            return DownloadPermissionResult(
                cleared.copy(permissionError = "当前歌曲已变化，请重新选择音质下载"),
            )
        }
        if (current.options.none { it.quality == request.quality }) {
            return DownloadPermissionResult(
                cleared.copy(permissionError = "所选音质已不可用，请刷新音质后重试"),
            )
        }
        return DownloadPermissionResult(cleared, startQuality = request.quality)
    }
    val denied = request.copy(awaitingResult = false, denied = true)
    return DownloadPermissionResult(
        current.copy(
            permissionRequest = denied,
            permissionError = "未授予存储权限，无法保存到所选目录",
        ),
    )
}

internal fun musicDownloadIssues(download: MusicDownloadState): List<MusicDownloadIssue> = buildList {
    if (download.permissionError != null) {
        val quality = download.permissionRequest?.quality ?: download.lastFailedQuality
        add(
            MusicDownloadIssue(
                message = download.permissionError,
                retryTarget = if (quality != null) MusicDownloadRetryTarget.Download else MusicDownloadRetryTarget.Options,
                quality = quality,
            ),
        )
    }
    if (download.downloadError != null) {
        add(
            MusicDownloadIssue(
                message = download.downloadError,
                retryTarget = MusicDownloadRetryTarget.Download,
                quality = download.lastFailedQuality ?: download.downloadingQuality,
            ),
        )
    }
}
