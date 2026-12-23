package com.menglimi.gdust.v2.data

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.time.LocalDate

/** Conservative Nexio-compatible file conversion; refuses data that cannot be represented faithfully. */
object ScheduleShareCodec {
    private val gson = Gson()
    private val periods = listOf("morning", "afternoon", "evening")
    private val sectionPeriod = (1..10).associateWith { section ->
        when (section) { in 1..4 -> "morning"; in 5..8 -> "afternoon"; else -> "evening" }
    }
    private val sectionRelative = (1..10).associateWith { section ->
        when (section) { in 1..4 -> section; in 5..8 -> section - 4; else -> section - 8 }
    }

    internal fun exportSnapshot(snapshot: Map<String, *>): String {
        val library = ScheduleLibrary({ snapshot[ScheduleLibrary.KEY] as? String }, { error("只读快照") })
        library.snapshot().selected?.let { return exportIndependent(it.schedule) }
        require(snapshot["schedule_source"] == "zf_term") { "请先同步整学期教务课表，门户周快照或旧缓存不能导出" }
        val calendar = gson.fromJson(snapshot["calendar"] as? String, CalendarInfo::class.java)
            ?: error("尚无校历，无法导出可交换课表")
        val blocks = gson.fromJson(snapshot["blocks"] as? String, Array<CourseBlock>::class.java)
            ?: error("尚无课程，无法导出课表")
        return export(calendar, blocks.asList())
    }

    fun export(
        calendar: CalendarInfo?,
        blocks: List<CourseBlock>,
        name: String = "广科课表",
        remarks: String = "",
    ): String = exportDocument(calendar, blocks, name, remarks, allowEmpty = false)

    private fun exportDocument(
        calendar: CalendarInfo?,
        blocks: List<CourseBlock>,
        name: String,
        remarks: String,
        allowEmpty: Boolean,
    ): String {
        require(blocks.isNotEmpty() || (allowEmpty && calendar != null)) { "当前没有课程，不能上传空课表" }
        require(name.isNotBlank() && name.length <= 128)
        require(remarks.length <= MAX_REMARKS_LENGTH) { "课表备注过长" }
        val start = if (calendar == null) inferredStart(blocks) else requireNotNull(SchoolScheduleClock.parseDate(calendar.startDate)) {
            "校历开学日期无效，无法导出课表"
        }
        require(start.dayOfWeek.value == 1) { "开学日期不是周一，拒绝导出" }
        val totalWeeks = calendar?.allWeek ?: blocks.maxOf { it.week }
        require(start.year in 1970..2100 && totalWeeks in 1..60) { "开学年份或学期周数无效" }
        require(allowEmpty || totalWeeks <= MAX_EXCHANGE_WEEKS) { "Nexio 仅支持 1–30 周，不能截断学期导出" }
        require(blocks.size <= 20_000 && blocks.all {
            it.name.isNotBlank() && it.name.length <= 256 && it.teacher.length <= 256 && it.room.length <= 512 && it.weekParity in 0..2
        }) { "课程名称、教师、教室、单双周标记或排课数量无效" }
        require(blocks.all { it.week in 1..totalWeeks && it.day in 1..7 && it.startSection in 1..10 && it.endSection in it.startSection..10 }) {
            "课程包含广科未支持的周次、星期或节次，拒绝导出"
        }
        require(blocks.all { block ->
            SchoolScheduleClock.parseDate(block.date) == start.plusDays((block.week - 1L) * 7 + block.day - 1L)
        }) { "课程日期缺失、含单日调课或与校历不一致，不能导出通用课表" }
        val currentWeek = (calendar?.week ?: 1).coerceIn(1, totalWeeks)
        val counts = mapOf("morning" to 4, "afternoon" to 4, "evening" to 2)
        val timeMaps = periods.associateWith { period ->
            sectionPeriod.filterValues { it == period }.map { (section, _) ->
                val relative = sectionRelative.getValue(section)
                val slot = SchoolScheduleClock.slots.getOrNull(section - 1) ?: error("缺少第 $section 节的已验证作息时间")
                relative.toString() to "${slot.first}-${slot.second}"
            }.toMap()
        }
        val courses = JsonArray()
        blocks.groupBy { listOf(it.name, it.room, it.teacher, it.day, it.startSection, it.endSection, it.weekParity) }
            .values.forEach { occurrences ->
                val first = occurrences.first()
                require(sectionPeriod[first.startSection] == sectionPeriod[first.endSection]) {
                    "跨早/午/晚时段连堂无法用 Nexio 课表格式无损表达，拒绝上传"
                }
                val weeks = occurrences.map { it.week }.distinct().sorted()
                require(weeks.isNotEmpty())
                courses.add(JsonObject().apply {
                    addProperty("name", first.name); addProperty("classroom", first.room); addProperty("teacher", first.teacher)
                    addProperty("dayOfWeek", first.day)
                    // 课程用全天节次，times 中的节次则在早、中、晚各自从 1 开始。
                    addProperty("startSection", first.startSection); addProperty("endSection", first.endSection)
                    addProperty("isCustomTime", false); addProperty("customStartTime", ""); addProperty("customEndTime", "")
                    addProperty("colorRes", CourseColorPalette.argb(first.name))
                    addProperty("startWeek", weeks.first()); addProperty("endWeek", weeks.last())
                    addProperty("weekType", first.weekParity)
                    add("selectedWeeks", JsonArray().apply { weeks.forEach(::add) })
                })
            }
        require(courses.size() <= MAX_COURSES) { "课表超过 5000 门课程" }
        return gson.toJson(JsonObject().apply {
            addProperty("schedule_name", name)
            if (remarks.isNotBlank()) addProperty("schedule_remarks", remarks.trim())
            add("settings", JsonObject().apply {
                addProperty("class_start_time", start.toString().replace('-', '/')); addProperty("current_week", currentWeek)
                addProperty("total_weeks", totalWeeks)
                periods.forEach { addProperty("${it}_sections", counts.getValue(it)) }
                addProperty("smart_weekend", true); addProperty("show_non_current_week", true)
                add("teaching_week_reorganizations", emptyRules())
            })
            add("times", JsonObject().apply {
                periods.forEach { period -> add(period, JsonObject().apply {
                    timeMaps.getValue(period).forEach { (key, value) -> addProperty(key, value) }
                }) }
                add("section_names", JsonObject())
            })
            add("courses", courses); add("routines", JsonArray())
            add("holiday", JsonObject().apply {
                add("holiday_entries", JsonObject())
                for (key in exclusionKeys) add(key, JsonObject().apply {
                    addProperty("schema_version", 1); addProperty("enabled", false)
                    addProperty("startSection", 1); addProperty("endSection", 1)
                })
            })
        }).also { if (!allowEmpty) parseExchange(it) }
    }

