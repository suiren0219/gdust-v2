package com.menglimi.gdust.v2.work

import com.menglimi.gdust.v2.data.ScheduleSyncPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSchedulePolicyTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    @Test fun earlierSharedSyncDeadlineReplacesUnchangedPowerConfiguration() {
        val scheduledAt = now + 2 * hour
        val nextAt = ScheduleSyncPolicy.nextWakeAt(scheduledAt, now + hour)!!
        assertTrue(BackgroundSchedulePolicy.shouldReplace(nextAt, scheduledAt))
    }

    @Test fun standaloneFailureRetryReplacesLaterSchoolDeadline() {
        val retryAt = ScheduleSyncPolicy.nextAt(now, 0L, now)
        assertTrue(BackgroundSchedulePolicy.shouldReplace(retryAt, now + 4 * hour))
    }

    @Test fun identicalOrLaterDeadlineKeepsExistingWork() {
        val scheduledAt = now + hour
        assertFalse(BackgroundSchedulePolicy.shouldReplace(scheduledAt, scheduledAt))
        assertFalse(BackgroundSchedulePolicy.shouldReplace(now + 2 * hour, scheduledAt))
    }

    @Test fun overdueWorkIsNotPostponedByOpeningTheApp() {
        assertFalse(BackgroundSchedulePolicy.shouldReplace(now, now - hour))
    }

    @Test fun existingInstallationWithoutDeadlineIsReplacedOnce() {
        assertTrue(BackgroundSchedulePolicy.shouldReplace(now + hour, null))
        assertFalse(BackgroundSchedulePolicy.shouldReplace(now + hour, now + hour))
    }

    @Test fun configurationChangeStillReplacesLaterDeadline() {
        assertTrue(BackgroundSchedulePolicy.shouldReplace(now + 2 * hour, now + hour, replace = true))
    }

    @Test fun continuingWorkerAppendsWithoutReplacingItsGeneration() {
        assertFalse(BackgroundSchedulePolicy.shouldReplace(now, now + hour, continuing = true))
        assertFalse(BackgroundSchedulePolicy.shouldReplace(now, null, continuing = true, replace = true))
    }
}
