package com.pitaka.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Stores optional receipt photos strictly inside private app storage (`filesDir/receipts/`),
 * downscaled and compressed to WebP so they stay lightweight and never leak to public galleries.
 */
object ReceiptStorageManager {

    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_DIMENSION_PX = 1280
    private const val WEBP_QUALITY = 80

    fun importFromUri(context: Context, uri: Uri): String? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val dir = File(context.filesDir, RECEIPTS_DIR).apply { mkdirs() }
        val fileName = "${UUID.randomUUID()}.webp"
        val outFile = File(dir, fileName)

        try {
            FileOutputStream(outFile).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                bitmap.compress(format, WEBP_QUALITY, fos)
            }
        } finally {
            bitmap.recycle()
        }
        fileName
    }.getOrNull()

    fun resolveFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        val file = File(File(context.filesDir, RECEIPTS_DIR), safeName)
        return if (file.exists()) file else null
    }

    fun deleteReceipt(context: Context, fileName: String?) {
        resolveFile(context, fileName)?.delete()
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = max(width, height)
        while ((largest / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }
}