    private val exclusionKeys = listOf("holiday_end_course_exclusion", "holiday_before_course_exclusion")

    private fun emptyRules() = JsonObject().apply {
        addProperty("schema_version", 1)
        add("rules", JsonArray())
    }

    internal fun parseExchange(document: String): ParsedSchedule = parse(document, exchange = true).also {
        require(it.courseCount > 0) { "空白课表仅供本地新建，不支持文件或个人云交换" }
        require(it.calendar.allWeek <= MAX_EXCHANGE_WEEKS) { "Nexio 仅支持 1–30 周，不能截断学期" }
    }

    /** 独立课表保留原始周次、备注与颜色；只导出已知交换字段，不透传任意附件字段。 */
    internal fun exportIndependent(schedule: ParsedSchedule): String {
        val source = McpJson.objectFrom(schedule.document, MAX_DOCUMENT_BYTES)
        val result = McpJson.objectFrom(export(schedule.calendar, schedule.blocks, schedule.name, schedule.remarks), MAX_DOCUMENT_BYTES)
        val keys = setOf("name", "classroom", "teacher", "dayOfWeek", "startSection", "endSection", "isCustomTime",
            "customStartTime", "customEndTime", "startWeek", "endWeek", "weekType", "selectedWeeks", "colorRes", "note", "weekNotes")
        result.add("courses", JsonArray().apply {
            source.getAsJsonArray("courses").forEach { course ->
                add(JsonObject().apply { for (key in keys) course.asJsonObject[key]?.let { add(key, it) } })
            }
        })
        for (key in listOf("smart_weekend", "show_non_current_week")) {
            val settings = source.getAsJsonObject("settings")
            if (settings.has(key)) result.getAsJsonObject("settings").addProperty(key, McpJson.bool(settings, key))
        }
        return result.toString().also { parseExchange(it) }
    }

