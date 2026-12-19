package com.menglimi.gdust.v2.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.menglimi.gdust.v2.ui.schedule.ScheduleTimes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.jsoup.Jsoup
import java.time.DayOfWeek
import java.time.LocalDate

internal const val TEACHING_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
internal const val TEACHING_AJAX_ACCEPT = "application/json, text/javascript, */*; q=0.01"

internal data class TeachingTermKey(val year: String, val semester: String)

internal fun defaultTeachingTerm(today: LocalDate = LocalDate.now()): TeachingTermKey {
    val year = (if (today.monthValue < 8) today.year - 1 else today.year).toString()
    val semester = if (today.monthValue in 2..7) "12" else "3"
    return TeachingTermKey(year, semester)
}

internal fun teachingIndexUrl(base: String): HttpUrl = teachingEndpointUrl(
    base,
    "kbcx/xskbcx_cxXskbcxIndex.html",
    "gnmkdm" to "N2151",
)

internal fun teachingCalendarUrl(base: String): HttpUrl = teachingEndpointUrl(
    base,
    "kbcx/xskbcxZccx_cxZcByXnxq.html",
    "gnmkdm" to "N2154",
)

internal fun teachingScheduleUrl(base: String): HttpUrl = teachingEndpointUrl(
    base,
    "kbcx/xskbcx_cxXsgrkb.html",
    "gnmkdm" to "N2151",
)

internal fun teachingScheduleRequest(base: String, year: String, semester: String): Request =
    Request.Builder()
        .url(teachingScheduleUrl(base))
        .header("User-Agent", TEACHING_USER_AGENT)
        .header("X-Requested-With", "XMLHttpRequest")
        .header("Accept", TEACHING_AJAX_ACCEPT)
        .header("Referer", teachingIndexUrl(base).toString())
        .post(
            FormBody.Builder()
                .add("xnm", year)
                .add("xqm", semester)
                .add("kzlx", "ck")
                .add("xsdm", "")
                .add("kclbdm", "")
                .build(),
        )
        .build()

internal fun teachingCalendarRequest(base: String, year: String, semester: String): Request =
    Request.Builder()
        .url(teachingCalendarUrl(base))
        .header("User-Agent", TEACHING_USER_AGENT)
        .header("X-Requested-With", "XMLHttpRequest")
        .header("Accept", TEACHING_AJAX_ACCEPT)
        .header("Referer", teachingIndexUrl(base).toString())
        .post(
            FormBody.Builder()
                .add("xnm", year)
                .add("xqm", semester)
                .build(),
        )
        .build()

internal fun teachingIndexRequest(base: String): Request =
    Request.Builder()
        .url(teachingIndexUrl(base))
        .header("User-Agent", TEACHING_USER_AGENT)
        .get()
        .build()

/**
 * 解析正方课表页 `<select id="xqm">` 中的学期选项；
 * 仅在明确命中登录重定向/登录页时抛 AuthFailed，其余异常页面返回空列表。
 */
