package com.midknight.pixelnotes.features.updates

import com.midknight.pixelnotes.features.updates.domain.AppVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun tryParseAcceptsValidFormats() {
        assertEquals(AppVersion(1, 5, 0), AppVersion.tryParse("1.5.0"))
        assertEquals(AppVersion(1, 5, 0), AppVersion.tryParse("v1.5.0"))
        assertEquals(AppVersion(1, 5, 0), AppVersion.tryParse("V1.5.0"))
        assertEquals(AppVersion(2, 3, 0), AppVersion.tryParse("2.3"))
        assertEquals(AppVersion(1, 4, 2), AppVersion.tryParse("v1.4.2-beta"))
        assertEquals(AppVersion(1, 4, 2), AppVersion.tryParse("1.4.2+42"))
        assertEquals(AppVersion(1, 4, 2), AppVersion.tryParse("  v1.4.2-rc.1+build.9  "))
    }

    @Test
    fun tryParseRejectsInvalidFormats() {
        assertNull(AppVersion.tryParse(null))
        assertNull(AppVersion.tryParse(""))
        assertNull(AppVersion.tryParse("   "))
        assertNull(AppVersion.tryParse("1"))
        assertNull(AppVersion.tryParse("1.2.3.4"))
        assertNull(AppVersion.tryParse("v1.a.0"))
        assertNull(AppVersion.tryParse("release-1"))
        assertNull(AppVersion.tryParse("1..2"))
        assertNull(AppVersion.tryParse("-1.2.3"))
    }

    @Test
    fun comparisonAndDisplayWorkProperly() {
        val older = AppVersion.tryParse("v1.4.2-beta")
        val newer = AppVersion.tryParse("1.5.0")
        val patch = AppVersion.tryParse("1.5.1")
        val major = AppVersion.tryParse("2.0.0")

        assertNotNull(older)
        assertNotNull(newer)
        assertNotNull(patch)
        assertNotNull(major)

        assertEquals("v1.4.2", older!!.display)
        assertEquals("1.4.2", older.rawNumeric)

        assertTrue(newer!!.isNewerThan(older))
        assertFalse(older.isNewerThan(newer))
        assertTrue(patch!!.isNewerThan(newer))
        assertTrue(major!!.isNewerThan(patch))
        assertFalse(newer.isNewerThan(AppVersion(1, 5, 0)))
        assertEquals(0, newer.compareTo(AppVersion(1, 5, 0)))
    }
}
