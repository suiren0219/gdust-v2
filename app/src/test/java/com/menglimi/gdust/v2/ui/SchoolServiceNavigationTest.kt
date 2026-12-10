package com.menglimi.gdust.v2.ui

import com.menglimi.gdust.v2.data.SchoolService
import com.menglimi.gdust.v2.data.SchoolServiceStatus
import com.menglimi.gdust.v2.data.SchoolServicesState
import com.menglimi.gdust.v2.data.ServiceAuthStatus
import com.menglimi.gdust.v2.data.ServiceProblem
import org.junit.Assert.*
import org.junit.Test

class SchoolServiceNavigationTest {
    private val verified = SchoolServiceStatus(auth = ServiceAuthStatus.VERIFIED)
    private val saved = SchoolServiceStatus(auth = ServiceAuthStatus.SAVED)

    @Test
    fun portalReconnectIsNotRedirectedToOldTeachingCookies() {
        val state = SchoolServicesState(portal = verified, teaching = saved)
        assertEquals(SchoolService.PORTAL, selectScheduleService(SchoolService.PORTAL, state, true, true))
    }

    @Test
    fun learningOnlyResultEntersAppWithoutStartingScheduleSync() {
        val result = SchoolLoginResult("request", 1L, false, false, true, null)
        assertTrue(result.anyReady)
        assertNull(result.scheduleService)
        assertNull(selectScheduleService(SchoolService.CHX, SchoolServicesState(chx = verified), false, false))
    }

    @Test
    fun verifiedPortalBeatsUnverifiedTeachingOnManualRefresh() {
        val state = SchoolServicesState(portal = verified, teaching = saved)
        assertEquals(SchoolService.PORTAL, selectScheduleService(null, state, true, true))
    }

    @Test
    fun rejectedServiceIsNotRetriedUsingItsRemainingCookies() {
        val state = SchoolServicesState(portal = verified,
            teaching = SchoolServiceStatus(auth = ServiceAuthStatus.AUTH_REQUIRED))
        assertEquals(SchoolService.PORTAL, selectScheduleService(null, state, true, true))
        assertNull(selectScheduleService(SchoolService.TEACHING, state, true, true))
    }

    @Test
    fun temporaryReadFailureDoesNotBlockRetryOfVerifiedService() {
        val state = SchoolServicesState(teaching = verified.copy(problem = ServiceProblem.READ))
        assertEquals(SchoolService.TEACHING, selectScheduleService(null, state, false, true))
    }

    @Test
    fun syncFailureBackdropDoesNotCoverLoginAndQrFlow() {
        assertFalse(shouldShowSyncFailureDialog(
            syncError = "教务需要认证",
            syncing = false,
            schoolLoginMessage = null,
            disclaimerShown = false,
            showBackgroundGuide = false,
            loginVisible = true,
        ))
        assertTrue(shouldShowSyncFailureDialog(
            syncError = "教务需要认证",
            syncing = false,
            schoolLoginMessage = null,
            disclaimerShown = false,
            showBackgroundGuide = false,
            loginVisible = false,
        ))
    }

    @Test
    fun syncFailureDialogRespectsExistingHigherPriorityStates() {
        fun visible(
            syncing: Boolean = false,
            loginMessage: String? = null,
            disclaimer: Boolean = false,
            guide: Boolean = false,
        ) = shouldShowSyncFailureDialog("读取失败", syncing, loginMessage, disclaimer, guide, loginVisible = false)

        assertFalse(visible(syncing = true))
        assertFalse(visible(loginMessage = "学校需要确认"))
        assertFalse(visible(disclaimer = true))
        assertFalse(visible(guide = true))
        assertFalse(shouldShowSyncFailureDialog(null, false, null, false, false, loginVisible = false))
    }

    @Test
    fun syncLoadingBackdropNeverCoversLoginFlow() {
        assertFalse(shouldShowSyncLoadingDialog(
            syncing = true,
            syncInBackground = false,
            showWebImport = false,
            showBackgroundGuide = false,
            schoolLoginMessage = null,
            loginVisible = true,
        ))
        assertTrue(shouldShowSyncLoadingDialog(
            syncing = true,
            syncInBackground = false,
            showWebImport = false,
            showBackgroundGuide = false,
            schoolLoginMessage = null,
            loginVisible = false,
        ))
    }

    @Test
    fun syncLoadingDialogRespectsExistingPriorityStates() {
        fun visible(
            syncInBackground: Boolean = false,
            showWebImport: Boolean = false,
            showBackgroundGuide: Boolean = false,
            loginMessage: String? = null,
        ) = shouldShowSyncLoadingDialog(
            syncing = true,
            syncInBackground = syncInBackground,
            showWebImport = showWebImport,
            showBackgroundGuide = showBackgroundGuide,
            schoolLoginMessage = loginMessage,
            loginVisible = false,
        )

        assertFalse(visible(syncInBackground = true))
        assertFalse(visible(showWebImport = true))
        assertFalse(visible(showBackgroundGuide = true))
        assertFalse(visible(loginMessage = "学校需要确认"))
    }

    @Test
    fun automaticSyncFailureNeverOpensAnAuthenticationDialog() {
        assertFalse(shouldShowSyncFailureDialog("教务需要认证", false, null,
            false, false, loginVisible = false, userInitiated = false))
        assertFalse(shouldShowSyncLoadingDialog(true, true, false,
            false, null, loginVisible = false))
        assertTrue(shouldShowSyncFailureDialog("教务需要认证", false, null,
            false, false, loginVisible = false, userInitiated = true))
    }

    @Test
    fun onlyMatchingCurrentAccountLoginResultCanBeConsumed() {
        assertTrue(acceptsSchoolLoginResult("a", "a", 3L, 3L, 3L))
        assertFalse(acceptsSchoolLoginResult("a", "old", 3L, 3L, 3L))
        assertFalse(acceptsSchoolLoginResult("a", "a", 3L, 3L, 4L))
        assertFalse(acceptsSchoolLoginResult("a", "a", 3L, 4L, 4L))
        assertFalse(acceptsSchoolLoginResult(null, null, 3L, 3L, 3L))
    }
}
