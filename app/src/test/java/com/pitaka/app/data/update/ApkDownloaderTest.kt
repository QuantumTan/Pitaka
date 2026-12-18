package com.pitaka.app.data.update

import com.pitaka.app.domain.model.AvailableUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class ApkDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun sampleUpdate(
        url: String = "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka.apk",
        sizeBytes: Long = 1024L,
    ) = AvailableUpdate(
        versionName = "0.2.0",
        tagName = "v0.2.0",
        releaseNotes = "Update",
        apkDownloadUrl = url,
        apkSizeBytes = sizeBytes,
        assetName = "pitaka.apk",
    )

    private fun validZipPayload(size: Int): ByteArray = ByteArray(size) { (it % 127).toByte() }.apply {
        this[0] = 0x50
        this[1] = 0x4B
        this[2] = 0x03
        this[3] = 0x04
    }

    @Test
    fun streamsApkAndReportsProgressToTargetFile() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val payload = validZipPayload(20_000)
        val progressEvents = mutableListOf<Pair<Long, Long>>()

        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(payload) to payload.size.toLong() },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )

        val result = downloader.download(sampleUpdate(sizeBytes = payload.size.toLong())) { downloaded, total ->
            progressEvents += downloaded to total
        }

        assertTrue(result.isSuccess)
        val apkFile = result.getOrThrow()
        assertTrue(apkFile.exists())
        assertArrayEquals(payload, apkFile.readBytes())
        assertTrue(progressEvents.isNotEmpty())
        assertEquals(payload.size.toLong(), progressEvents.last().first)
        assertEquals(payload.size.toLong(), progressEvents.last().second)
    }

    @Test
    fun rejectsNonHttpsUrlsWithoutOpeningStream() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        var opened = false
        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = {
                opened = true
                ByteArrayInputStream(validZipPayload(8)) to 8L
            },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )

        val result = downloader.download(sampleUpdate(url = "http://insecure.example.com/pitaka.apk")) { _, _ -> }
        assertTrue(result.isFailure)
        assertFalse(opened)
    }

    @Test
    fun failsFastWhenFreeStorageIsBelowRequiredHeadroom() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        var opened = false
        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = {
                opened = true
                ByteArrayInputStream(validZipPayload(1024)) to 1024L
            },
            availableSpaceProvider = { 5L * 1024L * 1024L },
        )

        val result = downloader.download(sampleUpdate(sizeBytes = 15L * 1024L * 1024L)) { _, _ -> }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is InsufficientStorageException)
        assertFalse(opened)
    }

    @Test
    fun rejectsNonZipCaptivePortalPayloadAndCleansPartialFile() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val htmlPayload = "<html><body>Sign in to Wi-Fi</body></html>".toByteArray()

        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(htmlPayload) to htmlPayload.size.toLong() },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )

        val result = downloader.download(sampleUpdate(sizeBytes = htmlPayload.size.toLong())) { _, _ -> }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is CorruptApkException)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())
    }

    @Test
    fun deletesPartialFileWhenStreamFailsMidDownload() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val failingStream = object : InputStream() {
            private var emitted = 0
            override fun read(): Int {
                if (emitted < 16) {
                    emitted++
                    return 42
                }
                throw IOException("Connection reset")
            }
        }

        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { failingStream to 100L },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )

        val result = downloader.download(sampleUpdate()) { _, _ -> }
        assertTrue(result.isFailure)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())
    }

    @Test
    fun rejectsTruncatedApkWhenByteCountDoesNotMatchContentLengthOrExpectedSize() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val truncatedPayload = validZipPayload(128)

        val downloaderWithContentLength = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(truncatedPayload) to 1024L },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )
        val result1 = downloaderWithContentLength.download(sampleUpdate()) { _, _ -> }
        assertTrue(result1.isFailure)
        assertTrue(result1.exceptionOrNull()?.message?.contains("Incomplete download") == true)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())

        val downloaderWithoutContentLength = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(truncatedPayload) to -1L },
            availableSpaceProvider = { 500L * 1024L * 1024L },
        )
        val result2 = downloaderWithoutContentLength.download(sampleUpdate(sizeBytes = 1024L)) { _, _ -> }
        assertTrue(result2.isFailure)
        assertTrue(result2.exceptionOrNull()?.message?.contains("Incomplete download") == true)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())
    }
}
