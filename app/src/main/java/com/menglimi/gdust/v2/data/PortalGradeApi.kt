package com.menglimi.gdust.v2.data

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl
import okhttp3.Request

/** 协议来自门户移动端 eduAchievements；只读查询，不代用户发起钉钉成绩订阅。 */
internal class PortalGradeApi(private val request: suspend (Request) -> SessionResponse) {
    companion object {
        private const val ROOT = "smart-admin-api/app/zf"
        private const val MODE_PATH = "/$ROOT/is_open_subscription_school_score"
        private const val SCORE_PATH = "/$ROOT/get_school_score"

        fun allowsRequest(url: HttpUrl): Boolean = url.scheme == "https" && url.host == "portal.gdust.edu.cn" &&
            url.port == 443 && url.username.isEmpty() && url.password.isEmpty() &&
            url.encodedPath in setOf(MODE_PATH, SCORE_PATH)
    }

    suspend fun load(token: String, job: String, year: String, semester: String): GradeReport {
        require(token.isNotBlank() && job.isNotBlank()) { "请先登录学校门户" }
        require(year.matches(Regex("[0-9]{4}")) && semester in setOf("3", "12")) { "请选择有效学年与学期" }
        suspend fun read(path: String, score: Boolean = false): JsonObject {
            currentCoroutineContext().ensureActive()
            val url = HttpUrl.Builder().scheme("https").host("portal.gdust.edu.cn").addPathSegments(path)
                .apply {
                    if (score) {
                        addQueryParameter("jobNumber", job)
                        addQueryParameter("year", "$year-${year.toInt() + 1}")
                        addQueryParameter("semester", if (semester == "3") "1" else "2")
                    }
                }.build()
            val response = request(Request.Builder().url(url).header("TOKEN", token)
                .header("Accept", "application/json").get().build())
            currentCoroutineContext().ensureActive()
            return portalGradeData(response)
        }
        val mode = read(MODE_PATH.removePrefix("/"))
        val open = mode.get("isOpen")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?: throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
        if (open.asBoolean) throw GradeLoadException(GradeFailure.PORTAL_SUBSCRIPTION)
        return parsePortalGradeReport(read(SCORE_PATH.removePrefix("/"), score = true), year, semester)
    }
}

private fun portalGradeData(response: SessionResponse): JsonObject {
    schoolAuthFailure(response.status, response.body)?.let { throw it }
    if (response.status !in 200..299) throw GradeLoadException(GradeFailure.PORTAL_RESPONSE)
    val root = try {
        JsonReader(response.body.reader()).use { reader ->
            reader.strictness = Strictness.STRICT
            JsonParser.parseReader(reader).also {
                if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT) {
                    throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
                }
            }
        }.takeIf { it.isJsonObject }?.asJsonObject
            ?: throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
    } catch (error: GradeLoadException) {
        throw error
    } catch (_: Exception) {
        throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
    }
    val code = root.get("code")?.takeUnless { it.isJsonNull }
    if (code?.isJsonPrimitive == true && code.asString == "401") throw AuthFailed(401, "请重新登录学校门户")
    val success = root.get("success")
    val validCode = code?.isJsonPrimitive == true && code.asString == "0"
    val accepted = if (success != null) success.isJsonPrimitive && success.asJsonPrimitive.isBoolean && success.asBoolean &&
        (code == null || validCode) else validCode
    if (!accepted) throw GradeLoadException(GradeFailure.PORTAL_RESPONSE)
    return root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        ?: throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
}

internal fun parsePortalGradeReport(data: JsonObject, year: String, semester: String): GradeReport {
    fun text(value: JsonElement?): String = when {
        value == null || value.isJsonNull -> ""
        value.isJsonPrimitive && !value.asJsonPrimitive.isBoolean -> value.asString.trim()
        else -> throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
    }
    if (!data.has("courseScoreListVOS")) throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
    val list = data.get("courseScoreListVOS")
    val entries = when {
        list.isJsonNull -> emptyList()
        list.isJsonArray -> {
            if (list.asJsonArray.size() > 1_500) throw GradeLoadException(GradeFailure.LIMIT)
            list.asJsonArray.map { item ->
                if (!item.isJsonObject) throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
                val course = item.asJsonObject
                if (!course.has("finalScore")) throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
                val name = course.get("name")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString?.trim()?.takeIf { it.isNotBlank() }
                    ?: throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
                TeachingGrade(year = year, semester = semester, yearLabel = "$year-${year.toInt() + 1}",
                    semesterLabel = if (semester == "3") "第一学期" else "第二学期",
                    courseCode = "", courseName = name, courseNature = "", score = text(course.get("finalScore")),
                    credits = text(course.get("xf")), gradePoint = text(course.get("jd")),
                    creditGradePoint = "", examType = "", department = "")
            }
        }
        else -> throw GradeLoadException(GradeFailure.PORTAL_STRUCTURE)
    }
    return GradeReport(entries, entries.size, text(data.get("gpa")).takeIf { it.isNotBlank() })
}
