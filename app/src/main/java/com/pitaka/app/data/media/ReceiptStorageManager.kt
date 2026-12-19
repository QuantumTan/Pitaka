package com.pitaka.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Stores optional receipt photos strictly inside private app storage (`filesDir/receipts/`),
 * downscaled, EXIF-oriented, and compressed to WebP so they stay lightweight and never leak to public galleries.
 */
object ReceiptStorageManager {

    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_DIMENSION_PX = 1280
    private const val WEBP_QUALITY = 80
    private val VALID_FILE_NAME_REGEX = Regex("^[a-zA-Z0-9._-]+$")

    fun importFromUri(context: Context, uri: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val orientation: Int = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val prepared = applyOrientationAndScale(decoded, orientation, MAX_DIMENSION_PX)
        if (prepared !== decoded) {
            decoded.recycle()
        }

        val dir = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
        val fileName = "${UUID.randomUUID()}.webp"
        val outFile = File(dir, fileName)

        val compressedOk = try {
            FileOutputStream(outFile).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                prepared.compress(format, WEBP_QUALITY, fos)
            }
        } finally {
            prepared.recycle()
        }
        if (!compressedOk || !outFile.exists() || outFile.length() == 0L) {
            outFile.delete()
            return null
        }
        fileName
    }.getOrNull()

    internal fun isValidFileName(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        if (fileName == "." || fileName == "..") return false
        return VALID_FILE_NAME_REGEX.matches(fileName)
    }

    fun resolveFile(context: Context, fileName: String?): File? {
        if (!isValidFileName(fileName)) return null
        val receiptsDir = File(context.filesDir, RECEIPTS_DIR)
        val canonicalDir = runCatching { receiptsDir.canonicalFile }.getOrNull() ?: return null
        val candidate = File(receiptsDir, fileName!!)
        val canonicalFile = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        val dirPrefix = canonicalDir.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        if (!canonicalFile.path.startsWith(dirPrefix)) return null
        return if (canonicalFile.isFile) canonicalFile else null
    }

    fun deleteReceipt(context: Context, fileName: String?) {
        resolveFile(context, fileName)?.delete()
    }

    /**
     * Removes files in the private receipts directory that are no longer referenced by any transaction.
     * Returns the number of orphaned files deleted.
     */
    fun pruneOrphanedReceipts(
        context: Context,
        referencedFileNames: Collection<String>,
    ): Int {
        val receiptsDir = File(context.filesDir, RECEIPTS_DIR)
        if (!receiptsDir.isDirectory) return 0
        val canonicalDir = runCatching { receiptsDir.canonicalFile }.getOrNull() ?: return 0
        val dirPrefix = canonicalDir.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        val referenced = if (referencedFileNames is Set<String>) {
            referencedFileNames
        } else {
            referencedFileNames.toHashSet()
        }
        val files = receiptsDir.listFiles() ?: return 0
        var deletedCount = 0
        for (file in files) {
            if (!file.isFile) continue
            if (file.name in referenced) continue
            val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: continue
            if (!canonicalFile.path.startsWith(dirPrefix)) continue
            if (canonicalFile.delete()) {
                deletedCount++
            }
        }
        return deletedCount
    }

    private fun applyOrientationAndScale(
        source: Bitmap,
        orientation: Int,
        maxDim: Int,
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        val largest = max(source.width, source.height)
        if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            matrix.postScale(scale, scale)
        }
        if (matrix.isIdentity) return source
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true,
        )
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while ((largest / (sample * 2)) >= maxDim) {
            sample *= 2
        }
        return sample
    }
}
