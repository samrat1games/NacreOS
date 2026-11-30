package com.fahadali.oneos.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NarceUnlockTest {
    private val good = NarceUnlock.Inputs(
        ipswPath = "/sdcard/Download/iPhone18,2_18.7.2_22H124_Restore.ipsw",
        sepKey = "A1B2C3D4E5F6",
        sepPasswordPath = "/sdcard/Download/restore.sep",
    )

    @Test fun ipswAndSepMakeItReady() {
        assertTrue(good.ready)
        assertNull(good.problem())
        assertEquals("IPSW and SEP: ready", good.summary())
        assertTrue(good.missing().isEmpty())
    }

    @Test fun theIpswIsTheOnlyRequiredPart() {
        val onlyIpsw = NarceUnlock.Inputs(ipswPath = "/sdcard/Download/iPhone18,2.ipsw")
        assertTrue(onlyIpsw.ready)
        assertEquals("IPSW ready · SEP optional", onlyIpsw.summary())
        assertEquals(emptyList<NarceUnlock.Part>(), onlyIpsw.missing())

        val empty = NarceUnlock.Inputs()
        assertFalse(empty.ready)
        assertEquals(listOf(NarceUnlock.Part.IPSW), empty.missing())
        assertEquals("Choose an iPhone18,2 IPSW.", empty.summary())
        assertEquals("Choose an iPhone18,2 IPSW.", empty.problem())
    }

    @Test fun sepKeyAndFileAreIndependentAndOptional() {
        assertTrue(good.copy(sepKey = null, sepPasswordPath = null).ready)
        assertTrue(good.copy(sepKey = null).ready)
        assertEquals("IPSW ready · SEP password set (key optional)", good.copy(sepKey = null).summary())
        assertTrue(good.copy(sepPasswordPath = null).ready)
        assertEquals("IPSW ready · SEP key set (password optional)", good.copy(sepPasswordPath = null).summary())
    }

    @Test fun aBadIpswOrSepStopsIt() {
        assertFalse(good.copy(ipswPath = null).ready)
        assertFalse(good.copy(ipswPath = "  ").ready)
        assertFalse(good.copy(ipswPath = "/sdcard/Download/iOS.zip").ready)
        assertTrue(good.copy(ipswPath = "/sdcard/Download/iOS.IPSW").ready)
        assertFalse(good.copy(sepKey = "short").ready)
        assertFalse(good.copy(sepPasswordPath = "/sdcard/Download/restore.txt").ready)
    }

    @Test fun theSuffixesAreChecked() {
        assertTrue(good.copy(sepPasswordPath = "/sdcard/Download/restore.SEP").ready)
        assertTrue(good.copy(sepPasswordPath = "/sdcard/Download/restore.sepkey").ready)
        assertTrue(good.copy(sepPasswordPath = "/sdcard/Download/restore.sap").ready)
        assertTrue(NarceUnlock.isSepFile("restore.sep"))
        assertTrue(NarceUnlock.isSepFile("restore.sepkey"))
        assertTrue(NarceUnlock.isSepFile("restore.sap"))
        assertFalse(NarceUnlock.isSepFile("restore.zip"))
    }

    @Test fun theKeyIsTrimmedAndKeptPlain() {
        assertEquals("A1B2C3D4", NarceUnlock.normaliseKey("  A1B2C3D4  "))
        assertNull(NarceUnlock.normaliseKey("   "))
        assertNull(NarceUnlock.normaliseKey(null))
        assertNull(NarceUnlock.keyProblem(null))
        assertNull(NarceUnlock.keyProblem(""))
        assertEquals("The SEP key is too short (at least 8 characters).", NarceUnlock.keyProblem("short"))
        assertEquals("The SEP key cannot contain spaces.", NarceUnlock.keyProblem("A1 B2 C3 D4"))
        assertNull(NarceUnlock.keyProblem("A1B2C3D4"))
        assertNull(NarceUnlock.keyProblem("  A1B2C3D4  "))
    }

    @Test fun theMaskedKeyNeverShowsTheWholeSecret() {
        assertEquals("A1B2…E5F6", NarceUnlock.maskedKey("A1B2C3D4E5F6"))
        assertEquals("set (8 characters)", NarceUnlock.maskedKey("A1B2C3D4"))
        assertNull(NarceUnlock.maskedKey(null))
    }
}