    fun inspect(document: String): ScheduleShareInfo = parseExchange(document).let { ScheduleShareInfo(it.name, it.courseCount) }

    /** 旧本地课表仍能打开；交换时不能把损坏的扩展字段原样转发或让接收端静默截断。 */
    private fun validateExchangeFields(course: JsonObject, totalWeeks: Int) {
        if (course.has("colorRes")) require(McpJson.long(course, "colorRes") in Int.MIN_VALUE.toLong()..0xffffffffL) {
            "课程颜色超出 ARGB 范围"
        }
        for (key in listOf("customStartTime", "customEndTime")) {
            if (course[key]?.isJsonNull == false) {
                val value = McpJson.text(course, key, 5)
                require(value.isEmpty() || CLOCK.matches(value)) { "课程时间格式无效" }
            }
        }
        if (course.has("note")) McpJson.text(course, "note", MAX_NOTE_LENGTH)
        course["weekNotes"]?.let { notes ->
            require(notes.isJsonObject) { "按周备注必须为对象" }
            for (key in notes.asJsonObject.keySet()) {
                val week = key.toIntOrNull()
                require(week != null && week in 1..totalWeeks && key == week.toString()) { "按周备注的周次无效" }
                McpJson.text(notes.asJsonObject, key, MAX_NOTE_LENGTH)
            }
        }
    }

