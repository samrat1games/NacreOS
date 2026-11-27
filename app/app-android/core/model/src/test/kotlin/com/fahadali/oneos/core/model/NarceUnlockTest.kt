package com.fahadali.oneos.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NarceUnlockTest {
    private val good = NarceUnlock.Inputs(
        ipswPath = "/sdcard/Download/iPhone18,2_27.0.1_24A446_Restore.ipsw",
        sapKey = "A1B2C3D4E5F6",
        sapPasswordPath = "/sdcard/Download/restore.sap",
    )

    @Test fun allThreeMakeItReady() {
        assertTrue(good.ready)
        assertNull(good.problem())
        assertEquals("IPSW, SAP key and SAP password file: ready", good.summary())
        assertTrue(good.missing().isEmpty())
    }

    @Test fun nothingSetSaysWhatIsMissing() {
        val empty = NarceUnlock.Inputs()
        assertFalse(empty.ready)
        assertEquals(listOf(NarceUnlock.Part.IPSW, NarceUnlock.Part.SAP_KEY, NarceUnlock.Part.SAP_PASSWORD), empty.missing())
        assertEquals("0 of 3 set · missing IPSW, SAP key, SAP password file", empty.summary())
        assertEquals("Choose Apple's iOS 27 IPSW.", empty.problem())
    }

    @Test fun eachOneIsRequired() {
        assertFalse(good.copy(ipswPath = null).ready)
        assertFalse(good.copy(ipswPath = "  ").ready)
        assertFalse(good.copy(sapKey = null).ready)
        assertFalse(good.copy(sapKey = "").ready)
        assertFalse(good.copy(sapPasswordPath = null).ready)
        assertEquals(NarceUnlock.Part.SAP_PASSWORD, good.copy(sapPasswordPath = null).missing().single())
    }

    @Test fun theSuffixesAreChecked() {
        assertFalse(good.copy(ipswPath = "/sdcard/Download/iOS.zip").ready)
        assertTrue(good.copy(ipswPath = "/sdcard/Download/iOS.IPSW").ready)
        assertFalse(good.copy(sapPasswordPath = "/sdcard/Download/restore.txt").ready)
        assertTrue(good.copy(sapPasswordPath = "/sdcard/Download/restore.SAP").ready)
        assertTrue(good.copy(sapPasswordPath = "/sdcard/Download/restore.sapkey").ready)
        assertTrue(NarceUnlock.isSapFile("restore.sap"))
        assertTrue(NarceUnlock.isSapFile("restore.sapkey"))
        assertFalse(NarceUnlock.isSapFile("restore.zip"))
    }

    @Test fun theKeyIsTrimmedAndKeptPlain() {
        assertEquals("A1B2C3D4", NarceUnlock.normaliseKey("  A1B2C3D4  "))
        assertNull(NarceUnlock.normaliseKey("   "))
        assertNull(NarceUnlock.normaliseKey(null))
        assertEquals("The SAP key is too short (at least 8 characters).", NarceUnlock.keyProblem("short"))
        assertEquals("The SAP key cannot contain spaces.", NarceUnlock.keyProblem("A1 B2 C3 D4"))
        assertNull(NarceUnlock.keyProblem("A1B2C3D4"))
        assertNull(NarceUnlock.keyProblem("  A1B2C3D4  "))
    }

    @Test fun theMaskedKeyNeverShowsTheWholeSecret() {
        assertEquals("A1B2…E5F6", NarceUnlock.maskedKey("A1B2C3D4E5F6"))
        assertEquals("set (8 characters)", NarceUnlock.maskedKey("A1B2C3D4"))
        assertNull(NarceUnlock.maskedKey(null))
    }
}
