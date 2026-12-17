package com.pitaka.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateModelsTest {

    @Test
    fun parsesStandardAndPrefixedSemanticVersions() {
        assertEquals(AppVersion(0, 2, 0), AppVersion.parse("v0.2.0"))
        assertEquals(AppVersion(1, 10, 3), AppVersion.parse("1.10.3"))
        assertEquals(AppVersion(2, 4, 0), AppVersion.parse("V2.4"))
        assertEquals(AppVersion(1, 2, 3, preRelease = "beta.1"), AppVersion.parse("v1.2.3-beta.1"))
        assertEquals(AppVersion(3, 0, 1), AppVersion.parse(" 3.0.1+42 "))
    }

    @Test
    fun rejectsInvalidVersionStrings() {
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("   "))
        assertNull(AppVersion.parse("release-latest"))
        assertNull(AppVersion.parse("v1"))
        assertNull(AppVersion.parse("v-1.0.0"))
    }

    @Test
    fun comparesVersionsNumericallyNotLexicographically() {
        val v020 = AppVersion.parse("0.2.0")!!
        val v0100 = AppVersion.parse("0.10.0")!!
        val v100 = AppVersion.parse("1.0.0")!!

        assertTrue(v0100 > v020)
        assertTrue(v100 > v0100)
        assertEquals(0, AppVersion.parse("v0.2.0")!!.compareTo(v020))

        val preRelease = AppVersion.parse("1.0.0-rc.1")!!
        assertTrue(v100 > preRelease)
        assertTrue(preRelease < v100)
    }

    @Test
    fun formatsApkByteSizesForDisplay() {
        assertEquals("", formatUpdateByteSize(0L))
        assertEquals("", formatUpdateByteSize(-10L))
        assertEquals("500 KB", formatUpdateByteSize(512_000L))
        assertEquals("12.0 MB", formatUpdateByteSize(12L * 1024L * 1024L))
        assertEquals("12.4 MB", formatUpdateByteSize(13_002_342L))
    }
}
