package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RememberedLegacyLoginTest {
    @Test fun accountIsTrimmedAndPasswordIsKeptVerbatim() {
        val credentials = decodeRememberedLegacyLogin(" 2023123456 ", " password ")

        assertEquals("2023123456", credentials?.account)
        assertEquals(" password ", credentials?.password)
    }

    @Test fun missingBlankOrPasswordlessValuesNeverCreateCredentials() {
        listOf(
            null to " password ",
            "   " to "password",
            "2023123456" to null,
            "2023123456" to "",
        ).forEach { (account, password) ->
            assertNull(decodeRememberedLegacyLogin(account, password))
        }
    }
}