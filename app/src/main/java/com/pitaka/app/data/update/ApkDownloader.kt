package com.pitaka.app.data.update

import com.pitaka.app.domain.model.AvailableUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

interface ApkFileDownloader {
    suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File>

    fun cleanupOldDownloads()
}

class ApkDownloader(
    private val updatesDir: File,
    private val openStream: (String) -> Pair<InputStream, Long> = ::defaultOpenHttpsStream,
    private val availableSpaceProvider: (File) -> Long = { it.usableSpace },
) : ApkFileDownloader {

    override suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = update.apkDownloadUrl.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Update download must use HTTPS"))
        }

        if (!updatesDir.exists()) {
            updatesDir.mkdirs()
        }

        if (update.apkSizeBytes > 0L) {
            val requiredBytes = update.apkSizeBytes + MIN_FREE_SPACE_HEADROOM_BYTES
            val availableBytes = runCatching { availableSpaceProvider(updatesDir) }.getOrDefault(0L)
            if (availableBytes in 1L until requiredBytes) {
                return@withContext Result.failure(
                    InsufficientStorageException(
                        requiredBytes = requiredBytes,
                        availableBytes = availableBytes,
                    ),
                )
            }
        }

        val partFile = File(updatesDir, PARTIAL_APK_FILE_NAME)
        val targetFile = File(updatesDir, TARGET_APK_FILE_NAME)
        partFile.delete()

        try {
            val (stream, contentLength) = openStream(url)
            val totalBytes = if (contentLength > 0L) contentLength else update.apkSizeBytes.coerceAtLeast(0L)
            var downloaded = 0L
            var lastReported = -1L

            stream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE_BYTES)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReported >= PROGRESS_EMIT_INTERVAL_BYTES || downloaded == totalBytes) {
                            lastReported = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                partFile.delete()
                return@withContext Result.failure(CorruptApkException("Downloaded APK is empty"))
            }
            if (contentLength > 0L && downloaded != contentLength) {
                partFile.delete()
                return@withContext Result.failure(
                    IOException("Incomplete download ($downloaded of $contentLength bytes)"),
                )
            }
            if (contentLength <= 0L && update.apkSizeBytes > 0L && downloaded != update.apkSizeBytes) {
                partFile.delete()
                return@withContext Result.failure(
                    IOException("Incomplete download ($downloaded of ${update.apkSizeBytes} bytes)"),
                )
            }
            if (!AndroidApkVerifier.hasZipMagicHeader(partFile)) {
                partFile.delete()
                return@withContext Result.failure(
                    CorruptApkException("Downloaded file is not a valid APK archive"),
                )
            }

            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            Result.success(targetFile)
        } catch (cancelled: CancellationException) {
            partFile.delete()
            throw cancelled
        } catch (error: Throwable) {
            partFile.delete()
            Result.failure(error)
        }
    }

    override fun cleanupOldDownloads() {
        if (!updatesDir.exists()) return
        updatesDir.listFiles()?.forEach { file ->
            if (file.isFile) {
                file.delete()
            }
        }
    }

    companion object {
        private const val TARGET_APK_FILE_NAME = "pitaka-update.apk"
        private const val PARTIAL_APK_FILE_NAME = "pitaka-update.apk.part"
        private const val BUFFER_SIZE_BYTES = 16 * 1024
        private const val PROGRESS_EMIT_INTERVAL_BYTES = 32 * 1024L
        private const val MIN_FREE_SPACE_HEADROOM_BYTES = 20L * 1024L * 1024L
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 5

        private fun defaultOpenHttpsStream(initialUrl: String): Pair<InputStream, Long> {
            var currentUrl = initialUrl
            repeat(MAX_REDIRECTS) {
                if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                    throw IOException("Refusing non-HTTPS redirect")
                }
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "Pitaka-Android-Updater")
                }
                val code = try {
                    connection.responseCode
                } catch (error: Throwable) {
                    connection.disconnect()
                    throw error
                }
                when (code) {
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308 -> {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        if (location.isNullOrBlank()) {
                            throw IOException("Missing redirect location")
                        }
                        currentUrl = URL(URL(currentUrl), location).toString()
                    }
                    in 200..299 -> {
                        val length = connection.contentLengthLong
                        val rawStream = try {
                            connection.inputStream
                        } catch (error: Throwable) {
                            connection.disconnect()
                            throw error
                        }
                        val wrapped = object : InputStream() {
                            override fun read(): Int = rawStream.read()
                            override fun read(b: ByteArray, off: Int, len: Int): Int = rawStream.read(b, off, len)
                            override fun close() {
                                try {
                                    rawStream.close()
                                } finally {
                                    connection.disconnect()
                                }
                            }
                        }
                        return wrapped to length
                    }
                    else -> {
                        connection.disconnect()
                        throw HttpStatusException(code, "Download failed with HTTP $code")
                    }
                }
            }
            throw IOException("Too many redirects while downloading update")
        }
    }
}
