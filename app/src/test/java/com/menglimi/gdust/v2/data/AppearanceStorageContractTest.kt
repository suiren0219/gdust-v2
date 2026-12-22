package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceStorageContractTest {
    @Test
    fun normalizesPersistedAppearanceKeysAndPreservesDefaults() {
        assertEquals("SYSTEM", AppearanceStorageContract.themeMode("system"))
        assertEquals("DARK", AppearanceStorageContract.themeMode("dark"))
        assertEquals("SYSTEM", AppearanceStorageContract.themeMode("unknown"))
        assertEquals("SOFT", AppearanceStorageContract.materialStyle("soft"))
        assertEquals("PAPER_FLAT", AppearanceStorageContract.materialStyle("paper_flat"))
        assertEquals("SOFT", AppearanceStorageContract.materialStyle(null))
        assertEquals("STRONG", AppearanceStorageContract.cardRefraction("strong"))
        assertEquals("DEFAULT", AppearanceStorageContract.cardRefraction("unknown"))
        assertEquals("SOLID", AppearanceStorageContract.cardTextColor("solid"))
        assertEquals("COLORFUL", AppearanceStorageContract.cardTextColor("unknown"))
    }
}
