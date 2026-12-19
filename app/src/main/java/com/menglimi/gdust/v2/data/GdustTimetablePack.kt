package com.menglimi.gdust.v2.data

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
/** 只解释 Nexio campus-pack v2 的受限课表子集，不执行远程脚本或登录流程。 */
internal class GdustTimetablePack private constructor(
    val version: String,
    private val urlPath: String,
    private val headers: List<Header>,
    private val form: List<FormValue>,
    private val rowsKey: String,
    private val row: CourseRow,
    private val requiredFields: Set<String>,
    private val maxSections: Int,
) {
    private sealed interface HeaderValue {
        data class Literal(val value: String) : HeaderValue
        data class Referer(val path: String) : HeaderValue
    }

    private data class Header(val name: String, val value: HeaderValue)

    private data class FormValue(val key: String, val expression: String)

    private data class CourseRow(
        val name: String,
        val teacher: String,
        val room: String,
        val sections: String,
        val day: String,
        val weeks: String,
    ) {
        fun fields() = setOf(name, teacher, room, sections, day, weeks)
        fun structuralFields() = setOf(name, sections, day, weeks)
    }

    fun buildRequest(base: String, calendar: CalendarInfo): Request {
        require(base.trimEnd('/') in TeachingEndpoints.bases.map { it.trimEnd('/') }) {
            "教务地址不在允许列表中"
        }
        require(calendar.year.isNotBlank() && calendar.year.length <= 8) { "学年无效" }
        require(calendar.semester.isNotBlank() && calendar.semester.length <= 8) { "学期无效" }

        val normalizedBase = base.trimEnd('/')
        val url = (normalizedBase + urlPath).toHttpUrlOrNull() ?: error("课表请求地址无效")
        require(TeachingEndpoints.allowsTimetableRequest(normalizedBase, url)) { "课表请求地址不受支持" }

        val formBody = FormBody.Builder()
        form.forEach { value ->
            val resolved = when (value.expression) {
                "xnmValue" -> calendar.year
                "xqmValue" -> calendar.semester
                else -> parseLiteral(value.expression)
            }
            formBody.add(value.key, resolved)
        }

        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .post(formBody.build())
        headers.forEach { header ->
            val resolved = when (val value = header.value) {
                is HeaderValue.Literal -> value.value
                is HeaderValue.Referer -> normalizedBase + value.path
            }
            builder.header(header.name, resolved)
        }
        return builder.build()
    }

    fun allowsRequest(base: String, url: HttpUrl): Boolean =
        TeachingEndpoints.allowsTimetableRequest(base.trimEnd('/'), url)

    fun parseSchedule(body: String, calendar: CalendarInfo): List<CourseBlock> {
        val root = try {
            JsonParser.parseString(body)
        } catch (error: RuntimeException) {
            throw IllegalArgumentException("教务课表 JSON 格式无效", error)
        }
        require(root.isJsonObject) { "教务课表 JSON 顶层必须是对象" }
        val sourceRows = root.asJsonObject.get(rowsKey)
        require(sourceRows != null && sourceRows !is JsonNull && sourceRows.isJsonArray) {
            "教务课表响应缺少有效的 $rowsKey"
        }

        val normalizedRows = JsonArray()
        sourceRows.asJsonArray.forEachIndexed { index, element ->
            require(element.isJsonObject) { "第 ${index + 1} 条课程不是对象" }
            val source = element.asJsonObject
            // 仅要求课名/节次/星期/周次非空；教师或教室为空（如网课/体育/实践课）与 ZfScheduleParser 保持一致予以保留。
            if (row.structuralFields().any { scalarText(source.get(it)).isBlank() }) return@forEachIndexed

            val day = scalarInt(source.get(row.day), "第 ${index + 1} 条课程星期")
            val normalized = JsonObject().apply {
                addProperty("kcmc", scalarText(source.get(row.name)))
                addProperty("xm", scalarText(source.get(row.teacher)))
                addProperty("cdmc", scalarText(source.get(row.room)))
                addProperty("jcs", scalarText(source.get(row.sections)))
                addProperty("xqj", day)
                addProperty("zcd", scalarText(source.get(row.weeks)))
            }
            normalizedRows.add(normalized)
        }

        val normalized = JsonObject().apply { add("kbList", normalizedRows) }
        return ZfScheduleParser.parse(normalized.toString(), calendar).also { courses ->
            require(courses.all { it.endSection <= maxSections }) { "课表节次超出适配包声明范围" }
        }
    }

    companion object {
        private const val PROTOCOL_VERSION = 2
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        private val baseUrlExpression = Regex("""^trim\(baseUrl\)\s*\+\s*'([^']+)'$""")
        private val textFieldExpression = Regex(
            """^trim\(str\(pick\(row,\s*\['([A-Za-z0-9_]+)'\]\)\)\)$""",
        )
        private val dayFieldExpression = Regex(
            """^int\(pick\(row,\s*\['([A-Za-z0-9_]+)'\]\)\)$""",
        )
        private val sectionsFieldExpression = Regex(
            """^sections\(replace\(str\(pick\(row,\s*\['([A-Za-z0-9_]+)'\]\)\),\s*'节',\s*''\),\s*''\)$""",
        )
        private val weeksFieldExpression = Regex(
            """^weekRanges\(pick\(row,\s*\['([A-Za-z0-9_]+)'\]\)\)$""",
        )
        private val rowListExpression = Regex(
            """^let\s+list\s*=\s*body\['([A-Za-z0-9_]+)'\];\s*filter\(len\(list\)\s*>\s*0\s*\?\s*list\s*:\s*\[\],\s*fn\(r\)\s*\{\s*(.*?)\s*}\)$""",
        )
        private val rowRequiredFieldExpression = Regex(
            """len\(trim\(str\(pick\(r,\s*\['([A-Za-z0-9_]+)'\]\)\)\)\)\s*>\s*0""",
        )
        private val literalExpression = Regex("""^'([^'\r\n]*)'$""")

        fun parse(json: String): GdustTimetablePack {
            val root = try {
                JsonParser.parseString(json)
            } catch (error: RuntimeException) {
                throw IllegalArgumentException("教务功能包 JSON 格式无效", error)
            }
            require(root.isJsonObject) { "教务功能包必须是 JSON 对象" }
            val pack = root.asJsonObject
            require(pack.get("protocol_version")?.asInt == PROTOCOL_VERSION) {
                "教务功能包协议版本不受支持"
            }
            require(pack.get("id")?.asString == "gdust") { "教务功能包 id 不匹配" }
            val version = pack.get("version")?.asString.orEmpty()
            require(version.matches(Regex("\\d+\\.\\d+\\.\\d+"))) { "教务功能包版本无效" }

            val capabilities = pack.getAsJsonArray("capabilities") ?: error("教务功能包缺少能力列表")
            val timetable = capabilities.mapNotNull { element ->
                element.takeIf { it.isJsonObject }?.asJsonObject
                    ?.takeIf { it.get("id")?.asString == "timetable" && it.get("kind")?.asString == "timetable" }
            }.singleOrNull() ?: error("教务功能包必须且只能声明一个 timetable 能力")

            val request = timetable.getAsJsonObject("request") ?: error("timetable 能力缺少 request")
            require(request.get("method")?.asString == "POST") { "不支持的课表请求方法" }
            val urlPath = basePath(request.get("url")?.asString.orEmpty(), SCHEDULE_PATH)
            val headerObject = request.getAsJsonObject("headers") ?: error("课表请求缺少 headers")
            val headers = headerObject.entrySet().map { entry ->
                val value = when (entry.key) {
                    "X-Requested-With", "Accept" -> HeaderValue.Literal(parseLiteral(entry.value.asString))
                    "Referer" -> HeaderValue.Referer(basePath(entry.value.asString, INDEX_PATH))
                    else -> error("不支持的课表请求头：${entry.key}")
                }
                Header(entry.key, value)
            }
            require(headers.map { it.name }.toSet() == setOf("X-Requested-With", "Accept", "Referer")) {
                "课表请求头不完整"
            }

            val form = parseForm(request.getAsJsonArray("body") ?: error("课表请求缺少表单"))
            val rowObject = timetable.getAsJsonObject("row") ?: error("课表能力缺少 row 映射")
            val row = CourseRow(
                name = fieldFrom(rowObject, "name", textFieldExpression),
                teacher = fieldFrom(rowObject, "teacher", textFieldExpression),
                room = fieldFrom(rowObject, "room", textFieldExpression),
                sections = fieldFrom(rowObject, "sections", sectionsFieldExpression),
                day = fieldFrom(rowObject, "day", dayFieldExpression),
                weeks = fieldFrom(rowObject, "weeks", weeksFieldExpression),
            )
            require(rowObject.get("code")?.asString == "''" && rowObject.get("group")?.asString == "''" &&
                rowObject.get("note")?.asString == "''") { "课表能力包含不支持的附加映射" }

            val rowsExpression = timetable.get("rows")?.asString.orEmpty()
            val rowsMatch = rowListExpression.matchEntire(rowsExpression)
                ?: error("课表 rows 表达式不受支持")
            val rowsKey = rowsMatch.groupValues[1]
            require(rowsKey == "kbList") { "课表响应列表字段不受支持" }
            val predicates = rowsMatch.groupValues[2]
            val predicateFields = rowRequiredFieldExpression.findAll(predicates).map { it.groupValues[1] }.toList()
            require(predicateFields.isNotEmpty() && predicateFields.size == predicateFields.toSet().size) {
                "课表 rows 过滤条件无效"
            }
            val expectedPredicates = predicateFields.joinToString("&&") {
                "len(trim(str(pick(r,['$it']))))>0"
            }
            require(predicates.filterNot(Char::isWhitespace) == expectedPredicates) {
                "课表 rows 过滤表达式不受支持"
            }
            val predicateSet = predicateFields.toSet()
            require(predicateSet.all { it in row.fields() } && row.structuralFields().all { it in predicateSet }) {
                "课表 rows 过滤字段与 row 映射不一致"
            }

            val maxSections = timetable.get("maxSections")?.asString?.toIntOrNull()
                ?: error("课表最大节次数无效")
            require(maxSections in 1..60) { "课表最大节次数超出范围" }
            return GdustTimetablePack(
                version = version,
                urlPath = urlPath,
                headers = headers,
                form = form,
                rowsKey = rowsKey,
                row = row,
                requiredFields = predicateFields.toSet(),
                maxSections = maxSections,
            )
        }

        private const val SCHEDULE_PATH = "/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151"
        private const val INDEX_PATH = "/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151"

        private fun basePath(expression: String, expected: String): String {
            val suffix = baseUrlExpression.matchEntire(expression.trim())?.groupValues?.get(1)
                ?: error("课表 URL 表达式不受支持")
            require(suffix == expected) { "课表 URL 与 GDUST 适配范围不匹配" }
            return suffix
        }

        private fun parseForm(array: JsonArray): List<FormValue> {
            val allowedKeys = setOf("xnm", "xqm", "kzlx", "xsdm", "kclbdm")
            val values = array.map { element ->
                require(element.isJsonArray && element.asJsonArray.size() == 2) { "课表表单项格式无效" }
                val pair = element.asJsonArray
                val key = pair[0].asString
                val expression = pair[1].asString.trim()
                require(key in allowedKeys) { "不支持的课表表单字段：$key" }
                require(expression in setOf("xnmValue", "xqmValue") || literalExpression.matches(expression)) {
                    "课表表单表达式不受支持：$key"
                }
                FormValue(key, expression)
            }
            require(values.map { it.key }.toSet() == allowedKeys && values.size == allowedKeys.size) {
                "课表表单字段不完整"
            }
            require(values.any { it.key == "xnm" && it.expression == "xnmValue" } &&
                values.any { it.key == "xqm" && it.expression == "xqmValue" }) {
                "课表表单缺少学年或学期绑定"
            }
            return values
        }

        private fun parseLiteral(expression: String): String =
            literalExpression.matchEntire(expression.trim())?.groupValues?.get(1)
                ?: error("不支持的 JSON 字符串表达式")

        private fun fieldFrom(obj: JsonObject, key: String, expression: Regex): String {
            val value = obj.get(key)?.asString.orEmpty()
            return expression.matchEntire(value)?.groupValues?.get(1)
                ?: error("课表字段映射不受支持：$key")
        }

        private fun scalarText(value: JsonElement?): String {
            if (value == null || value is JsonNull || !value.isJsonPrimitive) return ""
            val primitive = value.asJsonPrimitive
            return if (primitive.isString || primitive.isNumber || primitive.isBoolean) primitive.asString else ""
        }

        private fun scalarInt(value: JsonElement?, label: String): Int {
            val text = scalarText(value)
            val number = text.toBigDecimalOrNull()?.let { runCatching { it.intValueExact() }.getOrNull() }
            return number ?: throw IllegalArgumentException("$label 无效")
        }
    }
}
