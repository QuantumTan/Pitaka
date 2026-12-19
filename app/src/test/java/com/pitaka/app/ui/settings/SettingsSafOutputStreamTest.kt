package com.pitaka.app.ui.settings

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileNotFoundException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SettingsSafOutputStreamTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun openTruncatedOutputStream_passesWtModeAndTruncatesExistingLongerFile() {
        val backingFile = tempFolder.newFile("backup.json")
        backingFile.writeText("""{"schemaVersion":1,"data":{"long":"${"x".repeat(200)}"}}""")

        val provider = registerProvider("com.pitaka.test.saf.truncate", backingFile)
        val uri = Uri.parse("content://com.pitaka.test.saf.truncate/backup.json")
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver

        val shorterJson = """{"schemaVersion":1,"ok":true}"""
        openTruncatedOutputStream(resolver, uri)?.use { stream ->
            stream.write(shorterJson.toByteArray(Charsets.UTF_8))
        }

        assertEquals(listOf("wt"), provider.recordedModes)
        assertEquals(shorterJson, backingFile.readText(Charsets.UTF_8))
    }

    @Test
    fun openTruncatedOutputStream_fallsBackToDefaultWhenWtThrowsIllegalArgumentException() {
        val backingFile = tempFolder.newFile("fallback_iae.json")
        val provider = registerProvider(
            authority = "com.pitaka.test.saf.iae",
            backingFile = backingFile,
            onWtMode = { throw IllegalArgumentException("Unsupported mode: wt") },
        )
        val uri = Uri.parse("content://com.pitaka.test.saf.iae/fallback_iae.json")
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver

        val stream = openTruncatedOutputStream(resolver, uri)
        assertNotNull(stream)
        stream?.use { it.write("hello".toByteArray(Charsets.UTF_8)) }

        assertEquals(listOf("wt", "w"), provider.recordedModes)
        assertEquals("hello", backingFile.readText(Charsets.UTF_8))
    }

    @Test
    fun openTruncatedOutputStream_fallsBackToDefaultWhenWtThrowsFileNotFoundException() {
        val backingFile = tempFolder.newFile("fallback_fnf.json")
        val provider = registerProvider(
            authority = "com.pitaka.test.saf.fnf",
            backingFile = backingFile,
            onWtMode = { throw FileNotFoundException("Provider rejected wt") },
        )
        val uri = Uri.parse("content://com.pitaka.test.saf.fnf/fallback_fnf.json")
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver

        val stream = openTruncatedOutputStream(resolver, uri)
        assertNotNull(stream)
        stream?.use { it.write("csv,row".toByteArray(Charsets.UTF_8)) }

        assertEquals(listOf("wt", "w"), provider.recordedModes)
        assertEquals("csv,row", backingFile.readText(Charsets.UTF_8))
    }

    @Test
    fun openTruncatedOutputStream_doesNotFallbackOnSecurityException() {
        val backingFile = tempFolder.newFile("security_error.json")
        val provider = registerProvider(
            authority = "com.pitaka.test.saf.security",
            backingFile = backingFile,
            onWtMode = { throw SecurityException("Permission denied") },
        )
        val uri = Uri.parse("content://com.pitaka.test.saf.security/security_error.json")
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver

        assertThrows(SecurityException::class.java) {
            openTruncatedOutputStream(resolver, uri)
        }
        assertEquals(listOf("wt"), provider.recordedModes)
    }

    private fun registerProvider(
        authority: String,
        backingFile: File,
        onWtMode: (() -> Nothing)? = null,
    ): RecordingFileContentProvider {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val provider = RecordingFileContentProvider(backingFile, onWtMode)
        val info = ProviderInfo().apply {
            this.authority = authority
            packageName = context.packageName
        }
        provider.attachInfo(context, info)
        ShadowContentResolver.registerProviderInternal(authority, provider)
        return provider
    }

    private class RecordingFileContentProvider(
        private val backingFile: File,
        private val onWtMode: (() -> Nothing)? = null,
    ) : ContentProvider() {
        val recordedModes = mutableListOf<String>()

        override fun onCreate(): Boolean = true

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            recordedModes.add(mode)
            if (mode == "wt" && onWtMode != null) {
                onWtMode.invoke()
            }
            return ParcelFileDescriptor.open(backingFile, ParcelFileDescriptor.parseMode(mode))
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }
}