    internal fun parse(document: String, exchange: Boolean = false): ParsedSchedule {
        val root = McpJson.objectFrom(document, MAX_DOCUMENT_BYTES)
        val name = McpJson.text(root, "schedule_name", 128).trim().also { require(it.isNotEmpty()) }
        val remarks = root.get("schedule_remarks")?.let {
            require(it.isJsonPrimitive && it.asJsonPrimitive.isString) { "课表备注无效" }
            it.asString.trim().also { text -> require(text.length <= MAX_REMARKS_LENGTH) { "课表备注过长" } }
        }.orEmpty()
        val settings = root.getAsJsonObject("settings") ?: error("课表设置缺失")
        val courses = root.getAsJsonArray("courses") ?: error("课程列表缺失")
        require(courses.size() in (if (root.has("schedule_empty")) 0..MAX_COURSES else 1..MAX_COURSES)) {
            "课程列表为空或数量超限"
        }
        if (root.has("schedule_empty")) require(McpJson.bool(root, "schedule_empty") && courses.isEmpty()) {
            "空课表标记无效"
        }
        val start = LocalDate.parse(McpJson.text(settings, "class_start_time", 10).replace('/', '-'))
        require(start.dayOfWeek.value == 1 && start.year in 1970..2100) { "开学日期必须为有效周一" }
        val totalWeeks = McpJson.int(settings, "total_weeks", 1..60)
        if (exchange) {
            for (key in listOf("smart_weekend", "show_non_current_week")) {
                if (settings.has(key)) McpJson.bool(settings, key)
            }
            if (settings.has("first_day_of_week")) require(McpJson.int(settings, "first_day_of_week", 1..7) == 1) {
                "仅支持星期一为每周第一天的课表"
            }
        }
        val times = root.getAsJsonObject("times") ?: error("作息时间表缺失")
        val sectionNames = times["section_names"]
        require(sectionNames == null || sectionNames.isJsonNull ||
            (sectionNames.isJsonObject && sectionNames.asJsonObject.size() == 0)) {
            "暂不支持自定义节次名称"
        }
        periods.forEach { period ->
            val sections = sectionPeriod.filterValues { it == period }.keys
            require(McpJson.int(settings, "${period}_sections", 0..10) == sections.size) { "仅支持广科 4+4+2 节作息" }
            val map = times.getAsJsonObject(period) ?: error("作息时间段缺失")
            require(map.keySet() == sections.map { sectionRelative.getValue(it).toString() }.toSet()) { "作息节次不完整" }
            sections.forEach { section ->
                val slot = SchoolScheduleClock.slots[section - 1]
                require(McpJson.text(map, sectionRelative.getValue(section).toString(), 11) == "${slot.first}-${slot.second}") {
                    "该课表作息不同于广科；当前无法无损导入，请保留 JSON 使用原客户端"
                }
            }
        }
        require(!root.has("cloud_extensions")) { "暂不支持云端单日例外" }
        for (owner in listOf(root, settings)) {
            val rules = owner["teaching_week_reorganizations"]
            if (rules != null) {
                val empty = when {
                    rules.isJsonArray -> rules.asJsonArray.size() == 0
                    rules.isJsonObject -> McpJson.int(rules.asJsonObject, "schema_version", 1..1) == 1 &&
                        rules.asJsonObject.getAsJsonArray("rules")?.size() == 0
                    else -> false
                }
                require(empty) { "暂不支持教学周重组规则" }
            }
        }
        root["routines"]?.let { raw ->
            require(raw.isJsonArray && raw.asJsonArray.size() <= 1) { "暂不支持多套作息" }
            raw.asJsonArray.singleOrNull()?.let { routine ->
                val slots = periods.flatMap { period ->
                    times.getAsJsonObject(period).entrySet().map { (key, v) -> "${period}_$key" to v.asString }
                }.toMap()
                if (routine.isJsonObject) {
                    val item = routine.asJsonObject
                    val names = item["sectionNames"]
                    require(names == null || names.isJsonNull || (names.isJsonObject && names.asJsonObject.size() == 0)) {
                        "暂不支持自定义节次名称"
                    }
                    require(!item.has("quickTimeEnabled") || !McpJson.bool(item, "quickTimeEnabled")) { "暂不支持动态作息" }
                    val blocks = item["specialBlocks"]
                    require(blocks == null || blocks.isJsonNull || (blocks.isJsonArray && blocks.asJsonArray.size() == 0)) { "暂不支持特殊课程" }
                    require(item["sectionTimes"] == gson.toJsonTree(slots)) { "默认作息与广科时间不一致" }
                } else {
                    // 旧版 Nexio 把唯一的默认作息误写为字符串。仅识别无特殊课且时间完全相同的旧输出。
                    val value = routine.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString.orEmpty()
                    val prefix = "TimeRoutine(id=1, name=默认作息, effectiveMonth=1, effectiveDay=1, quickTimeEnabled=false,"
                    val suffix = ", sectionNames={}, specialBlocks=[])"
                    val entries = value.substringAfter(", sectionTimes={", "").substringBefore('}', "").split(", ")
                    require(value.startsWith(prefix) && value.endsWith("}$suffix") && value.count { it == '{' } == 2 &&
                        entries.size == slots.size && entries.toSet() == slots.map { (key, time) -> "$key=$time" }.toSet()) {
                        "无法确认旧作息，请从新版 Nexio 重新导出"
                    }
                }
            }
        }
        root["holiday"]?.let { holiday ->
            require(holiday.isJsonObject)
            holiday.asJsonObject.getAsJsonObject("holiday_entries")?.entrySet()?.forEach { (_, value) ->
                val entries = if (value.isJsonPrimitive && value.asJsonPrimitive.isString)
                    McpJson.objectFrom("{\"items\":${value.asString}}")["items"] else value
                require(entries.isJsonArray && entries.asJsonArray.size() == 0) { "暂不支持节假日/调休日历，拒绝有损导入" }
            }
            for (key in exclusionKeys) {
                val raw = holiday.asJsonObject[key] ?: continue
                require(raw.isJsonObject && McpJson.int(raw.asJsonObject, "schema_version", 1..1) == 1 &&
                    !McpJson.bool(raw.asJsonObject, "enabled")) { "暂不支持假期节次排除" }
                if (exchange) {
                    val first = McpJson.int(raw.asJsonObject, "startSection", 1..Int.MAX_VALUE)
                    McpJson.int(raw.asJsonObject, "endSection", first..Int.MAX_VALUE)
                }
            }
        }
        val blocks = mutableListOf<CourseBlock>()
        courses.forEach { element ->
            val course = element.asJsonObject
            if (exchange) validateExchangeFields(course, totalWeeks)
            val courseName = McpJson.text(course, "name", 256).also { require(it.isNotBlank()) }
            val day = McpJson.int(course, "dayOfWeek", 1..7)
            val first = McpJson.int(course, "startSection", 1..10)
            val last = McpJson.int(course, "endSection", first..10)
            require(sectionPeriod[first] == sectionPeriod[last]) { "暂不支持跨早/午/晚连堂" }
            val selected = if (course.has("selectedWeeks")) course.getAsJsonArray("selectedWeeks") else JsonArray()
            val weeks = selected.map { McpJson.int(JsonObject().apply { add("week", it) }, "week", 1..totalWeeks) }
            require(weeks.distinct().size == weeks.size) { "指定周次重复" }
            // Nexio 允许只给出 selectedWeeks，或仅给出完整的区间和单双周三元组。
            if (weeks.isNotEmpty() && !course.has("startWeek") && !course.has("endWeek") && !course.has("weekType")) {
                course.addProperty("startWeek", weeks.min()); course.addProperty("endWeek", weeks.max())
                course.addProperty("weekType", 0)
            }
            val firstWeek = McpJson.int(course, "startWeek", 1..totalWeeks)
            val lastWeek = McpJson.int(course, "endWeek", firstWeek..totalWeeks)
            val parity = McpJson.int(course, "weekType", 0..2)
            require(!course.has("isCustomTime") || !McpJson.bool(course, "isCustomTime")) { "暂不支持自定义时间课程" }
            require(!course.has("_occurrence_date") && !course.has("_cancelled_dates")) { "暂不支持单日例外" }
            if (!course.has("selectedWeeks")) course.add("selectedWeeks", selected)
            val active = weeks.ifEmpty { (firstWeek..lastWeek).filter { parity == 0 || it % 2 == parity % 2 } }
            require(active.isNotEmpty() && blocks.size + active.size <= 20_000) { "展开课程超出限制" }
            val room = if (course.has("classroom")) McpJson.text(course, "classroom", 512) else ""
            val teacher = if (course.has("teacher")) McpJson.text(course, "teacher", 256) else ""
            active.forEach { week -> blocks += CourseBlock(week, day, first, last, courseName, room, teacher,
                start.plusDays((week - 1L) * 7 + day - 1L).toString(), parity) }
        }
        // Nexio 按开学日期计算当前周，历史或未来学期会落在学期范围之外。
        val current = if (settings.has("current_week")) McpJson.int(settings, "current_week", Int.MIN_VALUE..Int.MAX_VALUE).coerceIn(1, totalWeeks) else 1
        return ParsedSchedule(name, remarks, CalendarInfo(current, totalWeeks, start.toString(), start.year.toString(), "云端"),
            blocks.distinct(), courses.size(), root.toString())
    }
    private fun inferredStart(blocks: List<CourseBlock>): LocalDate {
        val block = blocks.firstOrNull { it.date.isNotBlank() } ?: error("课表没有校历开学日或可核验课程日期，拒绝导出")
        val date = requireNotNull(SchoolScheduleClock.parseDate(block.date)) { "课程日期无效" }
        require(block.day in 1..7 && block.week > 0)
        return date.minusDays((block.day - 1).toLong()).minusWeeks((block.week - 1).toLong())
    }

