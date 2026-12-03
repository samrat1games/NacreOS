package com.fahadali.oneos.core.model

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class OneiosChoicesTest {
    @Test fun ipadTurnsOffTheIslandAndStageManagerNeedsIpad() {
        var f = OneiosChoices.toggle(emptySet(), "dynamic-island", true)
        f = OneiosChoices.toggle(f, "ipad", true)
        assertEquals(setOf("ipad"), f)
        f = OneiosChoices.toggle(f, "stage-manager", true)
        assertEquals(setOf("ipad", "stage-manager"), f)
        f = OneiosChoices.toggle(f, "ipad", false)
        assertTrue(f.isEmpty())
        // stage manager on its own brings iPad mode along
        assertEquals(setOf("ipad", "stage-manager"), OneiosChoices.toggle(emptySet(), "stage-manager", true))
    }

    @Test fun sileoAndZebraExcludeEachOtherAndTwoAtMost() {
        var s = OneiosChoices.toggleStore(emptySet(), "trollstore", true)
        s = OneiosChoices.toggleStore(s, "sileo", true)
        assertEquals(setOf("trollstore", "sileo"), s)
        s = OneiosChoices.toggleStore(s, "zebra", true)
        assertEquals(setOf("trollstore", "zebra"), s)
        // without TrollStore: Sileo, then Zebra replaces it, then TrollStore fits beside Zebra
        s = OneiosChoices.toggleStore(OneiosChoices.toggleStore(emptySet(), "sileo", true), "zebra", true)
        assertEquals(setOf("zebra"), s)
        assertEquals(setOf("zebra", "trollstore"), OneiosChoices.toggleStore(s, "trollstore", true))
    }

    @Test fun tweakArgsAreInAFixedOrderAndValid() {
        val sel = OneiosChoices.Selection(setOf("always-on-display", "ipad"), setOf("zebra", "trollstore"))
        assertEquals(listOf("--feature", "ipad", "--feature", "always-on-display", "--store", "trollstore", "--store", "zebra"), sel.tweakArgs())
        assertTrue(OneiosChoices.valid(sel))
        assertFalse(OneiosChoices.valid(OneiosChoices.Selection(setOf("ipad", "dynamic-island"))))
        assertFalse(OneiosChoices.valid(OneiosChoices.Selection(setOf("stage-manager"))))
        assertFalse(OneiosChoices.valid(OneiosChoices.Selection(stores = setOf("sileo", "zebra"))))
        assertTrue(OneiosChoices.Selection().tweakArgs().isEmpty())
    }

    @Test fun selectedSileoFileIsPassedAsAnArgument() {
        val selection = OneiosChoices.Selection(features = setOf("ipad"))
        assertEquals(listOf("--feature", "ipad", "--sileo-deb", "/sdcard/Download/Sileo file.deb"),
            selection.tweakArgs("/sdcard/Download/Sileo file.deb"))
        assertEquals(listOf("--feature", "ipad"), selection.tweakArgs())
    }

    @Test fun sileoIsDefaultButExplicitOtherManagerIsRespected() {
        assertEquals(setOf("sileo"), OneiosChoices.storesForManager(emptySet(), null))
        assertEquals(setOf("zebra"), OneiosChoices.storesForManager(setOf("zebra"), null))
        assertEquals(emptySet<String>(), OneiosChoices.storesForManager(emptySet(), NarceManager.Item.FILZA))
        assertEquals(setOf("sileo", "trollstore"), OneiosChoices.storesForManager(setOf("zebra", "trollstore"), NarceManager.Item.SILEO))
    }

    @Test fun ipswPathOfSharedStorageOnly() {
        assertEquals("/sdcard/Download/a b.ipsw", OneiosChoices.pathOf("content://com.android.externalstorage.documents/document/primary%3ADownload%2Fa%20b.ipsw"))
        assertEquals("/sdcard/Download/x.ipsw", OneiosChoices.pathOf("content://com.android.externalstorage.documents/document/primary:Download/x.ipsw"))
        org.junit.Assert.assertNull(OneiosChoices.pathOf("content://com.android.providers.downloads.documents/document/12"))
        org.junit.Assert.assertNull(OneiosChoices.pathOf("content://com.android.externalstorage.documents/document/primary:../x"))
    }
}
