package com.menglimi.gdust.v2.data

import android.content.Context
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import java.io.File
import java.util.concurrent.TimeUnit

internal fun cachedOrBundledTimetablePack(
    cached: GdustTimetablePack?,
    bundled: GdustTimetablePack?,
): GdustTimetablePack = cached ?: bundled ?: error("没有可用的 GDUST 课表适配包")

/** 加载声明式课表适配包；仓库请求始终不附带学校 Cookie。 */
internal class GdustTimetablePackRepository(context: Context) {
    private val app = context.applicationContext
    private val cacheFile = File(app.cacheDir, "campus-packs/gdust.json")
    private val preferences = app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .cookieJar(CookieJar.NO_COOKIES)
        .addNetworkInterceptor { chain ->
            val url = chain.request().url
            require(url.isHttps && url.port == 443 && url.host in ALLOWED_HOSTS &&
                url.username.isEmpty() && url.password.isEmpty() && url.fragment == null) {
                "课表适配包重定向目标不受支持"
            }
            chain.proceed(chain.request())
        }
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun load(): GdustTimetablePack = withContext(Dispatchers.IO) {
        val cached = readPack(cacheFile)
        val bundled = readBundledPack()
        val now = System.currentTimeMillis()
        val lastSuccess = preferences.getLong(KEY_LAST_SUCCESS, 0L)
        val lastAttempt = preferences.getLong(KEY_LAST_ATTEMPT, 0L)

        if (cached != null && now >= lastSuccess && now - lastSuccess < REFRESH_INTERVAL_MS) {
            return@withContext cached
        }
        if (now >= lastAttempt && now - lastAttempt < FAILURE_RETRY_MS) {
            return@withContext cachedOrBundledTimetablePack(cached, bundled)
        }

        preferences.edit().putLong(KEY_LAST_ATTEMPT, now).apply()
        val remote = runCatching { fetchRemotePack() }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        if (remote != null) {
            writeCache(remote.first)
            preferences.edit()
                .putLong(KEY_LAST_SUCCESS, now)
                .putLong(KEY_LAST_ATTEMPT, now)
                .apply()
            return@withContext remote.second
        }
        cachedOrBundledTimetablePack(cached, bundled)
    }

    private fun fetchRemotePack(): Pair<String, GdustTimetablePack>? {
        for (base in REPOSITORY_BASES) {
            val indexText = download("$base/index.json") ?: continue
            val entry = runCatching { parseCatalogueEntry(indexText) }.getOrNull() ?: continue
            val packText = download("$base/${entry.path}") ?: continue
            val pack = runCatching { GdustTimetablePack.parse(packText) }.getOrNull() ?: continue
            if (pack.version != entry.version) continue
            return packText to pack
        }
        return null
    }

    private fun parseCatalogueEntry(text: String): PackCatalogueEntry {
        val root = JsonParser.parseString(text)
        require(root.isJsonObject) { "课表包索引格式无效" }
        val catalogue = root.asJsonObject
        require(catalogue.get("protocol_version")?.asInt == PROTOCOL_VERSION) { "课表包索引协议不受支持" }
        val packs = catalogue.getAsJsonArray("packs") ?: error("课表包索引缺少 packs")
        val entry = packs.mapNotNull { element ->
            element.takeIf { it.isJsonObject }?.asJsonObject
                ?.takeIf { it.get("id")?.asString == PACK_ID }
        }.singleOrNull() ?: error("课表包索引缺少唯一 GDUST 项")
        val path = entry.get("path")?.asString.orEmpty()
        require(path == PACK_PATH) { "GDUST 课表包路径无效" }
        val version = entry.get("version")?.asString.orEmpty()
        require(version.matches(Regex("\\d+\\.\\d+\\.\\d+"))) { "GDUST 课表包版本无效" }
        return PackCatalogueEntry(path, version)
    }

    private fun download(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        return try {
            http.newCall(request).execute().use { response ->
                val finalUrl = response.request.url
                if (!response.isSuccessful || !finalUrl.isHttps || finalUrl.username.isNotEmpty() ||
                    finalUrl.password.isNotEmpty() || finalUrl.host !in ALLOWED_HOSTS) return null
                val body = response.body ?: return null
                if (body.contentLength() > MAX_DOWNLOAD_BYTES) return null
                val bytes = Buffer()
                val source = body.source()
                var byteCount = 0L
                while (byteCount <= MAX_DOWNLOAD_BYTES) {
                    val read = source.read(bytes, minOf(8_192L, MAX_DOWNLOAD_BYTES + 1 - byteCount))
                    if (read == -1L) break
                    byteCount += read
                }
                if (byteCount > MAX_DOWNLOAD_BYTES) return null
                bytes.readString(Charsets.UTF_8)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    private fun readPack(file: File): GdustTimetablePack? =
        runCatching { if (file.isFile) GdustTimetablePack.parse(file.readText(Charsets.UTF_8)) else null }
            .getOrNull()

    private fun readBundledPack(): GdustTimetablePack? = runCatching {
        app.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use {
            GdustTimetablePack.parse(it.readText())
        }
    }.getOrNull()

    private fun writeCache(text: String) {
        runCatching {
            cacheFile.parentFile?.let { directory ->
                if (!directory.exists()) check(directory.mkdirs() || directory.isDirectory)
            }
            cacheFile.writeText(text, Charsets.UTF_8)
        }
    }

    private data class PackCatalogueEntry(val path: String, val version: String)

    private companion object {
        const val PREFERENCES = "campus_pack_cache"
        const val KEY_LAST_SUCCESS = "gdust_pack_last_success"
        const val KEY_LAST_ATTEMPT = "gdust_pack_last_attempt"
        const val ASSET_PATH = "campus-packs/gdust-timetable.json"
        const val PACK_ID = "gdust"
        const val PACK_PATH = "packs/gdust.json"
        const val PROTOCOL_VERSION = 2
        const val MAX_DOWNLOAD_BYTES = 512 * 1024L
        const val REFRESH_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000
        const val FAILURE_RETRY_MS = 6L * 60 * 60 * 1000
        val REPOSITORY_BASES = listOf(
            "https://raw.githubusercontent.com/HaoZai000/edu-ai-dock/main/campus-packs",
            "https://gitee.com/com_haooz_account/edu-ai-dock/raw/main/campus-packs",
        )
        val ALLOWED_HOSTS = setOf("raw.githubusercontent.com", "gitee.com", "raw.giteeusercontent.com")
    }
}