    internal data class ParsedSchedule(
        val name: String,
        val remarks: String,
        val calendar: CalendarInfo,
        val blocks: List<CourseBlock>,
        val courseCount: Int,
        val document: String,
    )
    data class ScheduleShareInfo(val name: String, val courseCount: Int)

    internal fun createEmpty(name: String, remarks: String, calendar: CalendarInfo): String = exportDocument(
        calendar = calendar,
        blocks = emptyList(),
        name = name,
        remarks = remarks,
        allowEmpty = true,
    ).let { document ->
        val root = McpJson.objectFrom(document)
        root.addProperty("schedule_empty", true)
        root.toString()
    }

    internal fun withMetadata(document: String, name: String, remarks: String): String {
        require(name.isNotBlank() && name.length <= 128)
        require(remarks.length <= MAX_REMARKS_LENGTH) { "课表备注过长" }
        return McpJson.objectFrom(document, MAX_DOCUMENT_BYTES).apply {
            addProperty("schedule_name", name.trim())
            if (remarks.isBlank()) remove("schedule_remarks") else addProperty("schedule_remarks", remarks.trim())
        }.toString()
    }

    internal const val MAX_EXCHANGE_WEEKS = 30
    internal const val MAX_DOCUMENT_BYTES = 2 * 1024 * 1024
    internal const val MAX_REMARKS_LENGTH = 1000
    private const val MAX_COURSES = 5000
    private const val MAX_NOTE_LENGTH = 50
    private val CLOCK = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
}
