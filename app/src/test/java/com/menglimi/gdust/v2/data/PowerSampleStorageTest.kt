package com.menglimi.gdust.v2.data

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class PowerSampleStorageTest {
    private val gson = Gson()

    @Test fun missingNullAndMalformedCachesDecodeAsEmpty() {
        listOf<String?>(null, "", "null", "{").forEach { json ->
            assertEquals(emptyList<Store.Sample>(), decodePowerSamples(json, gson))
        }
    }

    @Test fun nullEntriesAreSkippedAndValidSamplesAreKept() {
        assertEquals(
            listOf(Store.Sample(123L, 2.5)),
            decodePowerSamples("""[null,{"time":123,"odd":2.5}]""", gson),
        )
    }
}
