package com.pitaka.app.data.media

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReceiptStorageManagerTest {

    private lateinit var context: Application
    private lateinit var receiptsDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        receiptsDir = File(context.filesDir, "receipts")
        receiptsDir.deleteRecursively()
        receiptsDir.mkdirs()
    }

    @After
    fun tearDown() {
        receiptsDir.deleteRecursively()
    }

    @Test
    fun resolveFile_acceptsValidFileNameAndRejectsPathTraversalOrInvalidNames() {
        val validFile = File(receiptsDir, "receipt_123-abc.webp").apply { writeText("webp-bytes") }
        val outsideFile = File(context.filesDir, "secret.txt").apply { writeText("do-not-touch") }
        try {
            val resolved = ReceiptStorageManager.resolveFile(context, "receipt_123-abc.webp")
            assertNotNull(resolved)
            assertEquals(validFile.canonicalPath, resolved!!.canonicalPath)

            // Reject dot segments, slashes, backslashes, whitespace, and control chars
            assertNull(ReceiptStorageManager.resolveFile(context, "."))
            assertNull(ReceiptStorageManager.resolveFile(context, ".."))
            assertNull(ReceiptStorageManager.resolveFile(context, "../secret.txt"))
            assertNull(ReceiptStorageManager.resolveFile(context, "..\\secret.txt"))
            assertNull(ReceiptStorageManager.resolveFile(context, "sub/receipt_123-abc.webp"))
            assertNull(ReceiptStorageManager.resolveFile(context, "bad name.webp"))
            assertNull(ReceiptStorageManager.resolveFile(context, "bad\u0000name.webp"))
            assertNull(ReceiptStorageManager.resolveFile(context, ""))
            assertNull(ReceiptStorageManager.resolveFile(context, null))

            // deleteReceipt must never delete parent dirs or outside files
            ReceiptStorageManager.deleteReceipt(context, "..")
            ReceiptStorageManager.deleteReceipt(context, ".")
            ReceiptStorageManager.deleteReceipt(context, "../secret.txt")
            assertTrue(receiptsDir.exists())
            assertTrue(outsideFile.exists())

            ReceiptStorageManager.deleteReceipt(context, "receipt_123-abc.webp")
            assertFalse(validFile.exists())
        } finally {
            outsideFile.delete()
        }
    }

    @Test
    fun pruneOrphanedReceipts_deletesOnlyUnreferencedFilesAndHandlesMissingDirectory() {
        val keptA = File(receiptsDir, "kept_a.webp").apply { writeText("a") }
        val keptB = File(receiptsDir, "kept_b.webp").apply { writeText("b") }
        val orphan1 = File(receiptsDir, "orphan_1.webp").apply { writeText("o1") }
        val orphan2 = File(receiptsDir, "orphan_2.webp").apply { writeText("o2") }

        val deletedCount = ReceiptStorageManager.pruneOrphanedReceipts(
            context = context,
            referencedFileNames = setOf("kept_a.webp", "kept_b.webp", "missing.webp"),
        )

        assertEquals(2, deletedCount)
        assertTrue(keptA.exists())
        assertTrue(keptB.exists())
        assertFalse(orphan1.exists())
        assertFalse(orphan2.exists())

        // Missing receipts directory returns 0 safely
        receiptsDir.deleteRecursively()
        assertEquals(0, ReceiptStorageManager.pruneOrphanedReceipts(context, emptySet()))
    }
}
