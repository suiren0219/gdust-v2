package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeachingEntryPolicyTest {
    @Test
    fun everyFailureKeepsTheCurrentEntryUntilManualSwitch() {
        for (failure in TeachingEntryFailure.entries) {
            val policy = TeachingEntryPolicy()
            assertEquals(TeachingEntry.CAMPUS, policy.firstAutomaticAttempt())
            assertNull(policy.automaticFallbackAfterFailure(TeachingEntry.CAMPUS, failure))
            assertEquals(TeachingEntry.CAMPUS, policy.current)
            assertEquals(listOf("CAMPUS"), policy.snapshot())
            assertEquals(TeachingEntry.PUBLIC, policy.manualSwitch())
            assertNull(policy.automaticFallbackAfterFailure(TeachingEntry.PUBLIC, failure))
            assertEquals(TeachingEntry.PUBLIC, policy.current)
        }
    }

    @Test
    fun authenticationRequiredNeverSwitchesEntryAutomatically() {
        val policy = TeachingEntryPolicy()
        assertEquals(TeachingEntry.CAMPUS, policy.firstAutomaticAttempt())

        assertNull(
            policy.automaticFallbackAfterFailure(
                TeachingEntry.CAMPUS,
                TeachingEntryFailure.AUTHENTICATION_REQUIRED,
            ),
        )
        assertFalse(policy.wasAutomaticallyAttempted(TeachingEntry.PUBLIC))
    }

    @Test
    fun manualSwitchIsBidirectionalAndDoesNotConsumeAutomaticBudget() {
        val policy = TeachingEntryPolicy()

        assertEquals(TeachingEntry.PUBLIC, policy.manualSwitch())
        assertEquals(TeachingEntry.CAMPUS, policy.manualSwitch())
        assertFalse(policy.wasAutomaticallyAttempted(TeachingEntry.CAMPUS))
        assertFalse(policy.wasAutomaticallyAttempted(TeachingEntry.PUBLIC))
    }

    @Test
    fun rotationRestoresIndependentAttemptSetWithoutTicketsOrUrls() {
        val previous = TeachingEntryPolicy()
        previous.firstAutomaticAttempt()
        previous.automaticFallbackAfterFailure(TeachingEntry.CAMPUS, TeachingEntryFailure.LOAD)

        val restored = TeachingEntryPolicy(previous.snapshot(), current = TeachingEntry.PUBLIC)
        assertEquals(listOf("CAMPUS"), restored.snapshot())
        assertEquals(TeachingEntry.PUBLIC, restored.current)
        assertNull(restored.firstAutomaticAttempt())
        assertNull(
            restored.automaticFallbackAfterFailure(
                TeachingEntry.PUBLIC,
                TeachingEntryFailure.HEALTH_CHECK,
            ),
        )
    }

    @Test
    fun wrongEntryOrAuthenticationFailureCannotSpendTheOtherEntry() {
        val policy = TeachingEntryPolicy()
        assertEquals(TeachingEntry.CAMPUS, policy.firstAutomaticAttempt())

        assertNull(
            policy.automaticFallbackAfterFailure(
                TeachingEntry.PUBLIC,
                TeachingEntryFailure.LOAD,
            ),
        )
        assertEquals(listOf("CAMPUS"), policy.snapshot())
    }
}
