package com.pitaka.app.data.update

import com.pitaka.app.domain.model.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ApkVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeMetadataReader(
        private val installed: ApkPackageMetadata?,
        private val archive: ApkPackageMetadata?,
    ) : ApkMetadataReader {
        override fun readInstalledPackage(): ApkPackageMetadata? = installed
        override fun readArchivePackage(apkFile: File): ApkPackageMetadata? = archive
    }

    private fun createZipStubFile(name: String = "pitaka-update.apk"): File =
        tempFolder.newFile(name).apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00))
        }

    @Test
    fun rejectsMissingEmptyAndNonZipFiles() {
        val verifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(null, null),
            deviceSdkInt = 35,
        )

        val missing = verifier.verify(File(tempFolder.root, "missing.apk"))
        assertEquals(UpdateErrorKind.INSTALL_FILE_MISSING, (missing as ApkVerificationResult.Invalid).kind)

        val htmlFile = tempFolder.newFile("captive.apk").apply {
            writeText("<html>Sign in to Wi-Fi</html>")
        }
        val corrupt = verifier.verify(htmlFile)
        assertEquals(UpdateErrorKind.CORRUPT_APK, (corrupt as ApkVerificationResult.Invalid).kind)
    }

    @Test
    fun rejectsUnreadableArchivePackage() {
        val apk = createZipStubFile()
        val verifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(installed = null, archive = null),
            deviceSdkInt = 35,
        )

        val result = verifier.verify(apk)
        assertEquals(UpdateErrorKind.CORRUPT_APK, (result as ApkVerificationResult.Invalid).kind)
    }

    @Test
    fun rejectsPackageMismatchSuchAsDebugUpdatingToRelease() {
        val apk = createZipStubFile()
        val verifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app.debug",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app.debug", 3L, 26, setOf("aaaa")),
                archive = ApkPackageMetadata("com.pitaka.app", 4L, 26, setOf("bbbb")),
            ),
            deviceSdkInt = 35,
        )

        val result = verifier.verify(apk) as ApkVerificationResult.Invalid
        assertEquals(UpdateErrorKind.PACKAGE_MISMATCH, result.kind)
        assertNotNull(result.guidance)
    }

    @Test
    fun rejectsSigningCertificateMismatchWithBackupGuidance() {
        val apk = createZipStubFile()
        val verifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app", 2L, 26, setOf("58644471debugcert")),
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 26, setOf("02a6c86creleasecert")),
            ),
            deviceSdkInt = 35,
        )

        val result = verifier.verify(apk) as ApkVerificationResult.Invalid
        assertEquals(UpdateErrorKind.SIGNATURE_MISMATCH, result.kind)
        assertNotNull(result.guidance)
        assertTrue(result.guidance!!.contains("Save JSON backup"))
    }

    @Test
    fun rejectsVersionDowngradeAndUnsupportedMinSdk() {
        val apk = createZipStubFile()
        val downgradeVerifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app", 5L, 26, setOf("02a6c86c")),
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 26, setOf("02a6c86c")),
            ),
            deviceSdkInt = 35,
        )
        assertEquals(
            UpdateErrorKind.VERSION_DOWNGRADE,
            (downgradeVerifier.verify(apk) as ApkVerificationResult.Invalid).kind,
        )

        val minSdkVerifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app", 2L, 26, setOf("02a6c86c")),
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 36, setOf("02a6c86c")),
            ),
            deviceSdkInt = 34,
        )
        assertEquals(
            UpdateErrorKind.INCOMPATIBLE_DEVICE,
            (minSdkVerifier.verify(apk) as ApkVerificationResult.Invalid).kind,
        )
    }

    @Test
    fun acceptsMatchingPackageVersionAndSigningCertificate() {
        val apk = createZipStubFile()
        val verifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app", 2L, 26, setOf("02a6c86c")),
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 26, setOf("02a6c86c")),
            ),
            deviceSdkInt = 35,
        )

        assertEquals(ApkVerificationResult.Valid, verifier.verify(apk))
    }

    @Test
    fun failsClosedWhenInstalledPackageMetadataIsUnavailableOrUnsigned() {
        val apk = createZipStubFile()
        val missingInstalledVerifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = null,
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 26, setOf("02a6c86c")),
            ),
            deviceSdkInt = 35,
        )
        val missingResult = missingInstalledVerifier.verify(apk) as ApkVerificationResult.Invalid
        assertEquals(UpdateErrorKind.CORRUPT_APK, missingResult.kind)

        val unsignedInstalledVerifier = AndroidApkVerifier(
            expectedPackageName = "com.pitaka.app",
            metadataReader = FakeMetadataReader(
                installed = ApkPackageMetadata("com.pitaka.app", 2L, 26, emptySet()),
                archive = ApkPackageMetadata("com.pitaka.app", 3L, 26, setOf("02a6c86c")),
            ),
            deviceSdkInt = 35,
        )
        val unsignedResult = unsignedInstalledVerifier.verify(apk) as ApkVerificationResult.Invalid
        assertEquals(UpdateErrorKind.CORRUPT_APK, unsignedResult.kind)
    }
}
