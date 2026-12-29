package io.github.yueby.musictogether.updates

import io.github.yueby.musictogether.model.AppState
import io.github.yueby.musictogether.model.AppUpdateInfo
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCoordinatorTest {
    private val apkFile = File("music-together-2.0.0.apk")

    @Test
    fun `cancel download clears progress without error and allows immediate retry`() = scenario { fixture ->
        val started = CompletableDeferred<Unit>()
        fixture.downloadImpl = { _, onProgress ->
            onProgress(35)
            started.complete(Unit)
            awaitCancellation()
        }
        fixture.coordinator.download()
        started.await()
        yield()
        assertTrue(fixture.current.updateDownloading)
        assertEquals(35, fixture.current.updateDownloadProgress)

        fixture.coordinator.cancelDownload()
        yield()
        assertFalse(fixture.current.updateDownloading)
        assertNull(fixture.current.updateDownloadProgress)
        assertNull(fixture.current.updateError)
        assertFalse(fixture.current.updateReadyToInstall)

        fixture.useChannelDownloads()
        fixture.coordinator.download()
        fixture.succeedNextDownload()
        yield()
        assertFalse(fixture.current.updateDownloading)
        assertTrue(fixture.current.updateReadyToInstall)
        assertEquals(100, fixture.current.updateDownloadProgress)
        fixture.coordinator.install()
        assertEquals(listOf(apkFile.path), fixture.installedPaths)
    }

    @Test
    fun `late uncancellable completion after cancel does not mark apk ready`() = scenario { fixture ->
        val gate = CompletableDeferred<File>()
        fixture.downloadImpl = { _, _ -> withContext(NonCancellable) { gate.await() } }
        fixture.coordinator.download()
        yield()
        fixture.coordinator.cancelDownload()
        fixture.existingFiles += apkFile.path
        gate.complete(apkFile)
        repeat(5) { yield() }
        assertFalse(fixture.current.updateDownloading)
        assertFalse(fixture.current.updateReadyToInstall)
        assertNull(fixture.current.updateDownloadProgress)
    }

    @Test
    fun `already ready apk prevents duplicate download and stays installable`() = scenario { fixture ->
        fixture.coordinator.download()
        fixture.succeedNextDownload()
        yield()
        assertTrue(fixture.current.updateReadyToInstall)

        fixture.coordinator.download()
        assertFalse(fixture.current.updateDownloading)
        assertTrue(fixture.current.updateReadyToInstall)
        fixture.coordinator.install()
        assertEquals(listOf(apkFile.path), fixture.installedPaths)
    }

    @Test
    fun `download failure reports retryable error and successful retry clears it`() = scenario { fixture ->
        fixture.downloadImpl = { _, _ -> throw IllegalStateException("network down") }
        fixture.coordinator.download()
        repeat(5) { yield() }
        assertFalse(fixture.current.updateDownloading)
        assertEquals("更新下载或校验失败，请切换下载源后重试", fixture.current.updateError)
        assertFalse(fixture.current.updateReadyToInstall)

        fixture.downloadImpl = { _, onProgress ->
            onProgress(50)
            apkFile
        }
        fixture.coordinator.download()
        repeat(5) { yield() }
        assertNull(fixture.current.updateError)
        assertTrue(fixture.current.updateReadyToInstall)
        assertEquals(100, fixture.current.updateDownloadProgress)
    }

    @Test
    fun `install with deleted apk resets ready flag and prompts redownload`() = scenario { fixture ->
        fixture.coordinator.download()
        fixture.succeedNextDownload()
        yield()
        assertTrue(fixture.current.updateReadyToInstall)

        fixture.existingFiles.remove(apkFile.path)
        fixture.coordinator.install()
        assertFalse(fixture.current.updateReadyToInstall)
        assertEquals("更新包不可用，请重新下载", fixture.current.updateError)
        assertTrue(fixture.installedPaths.isEmpty())
    }

    @Test
    fun `release change clears previously downloaded apk`() = scenario { fixture ->
        fixture.coordinator.download()
        fixture.succeedNextDownload()
        yield()
        assertTrue(fixture.current.updateReadyToInstall)

        fixture.checkImpl = { _, _, _ -> AppUpdateInfo("2.1.0", "", "https://github.com/a2", "https://github.com/a2.sha256") }
        fixture.coordinator.check(silent = false, releasesApi = "https://api.github.test/releases")
        repeat(5) { yield() }
        assertEquals("2.1.0", fixture.current.updateInfo?.versionName)
        assertFalse(fixture.current.updateReadyToInstall)
    }

    private fun scenario(block: suspend (Fixture) -> Unit) = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        try {
            block(Fixture(scope))
        } finally {
            scope.cancel()
        }
    }

    private class Fixture(private val scope: CoroutineScope) {
        var current: AppState = AppState(
            updateInfo = AppUpdateInfo("2.0.0", "", "https://github.com/a", "https://github.com/a.sha256"),
        )
        val notices = mutableListOf<String>()
        val installedPaths = mutableListOf<String>()
        val existingFiles = mutableSetOf<String>()
        private val completed = kotlinx.coroutines.channels.Channel<File>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        var checkImpl: suspend (String, String, String) -> AppUpdateInfo? = { _, _, _ -> null }
        var downloadImpl: suspend (AppUpdateInfo, (Int?) -> Unit) -> File = { _, _ ->
            completed.receive()
        }

        val coordinator = AppUpdateCoordinator(
            scope = scope,
            state = { current },
            updateState = { transform -> current = transform(current) },
            showNotice = { notices += it },
            checkRelease = { api, version, flavor -> checkImpl(api, version, flavor) },
            downloadApk = { info, _, onProgress -> downloadImpl(info, onProgress) },
            apkExists = { it.path in existingFiles },
            installApk = { installedPaths += it.path; true },
        )

        fun succeedNextDownload(file: File = File("music-together-2.0.0.apk")) {
            existingFiles += file.path
            completed.trySend(file)
        }

        fun useChannelDownloads() {
            downloadImpl = { _, _ -> completed.receive() }
        }
    }
}
