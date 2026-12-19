package com.menglimi.gdust.v2.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.security.GeneralSecurityException
import java.util.Locale

/**
 * 可持久化的 Cookie 存储：登录一次后将 Cookie 加密落盘，后续后台同步直接复用。
 * 按规范化域名保存，严格保留 hostOnly 语义；过期 Cookie 自动丢弃。
 */
class PersistentCookieJar internal constructor(
    private val securePrefsProvider: () -> SharedPreferences?,
    private val legacyPrefsProvider: () -> SharedPreferences? = { null },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : CookieJar {

    constructor(context: Context) : this(
        securePrefsProvider = { openEncryptedCookiePrefs(context.applicationContext) },
        legacyPrefsProvider = { context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE) },
    )

    private val prefs: SharedPreferences? by lazy { securePrefsProvider() }
    private val gson = Gson()
    private val store = mutableMapOf<String, MutableList<Cookie>>()
    private var loaded = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val secure = prefs
        val legacy = legacyPrefsProvider()
        val encryptedRaw = secure?.getString(KEY, null)
        if (encryptedRaw != null) {
            loadFromJson(encryptedRaw)
            if (legacy?.contains(KEY) == true) legacy.edit().remove(KEY).apply()
            return
        }
        val legacyRaw = legacy?.getString(KEY, null)
        if (legacyRaw != null) {
            loadFromJson(legacyRaw)
            if (secure != null) {
                persistLocked()
                legacy.edit().remove(KEY).apply()
            }
        }
    }

    private fun loadFromJson(raw: String) {
        runCatching {
            val type = object : TypeToken<Map<String, List<StoredCookie>>>() {}.type
            val saved: Map<String, List<StoredCookie>> = gson.fromJson(raw, type) ?: return
            val now = nowMillis()
            saved.values.flatten()
                .filter { it.expiresAt > now }
                .mapNotNull { it.toCookie() }
                .forEach { cookie ->
                    val key = cookie.domain.lowercase(Locale.ROOT)
                    val list = store.getOrPut(key) { mutableListOf() }
                    list.removeAll { sameCookie(it, cookie) }
                    list.add(cookie)
                }
        }
    }

    @Synchronized
    fun persist() {
        ensureLoaded()
        persistLocked()
    }

    private fun persistLocked() {
        val target = prefs ?: return
        val now = nowMillis()
        val snapshot = store.mapValues { (_, list) ->
            list.filter { it.expiresAt > now }.map(StoredCookie::from)
        }.filterValues { it.isNotEmpty() }
        if (snapshot.isEmpty()) target.edit().remove(KEY).apply()
        else target.edit().putString(KEY, gson.toJson(snapshot)).apply()
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        ensureLoaded()
        val now = nowMillis()
        cookies.forEach { incoming ->
            val key = incoming.domain.lowercase(Locale.ROOT)
            val list = store.getOrPut(key) { mutableListOf() }
            list.removeAll { sameCookie(it, incoming) }
            if (incoming.expiresAt > now) list.add(incoming)
            if (list.isEmpty()) store.remove(key)
        }
        persistLocked()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        ensureLoaded()
        val now = nowMillis()
        return store.values.flatten().filter { it.expiresAt > now && it.matches(url) }
    }

    @Synchronized
    fun hasSessionFor(host: String): Boolean {
        ensureLoaded()
        val now = nowMillis()
        val target = host.lowercase(Locale.ROOT)
        return store.values.flatten().any { it.expiresAt > now && matchesHost(it, target) }
    }

    @Synchronized
    fun cookiesFor(host: String): List<Cookie> {
        ensureLoaded()
        val now = nowMillis()
        val target = host.lowercase(Locale.ROOT)
        return store.values.flatten().filter { it.expiresAt > now && matchesHost(it, target) }
    }

    @Synchronized
    fun clear() {
        loaded = true
        store.clear()
        prefs?.edit()?.remove(KEY)?.apply()
        legacyPrefsProvider()?.edit()?.remove(KEY)?.apply()
    }

    @Synchronized
    fun clearHost(host: String) {
        ensureLoaded()
        val target = host.lowercase(Locale.ROOT)
        store.remove(target)
        persistLocked()
    }

    /** 剩余有效期最短的那个（用来判断要不要续租）。 */
    @Synchronized
    fun minRemainingMillis(host: String): Long {
        val now = nowMillis()
        val list = cookiesFor(host)
        if (list.isEmpty()) return 0
        return (list.minOf { it.expiresAt } - now).coerceAtLeast(0L)
    }

    private fun sameCookie(a: Cookie, b: Cookie): Boolean =
        a.name == b.name &&
            a.domain.equals(b.domain, ignoreCase = true) &&
            a.path == b.path &&
            a.hostOnly == b.hostOnly

    private fun matchesHost(cookie: Cookie, lowerHost: String): Boolean {
        val domain = cookie.domain.lowercase(Locale.ROOT)
        return if (cookie.hostOnly) lowerHost == domain
        else lowerHost == domain || lowerHost.endsWith(".$domain")
    }

    private data class StoredCookie(
        val name: String,
        val value: String,
        val domain: String,
        val path: String,
        val expiresAt: Long,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean = false,
    ) {
        fun toCookie(): Cookie? = runCatching {
            Cookie.Builder()
                .name(name).value(value)
                .apply {
                    if (hostOnly) hostOnlyDomain(domain) else domain(domain)
                    if (secure) secure()
                    if (httpOnly) httpOnly()
                }
                .path(path)
                .expiresAt(expiresAt)
                .build()
        }.getOrNull()

        companion object {
            fun from(c: Cookie) = StoredCookie(
                c.name, c.value, c.domain, c.path, c.expiresAt, c.secure, c.httpOnly, c.hostOnly,
            )
        }
    }

    companion object {
        private const val SECURE_PREFS = "gdust_cookies_secure"
        private const val LEGACY_PREFS = "gdust_cookies"
        private const val KEY = "jar"

        private fun openEncryptedCookiePrefs(app: Context): SharedPreferences? {
            fun create(): SharedPreferences = EncryptedSharedPreferences.create(
                app,
                SECURE_PREFS,
                MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
            return try {
                create()
            } catch (_: GeneralSecurityException) {
                runCatching { app.deleteSharedPreferences(SECURE_PREFS) }
                runCatching { create() }.getOrNull()
            } catch (_: Exception) {
                null
            }
        }
    }
}
