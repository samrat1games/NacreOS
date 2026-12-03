package com.fahadali.oneos.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NarceManagerTest {
    @Test fun theFourPackagesTheOwnerSupplied() {
        assertEquals(
            listOf("sileo", "filza", "trollstore-helper", "newterm3"),
            NarceManager.Item.entries.map { it.id },
        )
        assertEquals(NarceManager.Item.FILZA, NarceManager.item("filza"))
        assertNull(NarceManager.item("zebra"))
    }

    @Test fun eachManagerTakesItsOwnKindOfFile() {
        assertTrue(NarceManager.accepts(NarceManager.Item.SILEO, "/sdcard/Download/org.coolstar.sileo.deb"))
        assertTrue(NarceManager.accepts(NarceManager.Item.FILZA, "/sdcard/Download/Filza.IPA"))
        assertFalse(NarceManager.accepts(NarceManager.Item.FILZA, "/sdcard/Download/Filza.deb"))
        assertFalse(NarceManager.accepts(NarceManager.Item.NEWTERM3, "/sdcard/Download/newterm.zip"))
        assertNull(NarceManager.problem(NarceManager.Item.TROLLSTORE_HELPER, "/sdcard/Download/helper.deb"))
        assertEquals(
            "Sileo needs a .deb file.",
            NarceManager.problem(NarceManager.Item.SILEO, "/sdcard/Download/sileo.ipa"),
        )
    }

    @Test fun summarySaysWhatIsMissing() {
        assertEquals(
            "Not set: Sileo, Filza, TrollStore Helper or NewTerm 3",
            NarceManager.summary(null, null, null),
        )
        assertEquals(
            "Sileo · downloaded when building the image",
            NarceManager.summary("sileo", null, null),
        )
        assertEquals(
            "Filza · Filza_4.0.ipa",
            NarceManager.summary("filza", "/sdcard/Download/Filza_4.0.ipa", "Filza_4.0.ipa"),
        )
    }
}