internal fun parseTeachingTermOptions(response: SessionResponse): List<String> {
    checkTeachingAuthFailure(response)
    if (response.status !in 200..299) return emptyList()
    val html = response.body.trim().removePrefix("\uFEFF").trim()
    if (html.isEmpty()) return emptyList()
    if (isTeachingLoginHtml(html)) throw teachingExpired()
    val select = Jsoup.parse(html).selectFirst("select#xqm") ?: return emptyList()
    if (select.hasAttr("disabled")) return emptyList()
    return select.select("option[value]")
        .filter { !it.hasAttr("disabled") && it.parent()?.hasAttr("disabled") != true }
        .map { it.attr("value").trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

/**
 * 与上游 edu-ai-dock 广科教务包一致的候选学期回退顺序：
 * 同起始学年其余学期 → 上一学年全部学期，最多尝试 maxTries 次。
 */
internal fun fallbackTeachingTerms(
    primary: TeachingTermKey,
    xqmOptions: List<String>,
    maxTries: Int = 4,
): List<TeachingTermKey> {
    if (maxTries <= 0) return emptyList()
    val options = xqmOptions.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        .ifEmpty { listOf("3", "12") }
    val sameYear = options.filter { it != primary.semester }.map { TeachingTermKey(primary.year, it) }
    val prevYear = primary.year.toIntOrNull()?.let { y ->
        options.map { TeachingTermKey((y - 1).toString(), it) }
    }.orEmpty()
    return (sameYear + prevYear).distinct().filterNot { it == primary }.take(maxTries)
}

/**
 * 解析正方 `xskbcxZccx_cxZcByXnxq.html` 周次校历数组：
 * 定位第 1 周（`zs == "1"` 或 `zsmc == "1"`，否则首项），从 `rq`/`zcrq` 提取 YYYY-MM-DD 开学周一及总周数。
 */
internal fun parseTeachingCalendar(
    response: SessionResponse,
    term: TeachingTermKey,
    today: LocalDate = LocalDate.now(),
): CalendarInfo? {
    checkTeachingAuthFailure(response)
    if (response.status !in 200..299) return null
    val body = response.body.trim().removePrefix("\uFEFF").trim()
    if (body.isEmpty()) return null
    if (isTeachingLoginHtml(body)) throw teachingExpired()
    val root = runCatching { JsonParser.parseString(body) }.getOrNull() ?: return null
    if (teachingAuthCode(root)) throw teachingExpired()
    if (!root.isJsonArray) return null
    val array = root.asJsonArray
    val totalWeeks = array.size()
    if (totalWeeks !in 1..60) return null
    val objects = array.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
    if (objects.isEmpty()) return null
    val firstWeek = objects.firstOrNull { obj ->
        obj.optString("zs") == "1" || obj.optString("zsmc") == "1"
    } ?: objects.first()
    val dateRegex = Regex("\\d{4}-\\d{2}-\\d{2}")
    val dateText = dateRegex.find(firstWeek.optString("rq"))?.value
        ?: dateRegex.find(firstWeek.optString("zcrq"))?.value
        ?: return null
    val startDate = runCatching { LocalDate.parse(dateText) }.getOrNull() ?: return null
    if (startDate.dayOfWeek != DayOfWeek.MONDAY) return null
    val currentWeek = ScheduleTimes.weekAt(startDate, today).coerceIn(1, totalWeeks)
    return CalendarInfo(
        week = currentWeek,
        allWeek = totalWeeks,
        startDate = startDate.toString(),
        year = term.year,
        semester = term.semester,
    )
}

/**
 * 复用现有已认证教务会话与 GdustTimetablePack，不接触密码或验证码：
 * 1. 按适配包声明拉取目标学期 `kbList`；
 * 2. 通过 `xskbcxZccx_cxZcByXnxq.html` 直接获取该学期的开学日与总周数，不再强依赖门户校历；
 * 3. 默认同步（未显式指定学期）遇空 `kbList` 时，读取课表页 `<select id="xqm">` 并按候选学期回退（最多 4 次）。
 */
internal class TeachingScheduleLoader(
    private val base: String,
    private val pack: GdustTimetablePack,
    private val execute: suspend (Request) -> SessionResponse,
    private val today: () -> LocalDate = LocalDate::now,
) {
    init {
        require(base.trimEnd('/') in TeachingEndpoints.bases.map { it.trimEnd('/') }) { "不支持的教务入口" }
    }

    suspend fun load(
        baseCalendar: CalendarInfo?,
        explicitSemester: String? = null,
        allowFallback: Boolean = explicitSemester == null,
        applyOverrides: (CalendarInfo) -> CalendarInfo = { it },
    ): GdustJsonTimetableResult {
        require(explicitSemester == null || explicitSemester in setOf("3", "12")) { "请选择有效学期。" }
        val fallbackDefault = defaultTeachingTerm(today())
        val primary = TeachingTermKey(
            year = baseCalendar?.year?.takeIf { it.isNotBlank() } ?: fallbackDefault.year,
            semester = explicitSemester ?: baseCalendar?.semester?.takeIf { it.isNotBlank() } ?: fallbackDefault.semester,
        )

        val primaryKb = fetchKbList(primary)
        if (primaryKb.count > 0) {
            val cal = resolveTermCalendar(primary, baseCalendar, allowBaseFallback = true, applyOverrides = applyOverrides)
                ?: error("本机还没有校历。请先用「网页登录导入」填一次学期设置（或重新登录门户），再同步。")
            val blocks = pack.parseSchedule(primaryKb.body, cal)
            require(blocks.isNotEmpty()) { "教务功能包返回空课表" }
            return GdustJsonTimetableResult(cal, blocks)
        }

        if (!allowFallback) {
            throw IllegalArgumentException("kbList 为空，无课")
        }

        val xqmOptions = fetchTermOptions()
        for (candidate in fallbackTeachingTerms(primary, xqmOptions, maxTries = 4)) {
            currentCoroutineContext().ensureActive()
            val candidateKb = try {
                fetchKbList(candidate)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (auth: AuthFailed) {
                throw auth
            } catch (_: Exception) {
                continue
            }
            if (candidateKb.count <= 0) continue
            val candidateCal = resolveTermCalendar(
                term = candidate,
                baseCalendar = baseCalendar,
                allowBaseFallback = false,
                applyOverrides = applyOverrides,
            ) ?: continue
            val parsed = runCatching { pack.parseSchedule(candidateKb.body, candidateCal) }.getOrNull()
            if (!parsed.isNullOrEmpty()) return GdustJsonTimetableResult(candidateCal, parsed)
        }
        throw IllegalArgumentException("kbList 为空，无课")
    }

    private data class KbPayload(val body: String, val count: Int)

    private suspend fun fetchKbList(term: TeachingTermKey): KbPayload {
        currentCoroutineContext().ensureActive()
        val requestCalendar = CalendarInfo(1, 20, "", term.year, term.semester)
        val response = execute(pack.buildRequest(base, requestCalendar))
        val evidence = teachingSessionEvidence(response)
        if (evidence == false) {
            val status = response.status.takeIf { it in 300..399 || it == 401 || it == 901 } ?: 401
            throw teachingExpired(status)
        }
        if (response.status !in 200..299) {
            throw IllegalStateException("教务课表请求失败 HTTP ${response.status}")
        }
        if (evidence != true) {
            throw IllegalStateException("教务未返回可验证的课表数据，请稍后重试。")
        }
        val count = runCatching {
            JsonParser.parseString(response.body.trim().removePrefix("\uFEFF").trim())
                .asJsonObject.getAsJsonArray("kbList").size()
        }.getOrDefault(0)
        return KbPayload(response.body, count)
    }

    private suspend fun fetchTermOptions(): List<String> {
        currentCoroutineContext().ensureActive()
        return try {
            parseTeachingTermOptions(execute(teachingIndexRequest(base)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (auth: AuthFailed) {
            throw auth
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun resolveTermCalendar(
        term: TeachingTermKey,
        baseCalendar: CalendarInfo?,
        allowBaseFallback: Boolean,
        applyOverrides: (CalendarInfo) -> CalendarInfo,
    ): CalendarInfo? {
        currentCoroutineContext().ensureActive()
        val teachingCal = try {
            parseTeachingCalendar(execute(teachingCalendarRequest(base, term.year, term.semester)), term, today())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (auth: AuthFailed) {
            throw auth
        } catch (_: Exception) {
            null
        }
        val sameAsBase = baseCalendar != null && baseCalendar.year == term.year && baseCalendar.semester == term.semester
        if (teachingCal != null) {
            // 仅在同步当前同款学期时叠加手动校历设置，避免切学期/回退学期被旧开学日覆盖。
            return if (allowBaseFallback && (baseCalendar == null || sameAsBase)) {
                applyOverrides(teachingCal)
            } else {
                teachingCal
            }
        }
        if (sameAsBase && baseCalendar != null) {
            return applyOverrides(baseCalendar)
        }
        if (allowBaseFallback && baseCalendar != null) {
            return applyOverrides(baseCalendar.copy(year = term.year, semester = term.semester))
        }
        return null
    }
}

private fun teachingEndpointUrl(base: String, relativePath: String, vararg query: Pair<String, String>): HttpUrl {
    val parsed = requireNotNull(base.toHttpUrlOrNull()) { "教务入口地址无效" }
    val builder = parsed.newBuilder()
        .encodedPath(parsed.encodedPath.trimEnd('/') + "/" + relativePath.trimStart('/'))
        .query(null)
        .fragment(null)
    for ((k, v) in query) builder.addQueryParameter(k, v)
    return builder.build()
}

private fun checkTeachingAuthFailure(response: SessionResponse) {
    if (response.status in setOf(401, 901)) throw teachingExpired(response.status)
    if (response.status in 300..399 && response.location?.let(::isTeachingLoginTarget) == true) {
        throw teachingExpired()
    }
}

private fun teachingExpired(code: Int = 401) = AuthFailed(code, "教务会话已失效，请完成学校统一登录。")

private fun JsonObject.optString(key: String): String {
    val value = get(key) ?: return ""
    if (value.isJsonNull || !value.isJsonPrimitive) return ""
    return value.asString.trim()
}
