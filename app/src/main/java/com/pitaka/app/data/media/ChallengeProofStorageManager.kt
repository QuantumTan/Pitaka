package com.pitaka.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import kotlin.math.max

data class ImportedChallengeProof(
    val fileName: String,
    val sha256Hex: String,
    val byteSize: Int,
)

data class PendingCameraCapture(
    val file: File,
    val uri: Uri,
)

/**
 * Stores challenge proof photos strictly inside private app storage (`filesDir/challenge_proofs/`),
 * downscaled, EXIF-oriented, and compressed to WebP (<= 320 KB binary so Base64 stays comfortably
 * inside Firestore's 1 MiB document cap without needing Firebase Storage).
 */
object ChallengeProofStorageManager {

    private const val PROOFS_DIR = "challenge_proofs"
    private const val CAMERA_CACHE_DIR = "camera"
    const val MAX_DIMENSION_PX = 960
    const val FALLBACK_DIMENSION_PX = 720
    const val MAX_PROOF_BYTES = 320_000
    const val MAX_PROOF_BASE64_CHARS = 460_000
    private val VALID_FILE_NAME_REGEX = Regex("^[a-zA-Z0-9._-]+$")

    fun createCameraCaptureTarget(context: Context): PendingCameraCapture? = runCatching {
        val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        PendingCameraCapture(file = file, uri = uri)
    }.getOrNull()

    fun importFromUri(
        context: Context,
        uri: Uri,
        targetId: String = UUID.randomUUID().toString(),
    ): ImportedChallengeProof? = runCatching {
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
        try {
            saveCompressedBitmap(context, prepared, targetId)
        } finally {
            prepared.recycle()
        }
    }.getOrNull()

    fun importFromFile(
        context: Context,
        file: File,
        targetId: String = UUID.randomUUID().toString(),
    ): ImportedChallengeProof? = runCatching {
        if (!file.isFile || file.length() == 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val orientation: Int = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val prepared = applyOrientationAndScale(decoded, orientation, MAX_DIMENSION_PX)
        if (prepared !== decoded) {
            decoded.recycle()
        }
        try {
            saveCompressedBitmap(context, prepared, targetId)
        } finally {
            prepared.recycle()
        }
    }.getOrNull()

    fun importFromBitmap(
        context: Context,
        bitmap: Bitmap,
        targetId: String = UUID.randomUUID().toString(),
    ): ImportedChallengeProof? = runCatching {
        val scaled = applyOrientationAndScale(bitmap, ExifInterface.ORIENTATION_NORMAL, MAX_DIMENSION_PX)
        try {
            saveCompressedBitmap(context, scaled, targetId)
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }.getOrNull()

    private fun saveCompressedBitmap(
        context: Context,
        source: Bitmap,
        targetId: String,
    ): ImportedChallengeProof? {
        val bytes = compressWithinLimit(source) ?: return null
        val sha = sha256Hex(bytes)
        val safeId = targetId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { UUID.randomUUID().toString() }
        val fileName = if (safeId.endsWith(".webp")) safeId else "$safeId.webp"
        val dir = File(context.filesDir, PROOFS_DIR).apply { mkdirs() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            fos.write(bytes)
        }
        if (!outFile.exists() || outFile.length() == 0L) {
            outFile.delete()
            return null
        }
        return ImportedChallengeProof(
            fileName = fileName,
            sha256Hex = sha,
            byteSize = bytes.size,
        )
    }

    internal fun compressWithinLimit(source: Bitmap): ByteArray? {
        val qualities = intArrayOf(78, 65, 52, 40)
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

        fun tryEncode(bmp: Bitmap): ByteArray? {
            for (q in qualities) {
                val out = ByteArrayOutputStream()
                if (bmp.compress(format, q, out)) {
                    val bytes = out.toByteArray()
                    if (bytes.isNotEmpty() && bytes.size <= MAX_PROOF_BYTES) {
                        return bytes
                    }
                }
            }
            return null
        }

        tryEncode(source)?.let { return it }

        val smaller = applyOrientationAndScale(
            source,
            ExifInterface.ORIENTATION_NORMAL,
            FALLBACK_DIMENSION_PX,
        )
        return try {
            tryEncode(smaller) ?: run {
                val out = ByteArrayOutputStream()
                if (smaller.compress(format, 30, out)) {
                    val bytes = out.toByteArray()
                    bytes.takeIf { it.isNotEmpty() && it.size <= MAX_PROOF_BYTES }
                } else {
                    null
                }
            }
        } finally {
            if (smaller !== source) smaller.recycle()
        }
    }

    fun encodeFileToBase64(context: Context, fileName: String?): String? = runCatching {
        val file = resolveFile(context, fileName) ?: return null
        val bytes = file.readBytes()
        if (bytes.isEmpty() || bytes.size > MAX_PROOF_BYTES) return null
        val encoded = Base64.getEncoder().encodeToString(bytes)
        if (encoded.length > MAX_PROOF_BASE64_CHARS) null else encoded
    }.getOrNull()

    fun writeBase64ToFile(
        context: Context,
        targetId: String,
        base64Data: String,
        expectedSha256: String,
    ): String? = runCatching {
        if (base64Data.isBlank() || base64Data.length > MAX_PROOF_BASE64_CHARS) return null
        val bytes = Base64.getDecoder().decode(base64Data)
        if (bytes.isEmpty() || bytes.size > MAX_PROOF_BYTES) return null
        val actualSha = sha256Hex(bytes)
        if (!actualSha.equals(expectedSha256, ignoreCase = true)) return null
        val safeId = targetId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { UUID.randomUUID().toString() }
        val fileName = if (safeId.endsWith(".webp")) safeId else "$safeId.webp"
        val dir = File(context.filesDir, PROOFS_DIR).apply { mkdirs() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            fos.write(bytes)
        }
        if (outFile.exists() && outFile.length() > 0L) fileName else null
    }.getOrNull()

    internal fun isValidFileName(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        if (fileName == "." || fileName == "..") return false
        return VALID_FILE_NAME_REGEX.matches(fileName)
    }

    fun resolveFile(context: Context, fileName: String?): File? {
        if (!isValidFileName(fileName)) return null
        val proofsDir = File(context.filesDir, PROOFS_DIR)
        val canonicalDir = runCatching { proofsDir.canonicalFile }.getOrNull() ?: return null
        val candidate = File(proofsDir, fileName!!)
        val canonicalFile = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        val dirPrefix = canonicalDir.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        if (!canonicalFile.path.startsWith(dirPrefix)) return null
        return if (canonicalFile.isFile) canonicalFile else null
    }

    fun deleteProof(context: Context, fileName: String?) {
        resolveFile(context, fileName)?.delete()
    }

    fun pruneOrphanedProofs(
        context: Context,
        referencedFileNames: Collection<String>,
    ): Int {
        val proofsDir = File(context.filesDir, PROOFS_DIR)
        if (!proofsDir.isDirectory) return 0
        val canonicalDir = runCatching { proofsDir.canonicalFile }.getOrNull() ?: return 0
        val dirPrefix = canonicalDir.path.let { path ->
            if (path.endsWith(File.separator)) path else path + File.separator
        }
        val referenced = if (referencedFileNames is Set<String>) {
            referencedFileNames
        } else {
            referencedFileNames.toHashSet()
        }
        val files = proofsDir.listFiles() ?: return 0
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

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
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
