package io.github.yueby.musictogether.network

import io.github.yueby.musictogether.model.AppUpdateInfo
import io.github.yueby.musictogether.model.UpdateDownloadSource
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AppUpdateServiceDownloadCancelTest {
    private val content = ByteArray(64 * 1024) { (it % 251).toByte() }
    private val sha256 = MessageDigest.getInstance("SHA-256").digest(content)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private class StallingSource(
        private val data: ByteArray,
        private val onFirstChunk: () -> Unit,
        private val closed: AtomicBoolean,
    ) : Source {
        private var position = 0
        private var emittedFirst = false
        private val lock = Object()

        override fun read(sink: Buffer, byteCount: Long): Long {
            if (closed.get()) throw IOException("Canceled")
            if (position >= data.size) return -1L
            onFirstChunk()
            val count = minOf(byteCount, 8192L, (data.size - position).toLong()).toInt()
            sink.write(data, position, count)
            position += count
            if (!emittedFirst) {
                emittedFirst = true
                return count.toLong()
            }
            val deadline = System.currentTimeMillis() + 5_000
            while (position < data.size && !closed.get() && System.currentTimeMillis() < deadline) {
                synchronized(lock) { lock.wait(20) }
            }
            if (closed.get()) throw IOException("Canceled")
            return count.toLong()
        }

        override fun close() {
            closed.set(true)
            synchronized(lock) { lock.notifyAll() }
        }

        override fun timeout(): Timeout = Timeout.NONE
    }

    @Test
    fun `cancel during body stream closes source deletes temp file and keeps ready apk`() = runBlocking(Dispatchers.IO) {
        val directory = Files.createTempDirectory("update-cancel-test").toFile()
        val client = OkHttpClient()
        try {
            val updateDir = File(directory, "updates").apply { mkdirs() }
            val target = File(updateDir, "music-together-2.0.0.apk")
            target.writeText("already-verified-apk")

            val closed = AtomicBoolean(false)
            val firstChunk = CompletableDeferred<Unit>()
            val interceptingClient = client.newBuilder().addInterceptor { chain ->
                val request = chain.request()
                val source: Source = if (request.url.toString().endsWith(".sha256")) {
                    Buffer().writeUtf8(sha256)
                } else {
                    StallingSource(content, { firstChunk.complete(Unit) }, closed)
                }
                val body = object : ResponseBody() {
                    private val buffered: BufferedSource = source.buffer()
                    override fun contentType() = "application/vnd.android.package-archive".toMediaType()
                    override fun contentLength() = content.size.toLong()
                    override fun source(): BufferedSource = buffered
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body)
                    .build()
            }.build()

            val service = AppUpdateService(interceptingClient)
            val deferred = async {
                service.downloadAndVerify(
                    directory,
                    AppUpdateInfo("2.0.0", "", "https://github.test/app.apk", "https://github.test/app.apk.sha256"),
                    UpdateDownloadSource.GitHub,
                ) {}
            }
            firstChunk.await()
            deferred.cancel()
            try {
                deferred.await()
                fail("Expected CancellationException")
            } catch (_: CancellationException) {
            }

            assertTrue(closed.get())
            assertEquals("already-verified-apk", target.readText())
            assertEquals(listOf("music-together-2.0.0.apk"), updateDir.listFiles()?.map { it.name })
        } finally {
            directory.deleteRecursively()
            client.dispatcher.executorService.shutdownNow()
            client.connectionPool.evictAll()
        }
    }

    @Test
    fun `cancel before checksum response does not overwrite existing ready apk`() = runBlocking(Dispatchers.IO) {
        val directory = Files.createTempDirectory("update-checksum-cancel-test").toFile()
        val client = OkHttpClient()
        try {
            val updateDir = File(directory, "updates").apply { mkdirs() }
            val target = File(updateDir, "music-together-2.0.0.apk")
            target.writeText("already-verified-apk")
            val checksumRequested = CompletableDeferred<Unit>()
            val interceptingClient = client.newBuilder().addInterceptor { chain ->
                val request = chain.request()
                val body: ResponseBody = if (request.url.toString().endsWith(".sha256")) {
                    checksumRequested.complete(Unit)
                    Thread.sleep(200)
                    sha256.toResponseBody("text/plain".toMediaType())
                } else {
                    content.toResponseBody("application/vnd.android.package-archive".toMediaType())
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body)
                    .build()
            }.build()

            val service = AppUpdateService(interceptingClient)
            val deferred = async {
                service.downloadAndVerify(
                    directory,
                    AppUpdateInfo("2.0.0", "", "https://github.test/app.apk", "https://github.test/app.apk.sha256"),
                    UpdateDownloadSource.GitHub,
                ) {}
            }
            checksumRequested.await()
            deferred.cancel()
            try {
                deferred.await()
                fail("Expected CancellationException")
            } catch (_: CancellationException) {
            }

            assertEquals("already-verified-apk", target.readText())
            assertEquals(listOf("music-together-2.0.0.apk"), updateDir.listFiles()?.map { it.name })
        } finally {
            directory.deleteRecursively()
            client.dispatcher.executorService.shutdownNow()
            client.connectionPool.evictAll()
        }
    }
}
