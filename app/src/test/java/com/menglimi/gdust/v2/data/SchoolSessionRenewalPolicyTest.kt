package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolSessionRenewalPolicyTest {
    @Test fun publishedSchoolEntriesAreAllowed() {
        assertTrue(SchoolSessionRenewalPolicy.allows(SchoolLoginWeb.portalLoginUrl))
        assertTrue(SchoolSessionRenewalPolicy.allows(ChxSso.teachingWebUrl))
        assertTrue(SchoolSessionRenewalPolicy.allows(ChxSso.campusTeachingWebUrl))
        assertTrue(SchoolSessionRenewalPolicy.allows(ChxSso.TEACHING_VPN_LOGIN))
        assertTrue(SchoolSessionRenewalPolicy.allows(SchoolLoginWeb.PORTAL_CALLBACK))
    }

    @Test fun onlyKnownTeachingBusinessOriginsCanReceiveNavigation() {
        assertTrue(SchoolSessionRenewalPolicy.allows("http://172.16.254.1/xtgl/index_initMenu.html"))
        assertTrue(SchoolSessionRenewalPolicy.allows(PUBLIC_TEACHING_ENDPOINT))
        assertTrue(SchoolSessionRenewalPolicy.allows(VPN_TEACHING_ENDPOINT))
        assertFalse(SchoolSessionRenewalPolicy.allows("http://172.16.1.232/index"))
        assertFalse(SchoolSessionRenewalPolicy.allows("https://example.com/?service=https://portal.gdust.edu.cn"))
        assertFalse(SchoolSessionRenewalPolicy.allows("https://cas.gdust.edu.cn.example.com/cas/"))
        assertFalse(SchoolSessionRenewalPolicy.allows("https://portal.gdust.edu.cn:444/"))
        assertFalse(SchoolSessionRenewalPolicy.allows("http://portal.gdust.edu.cn/"))
        assertFalse(SchoolSessionRenewalPolicy.allows("https://" + "synthetic@" + "cas.gdust.edu.cn/cas/"))
    }

    @Test fun sessionMaintenanceDoesNotPermitLogoutOrLocalFiles() {
        assertFalse(SchoolSessionRenewalPolicy.allows(ChxSso.LOGOUT_URL))
        assertFalse(SchoolSessionRenewalPolicy.allows("https://cas.gdust.edu.cn/lyuapServer/logout"))
        assertFalse(SchoolSessionRenewalPolicy.allows("javascript:alert(1)"))
        assertFalse(SchoolSessionRenewalPolicy.allows("file:///data/local/tmp/page.html"))
        assertFalse(SchoolSessionRenewalPolicy.allows("dingtalk://auth"))
    }

    @Test fun chaoxingRenewalAllowsOnlyTheSchoolCallbackAndExactHome() {
        assertTrue(SchoolSessionRenewalPolicy.allows(ChxSso.fyssoUrl))
        assertTrue(SchoolSessionRenewalPolicy.allows("http://gdkjxy.fysso.chaoxing.com/sso/gdkjxy"))
        assertTrue(SchoolSessionRenewalPolicy.allows(ChxSso.HOME))
        assertTrue(SchoolSessionRenewalPolicy.isChxHome(ChxSso.HOME + "?from=school"))
        listOf(
            "https://gdkjxy.fysso.chaoxing.com/sso/gdkjxy",
            "http://gdkjxy.fysso.chaoxing.com:81/sso/gdkjxy",
            "http://gdkjxy.fysso.chaoxing.com/sso/gdkjxy/extra",
            "http://gdkjxy.fysso.chaoxing.com.example.com/sso/gdkjxy",
            "http://" + "synthetic@" + "gdkjxy.fysso.chaoxing.com/sso/gdkjxy",
            "https://mooc2-ans.chaoxing.com:444/mooc2-ans/visit/interaction",
            "http://mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction",
            "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction/extra",
            "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/%69nteraction",
            "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/work",
            "https://mooc2-ans.chaoxing.com.example.com/mooc2-ans/visit/interaction",
            "https://" + "synthetic@" + "mooc2-ans.chaoxing.com/mooc2-ans/visit/interaction",
            "https://passport2.chaoxing.com/login",
        ).forEach { value ->
            assertFalse(value, SchoolSessionRenewalPolicy.allows(value))
            assertFalse(value, SchoolSessionRenewalPolicy.isChxHome(value))
        }
    }

    @Test fun renewalUsesTheBoundTeachingEntryNotAnArbitraryStoredUrl() {
        assertEquals(ChxSso.campusTeachingWebUrl,
            SchoolSessionRenewalPolicy.teachingEntry("http://172.16.254.1/xtgl/index_initMenu.html"))
        assertEquals(ChxSso.TEACHING_VPN_LOGIN,
            SchoolSessionRenewalPolicy.teachingEntry(VPN_TEACHING_ENDPOINT))
        assertEquals(ChxSso.teachingWebUrl,
            SchoolSessionRenewalPolicy.teachingEntry("https://example.com/xtgl/index_initMenu.html"))
    }
}
