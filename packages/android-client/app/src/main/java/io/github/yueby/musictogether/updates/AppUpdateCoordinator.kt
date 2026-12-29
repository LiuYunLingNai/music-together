package io.github.yueby.musictogether.updates

import android.app.Application
import io.github.yueby.musictogether.BuildConfig
import io.github.yueby.musictogether.logging.AppLogger
import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.AppUpdateInfo
import io.github.yueby.musictogether.model.UpdateDownloadSource
import io.github.yueby.musictogether.network.AppUpdateInstaller
import io.github.yueby.musictogether.network.AppUpdateService
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Owns update checking, download verification, and the downloaded APK
 * lifecycle. The ViewModel remains the public UI facade and supplies state
 * mutation callbacks.
 */
internal class AppUpdateCoordinator(
    private val scope: CoroutineScope,
    private val state: () -> AppState,
    private val updateState: ((AppState) -> AppState) -> Unit,
    private val showNotice: (String) -> Unit,
    application: Application? = null,
    service: AppUpdateService? = null,
    private val checkRelease: suspend (String, String, String) -> AppUpdateInfo? = { api, version, flavor ->
        checkNotNull(service).latestRelease(api, version, flavor)
    },
    private val downloadApk: suspend (AppUpdateInfo, UpdateDownloadSource, (Int?) -> Unit) -> File =
        { update, source, onProgress ->
            checkNotNull(service).downloadAndVerify(checkNotNull(application).cacheDir, update, source, onProgress)
        },
    private val apkExists: (File) -> Boolean = { it.exists() },
    private val installApk: (File) -> Boolean = { AppUpdateInstaller.install(checkNotNull(application), it) },
) {
    private var readyApk: File? = null
    private var readyApkVersion: String? = null
    private var downloadJob: Job? = null
    private var downloadGeneration = 0L

    fun check(silent: Boolean, releasesApi: String) {
        if (state().updateChecking || state().updateDownloading) return
        updateState { it.copy(updateChecking = true, updateError = null) }
        scope.launch {
            runCatching {
                checkRelease(releasesApi, BuildConfig.VERSION_NAME, BuildConfig.FLAVOR)
            }.onSuccess { update ->
                val keepDownloadedApk =
                    update != null &&
                        update.versionName == readyApkVersion &&
                        hasReadyApk()
                if (!keepDownloadedApk) {
                    readyApk = null
                    readyApkVersion = null
                }
                updateState {
                    it.copy(
                        updateChecking = false,
                        updateInfo = update,
                        updateReadyToInstall = keepDownloadedApk,
                        updateError = null,
                    )
                }
                if (update != null && !silent) showNotice("发现新版本 v${update.versionName}")
            }.onFailure { error ->
                AppLogger.warn("Update", "release check failed: ${error.message}")
                updateState {
                    it.copy(
                        updateChecking = false,
                        updateError = if (silent) null else "更新检查失败，请检查网络后重试",
                    )
                }
            }
        }
    }

    fun download() {
        val update = state().updateInfo ?: return
        val source = state().updateSource
        if (state().updateDownloading) return
        if (hasReadyApk() && readyApkVersion == update.versionName) {
            updateState { it.copy(updateReadyToInstall = true, updateError = null) }
            return
        }
        val generation = ++downloadGeneration
        downloadJob?.cancel()
        updateState {
            it.copy(
                updateDownloading = true,
                updateDownloadProgress = 0,
                updateError = null,
            )
        }
        downloadJob = scope.launch {
            try {
                val apk = downloadApk(update, source) { progress ->
                    if (generation == downloadGeneration) {
                        updateState { it.copy(updateDownloadProgress = progress) }
                    }
                }
                if (generation != downloadGeneration) return@launch
                readyApk = apk
                readyApkVersion = update.versionName
                updateState {
                    it.copy(
                        updateDownloading = false,
                        updateDownloadProgress = 100,
                        updateReadyToInstall = true,
                        updateError = null,
                    )
                }
                showNotice("更新包已下载并完成校验")
            } catch (error: CancellationException) {
                if (generation == downloadGeneration) restoreAfterDownloadEnd(updateError = null)
                throw error
            } catch (error: Throwable) {
                if (generation != downloadGeneration) return@launch
                AppLogger.warn("Update", "download failed: ${error.message}")
                restoreAfterDownloadEnd("更新下载或校验失败，请切换下载源后重试")
            }
        }
    }

    fun cancelDownload() {
        if (!state().updateDownloading) return
        downloadGeneration++
        downloadJob?.cancel()
        downloadJob = null
        restoreAfterDownloadEnd(updateError = null)
        showNotice("已取消更新包下载，可重新下载")
    }

    fun install() {
        val apk = readyApk?.takeIf { apkExists(it) } ?: run {
            updateState { it.copy(updateReadyToInstall = false, updateError = "更新包不可用，请重新下载") }
            return
        }
        if (!installApk(apk)) {
            showNotice("请允许本应用安装未知来源应用后，再次点击安装")
        }
    }

    private fun hasReadyApk(): Boolean = readyApk?.let { apkExists(it) } == true

    private fun restoreAfterDownloadEnd(updateError: String?) {
        val keepReady = hasReadyApk() && readyApkVersion != null && readyApkVersion == state().updateInfo?.versionName
        updateState {
            it.copy(
                updateDownloading = false,
                updateDownloadProgress = null,
                updateReadyToInstall = keepReady,
                updateError = if (keepReady) null else updateError,
            )
        }
    }
}
