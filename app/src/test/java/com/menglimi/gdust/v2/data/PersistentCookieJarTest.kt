package com.menglimi.gdust.v2.data

import android.content.SharedPreferences
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersistentCookieJarTest {

    private class MemoryPrefs : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (map[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false
            override fun putString(key: String, value: String?) = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values?.toSet() }
            override fun putInt(key: String, value: Int) = apply { pending[key] = value }
            override fun putLong(key: String, value: Long) = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
            override fun remove(key: String) = apply { pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean {
                if (clearAll) map.clear()
                pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
                return true
            }
            override fun apply() { commit() }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    @Test fun hostOnlyCookieDoesNotLeakToSubdomainsAfterReload() {
        val secure = MemoryPrefs()
        var now = 1_000_000L
        val jar1 = PersistentCookieJar(securePrefsProvider = { secure }, nowMillis = { now })
        val hostOnly = Cookie.Builder()
            .name("JSESSIONID").value("abc").hostOnlyDomain("gdust.edu.cn").path("/")
            .expiresAt(now + 60_000L).httpOnly().build()
        jar1.saveFromResponse("https://gdust.edu.cn/login".toHttpUrl(), listOf(hostOnly))

        val jar2 = PersistentCookieJar(securePrefsProvider = { secure }, nowMillis = { now })
        val rootMatches = jar2.loadForRequest("https://gdust.edu.cn/home".toHttpUrl())
        val subMatches = jar2.loadForRequest("https://gkjx.gdust.edu.cn/home".toHttpUrl())
        assertEquals(listOf("JSESSIONID"), rootMatches.map { it.name })
        assertTrue(rootMatches.single().hostOnly)
        assertTrue(subMatches.isEmpty())
        assertTrue(jar2.hasSessionFor("gdust.edu.cn"))
        assertFalse(jar2.hasSessionFor("gkjx.gdust.edu.cn"))
    }

    @Test fun loadForRequestIncludesBothHostCookieAndParentDomainCookie() {
        val secure = MemoryPrefs()
        val now = 1_000_000L
        val jar = PersistentCookieJar(securePrefsProvider = { secure }, nowMillis = { now })
        val parent = Cookie.Builder()
            .name("CASTGC").value("parent-tgc").domain("gdust.edu.cn").path("/")
            .expiresAt(now + 60_000L).build()
        val host = Cookie.Builder()
            .name("JSESSIONID").value("sub-sid").hostOnlyDomain("gkjx.gdust.edu.cn").path("/")
            .expiresAt(now + 60_000L).build()
        jar.saveFromResponse("https://cas.gdust.edu.cn/login".toHttpUrl(), listOf(parent))
        jar.saveFromResponse("https://gkjx.gdust.edu.cn/index".toHttpUrl(), listOf(host))

        val loaded = jar.loadForRequest("https://gkjx.gdust.edu.cn/kbcx".toHttpUrl()).map { it.name }.toSet()
        assertEquals(setOf("CASTGC", "JSESSIONID"), loaded)
    }

    @Test fun migratesLegacyPlaintextPrefsToEncryptedAndDeletesLegacyEntry() {
        val legacy = MemoryPrefs()
        val secure = MemoryPrefs()
        val now = 1_000_000L
        val legacyJar = PersistentCookieJar(securePrefsProvider = { legacy }, nowMillis = { now })
        val cookie = Cookie.Builder()
            .name("SID").value("v1").hostOnlyDomain("gkjx.gdust.edu.cn").path("/")
            .expiresAt(now + 60_000L).build()
        legacyJar.saveFromResponse("https://gkjx.gdust.edu.cn/".toHttpUrl(), listOf(cookie))
        assertTrue(legacy.contains("jar"))

        val migrated = PersistentCookieJar(
            securePrefsProvider = { secure },
            legacyPrefsProvider = { legacy },
            nowMillis = { now },
        )
        assertEquals(listOf("SID"), migrated.loadForRequest("https://gkjx.gdust.edu.cn/".toHttpUrl()).map { it.name })
        assertTrue(secure.contains("jar"))
        assertNull(legacy.getString("jar", null))
    }

    @Test fun expiredCookieRemovesPreviousEntry() {
        val secure = MemoryPrefs()
        val now = 1_000_000L
        val jar = PersistentCookieJar(securePrefsProvider = { secure }, nowMillis = { now })
        val active = Cookie.Builder()
            .name("JSESSIONID").value("live").hostOnlyDomain("gkjx.gdust.edu.cn").path("/")
            .expiresAt(now + 60_000L).build()
        val expired = Cookie.Builder()
            .name("JSESSIONID").value("").hostOnlyDomain("gkjx.gdust.edu.cn").path("/")
            .expiresAt(now - 1_000L).build()
        jar.saveFromResponse("https://gkjx.gdust.edu.cn/".toHttpUrl(), listOf(active))
        assertTrue(jar.hasSessionFor("gkjx.gdust.edu.cn"))
        jar.saveFromResponse("https://gkjx.gdust.edu.cn/logout".toHttpUrl(), listOf(expired))
        assertFalse(jar.hasSessionFor("gkjx.gdust.edu.cn"))
        assertTrue(jar.loadForRequest("https://gkjx.gdust.edu.cn/".toHttpUrl()).isEmpty())
    }
}
