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

    private fun sampleUpdate(url: String = "https://github.com/QuantumTan/Pitaka/releases/download/v0.2.0/pitaka.apk") =
        AvailableUpdate(
            versionName = "0.2.0",
            tagName = "v0.2.0",
            releaseNotes = "Update",
            apkDownloadUrl = url,
            apkSizeBytes = 1024L,
            assetName = "pitaka.apk",
        )

    @Test
    fun streamsApkAndReportsProgressToTargetFile() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val payload = ByteArray(20_000) { (it % 127).toByte() }
        val progressEvents = mutableListOf<Pair<Long, Long>>()

        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(payload) to payload.size.toLong() },
        )

        val result = downloader.download(sampleUpdate()) { downloaded, total ->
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
                ByteArrayInputStream(byteArrayOf(1, 2, 3)) to 3L
            },
        )

        val result = downloader.download(sampleUpdate(url = "http://insecure.example.com/pitaka.apk")) { _, _ -> }
        assertTrue(result.isFailure)
        assertFalse(opened)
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
        )

        val result = downloader.download(sampleUpdate()) { _, _ -> }
        assertTrue(result.isFailure)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())
    }

    @Test
    fun rejectsTruncatedApkWhenByteCountDoesNotMatchContentLength() = runTest {
        val updatesDir = tempFolder.newFolder("updates")
        val truncatedPayload = ByteArray(128) { 7 }

        val downloader = ApkDownloader(
            updatesDir = updatesDir,
            openStream = { ByteArrayInputStream(truncatedPayload) to 1024L },
        )

        val result = downloader.download(sampleUpdate()) { _, _ -> }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Incomplete download") == true)
        assertEquals(emptyList<String>(), updatesDir.list()?.toList().orEmpty())
    }
}
