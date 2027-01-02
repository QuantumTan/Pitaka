package com.pitaka.app.data.media

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChallengeProofStorageManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun importBitmap_compressesWithinLimitAndRoundTripsBase64WithShaVerification() {
        val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(30, 82, 232))

        val imported = ChallengeProofStorageManager.importFromBitmap(context, bmp, targetId = "slip_test_1")
        bmp.recycle()

        assertNotNull(imported)
        assertTrue(imported!!.byteSize in 1..ChallengeProofStorageManager.MAX_PROOF_BYTES)
        assertEquals(64, imported.sha256Hex.length)

        val resolved = ChallengeProofStorageManager.resolveFile(context, imported.fileName)
        assertNotNull(resolved)
        assertTrue(resolved!!.exists())

        val b64 = ChallengeProofStorageManager.encodeFileToBase64(context, imported.fileName)
        assertNotNull(b64)
        assertTrue(b64!!.length <= ChallengeProofStorageManager.MAX_PROOF_BASE64_CHARS)

        // Tampered SHA must be rejected
        val rejected = ChallengeProofStorageManager.writeBase64ToFile(
            context = context,
            targetId = "slip_bad_sha",
            base64Data = b64,
            expectedSha256 = "0".repeat(64),
        )
        assertNull(rejected)

        // Valid SHA writes file cleanly
        val restored = ChallengeProofStorageManager.writeBase64ToFile(
            context = context,
            targetId = "slip_restored",
            base64Data = b64,
            expectedSha256 = imported.sha256Hex,
        )
        assertNotNull(restored)
        assertNotNull(ChallengeProofStorageManager.resolveFile(context, restored))

        // Path traversal rejected
        assertNull(ChallengeProofStorageManager.resolveFile(context, "../secret.webp"))
        assertNull(ChallengeProofStorageManager.resolveFile(context, ".."))

        // Cleanup
        ChallengeProofStorageManager.deleteProof(context, imported.fileName)
        ChallengeProofStorageManager.deleteProof(context, restored)
        assertNull(ChallengeProofStorageManager.resolveFile(context, imported.fileName))
    }

    @Test
    fun importFromFile_decodesCapturedCameraFileAndProducesValidWebp() {
        val tempFile = java.io.File(context.cacheDir, "test_camera_capture.jpg")
        val bmp = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(21, 128, 61))
        java.io.FileOutputStream(tempFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        bmp.recycle()

        val imported = ChallengeProofStorageManager.importFromFile(context, tempFile, targetId = "cam_1")
        tempFile.delete()

        assertNotNull(imported)
        assertTrue(imported!!.byteSize in 1..ChallengeProofStorageManager.MAX_PROOF_BYTES)
        assertEquals(64, imported.sha256Hex.length)
        ChallengeProofStorageManager.deleteProof(context, imported.fileName)
    }
}
