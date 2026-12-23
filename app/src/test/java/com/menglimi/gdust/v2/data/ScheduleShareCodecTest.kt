package com.menglimi.gdust.v2.data

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleShareCodecTest {
    @Test fun fileExportMatchesNexioAndNeverIncludesApplicationBackupFields() {
        val gson = com.google.gson.Gson()
        val calendar = CalendarInfo(2, 16, "2026-09-07 00:00:00", "2026", "1")
        val lesson = block(2, 7, 9, 10, date = "2026-09-20")
        val snapshot = mutableMapOf(
            "schedule_source" to "zf_term", "calendar" to gson.toJson(calendar), "blocks" to gson.toJson(listOf(lesson)),
            "todos" to "不应导出", "power" to "不应导出", "samples" to "不应导出", "theme_mode" to "DARK",
        )
        val exported = ScheduleShareCodec.exportSnapshot(snapshot)
        val root = JsonParser.parseString(exported).asJsonObject
        assertEquals(setOf("schedule_name", "settings", "times", "courses", "routines", "holiday"), root.keySet())
        val settings = root.getAsJsonObject("settings")
        assertEquals("2026/09/07", settings["class_start_time"].asString)
        assertEquals(JsonParser.parseString("""{"schema_version":1,"rules":[]}"""), settings["teaching_week_reorganizations"])
        val reference = JsonParser.parseString(requireNotNull(javaClass.getResource("/nexio-share.json")).readText()).asJsonObject
        assertEquals(reference["times"], root["times"])
        assertEquals(reference["holiday"], root["holiday"])
        assertEquals(reference.getAsJsonArray("courses")[0].asJsonObject.keySet(), root.getAsJsonArray("courses").single().asJsonObject.keySet())
        assertEquals(listOf(lesson), ScheduleShareCodec.parseExchange(exported).blocks)
        for (source in listOf("portal_week", "legacy", "unknown")) {
            assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.exportSnapshot(snapshot + ("schedule_source" to source)) }
        }
        val library = ScheduleLibrary({ snapshot[ScheduleLibrary.KEY] }, { snapshot[ScheduleLibrary.KEY] = it })
        library.import(reference.toString(), 0, origin = IndependentScheduleOrigin.FILE_IMPORT)
        val independent = JsonParser.parseString(ScheduleShareCodec.exportSnapshot(snapshot)).asJsonObject
        assertEquals(reference["courses"], independent["courses"])
        library.select(ScheduleCatalog.SCHOOL)
        assertEquals(exported, ScheduleShareCodec.exportSnapshot(snapshot))
    }

    @Test fun oldGdustRulesAreNormalizedWhenReexportingAnIndependentSchedule() {
        val root = JsonParser.parseString(requireNotNull(javaClass.getResource("/nexio-share.json")).readText()).asJsonObject
        val settings = root.getAsJsonObject("settings")
        settings.addProperty("class_start_time", "2026-09-07")
        settings.add("teaching_week_reorganizations", com.google.gson.JsonArray())
        val parsed = ScheduleShareCodec.parseExchange(root.toString())
        val result = JsonParser.parseString(ScheduleShareCodec.exportIndependent(parsed)).asJsonObject
        val output = result.getAsJsonObject("settings")
        assertEquals("2026/09/07", output["class_start_time"].asString)
        assertEquals(JsonParser.parseString("""{"schema_version":1,"rules":[]}"""), output["teaching_week_reorganizations"])
        settings.add("teaching_week_reorganizations", JsonParser.parseString("""{"schema_version":1,"rules":[{}]}"""))
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
    }

    @Test fun nexioWeekFormsPreserveSparseWeeksAndParity() {
        val root = JsonParser.parseString(requireNotNull(javaClass.getResource("/nexio-share.json")).readText()).asJsonObject
        val courses = root.getAsJsonArray("courses")
        val first = courses[0].asJsonObject
        for (key in listOf("startWeek", "endWeek", "weekType")) first.remove(key)
        first.add("selectedWeeks", JsonParser.parseString("[1, 3, 7]"))
        val second = courses[1].asJsonObject
        second.remove("selectedWeeks")
        second.addProperty("endWeek", 6)
        val imported = ScheduleShareCodec.parseExchange(root.toString())
        assertEquals(listOf(1, 3, 7, 2, 4, 6), imported.blocks.map { it.week })
        val exported = ScheduleShareCodec.exportIndependent(imported)
        assertEquals(imported.blocks, ScheduleShareCodec.parseExchange(exported).blocks)
        first.addProperty("startWeek", 1)
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
    }

    @Test fun exportUsesNexioGlobalSectionsAndPeriodRelativeTimes() {
        val calendar = CalendarInfo(week = 3, allWeek = 4, startDate = "2026-09-07", year = "2026", semester = "1")
        val blocks = listOf(
            block(week = 1, day = 1, start = 5, end = 6, name = "数学", date = "2026-09-07"),
            block(week = 3, day = 1, start = 5, end = 6, name = "数学", date = "2026-09-21"),
        )
        val root = JsonParser.parseString(ScheduleShareCodec.export(calendar, blocks)).asJsonObject
        val course = root.getAsJsonArray("courses").single().asJsonObject
        assertEquals(5, course.get("startSection").asInt)
        assertEquals(6, course.get("endSection").asInt)
        assertEquals(listOf(1, 3), course.getAsJsonArray("selectedWeeks").map { it.asInt })
        val time = root.getAsJsonObject("times").getAsJsonObject("afternoon")
        assertEquals("14:40-15:25", time.get("1").asString)
        assertEquals("15:30-16:15", time.get("2").asString)
    }

    @Test fun exportKeepsScheduleNameAndRemarksForCrossAppFiles() {
        val root = JsonParser.parseString(
            ScheduleShareCodec.export(
                CalendarInfo(1, 4, "2026-09-07", "2026", "1"),
                listOf(block(1, 1, 1, 1, date = "2026-09-07")),
                name = "我的独立课表",
                remarks = "跨 App 导入",
            ),
        ).asJsonObject
        assertEquals("我的独立课表", root.get("schedule_name").asString)
        assertEquals("跨 App 导入", root.get("schedule_remarks").asString)
    }

    @Test fun exportRejectsDateWeekMismatchAndCloudSingleDayExceptions() {
        val calendar = CalendarInfo(week = 3, allWeek = 4, startDate = "2026-09-07", year = "2026", semester = "1")
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.export(calendar, listOf(block(week = 3, day = 1, start = 1, end = 1, date = "2026-09-14")))
        }
        val cloudException = ScheduleShareCodec.export(calendar, listOf(
            block(week = 1, day = 1, start = 1, end = 1, date = "2026-09-07"),
        ))
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.inspect(cloudException.replace("\"routines\":[]", "\"cloud_extensions\":{},\"routines\":[]"))
        }
    }

    @Test fun inspectRejectsEmptyOutOfRangeAndCrossPeriodCourse() {
        val valid = ScheduleShareCodec.export(
            CalendarInfo(1, 4, "2026-09-07", "2026", "1"), listOf(block(1, 1, 1, 1, date = "2026-09-07")))
        val root = JsonParser.parseString(valid).asJsonObject
        assertEquals(1, ScheduleShareCodec.inspect(valid).courseCount)
        val empty = root.deepCopy().apply { add("courses", com.google.gson.JsonArray()) }
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.inspect(empty.toString()) }
        val cross = root.deepCopy().apply {
            val course = getAsJsonArray("courses")[0].asJsonObject
            course.addProperty("startSection", 4); course.addProperty("endSection", 5)
            course.addProperty("isCustomTime", true)
        }
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.inspect(cross.toString()) }
    }

    @Test fun localEmptyScheduleAndRemarksRoundTripButCannotBeSharedToCloud() {
        val calendar = CalendarInfo(2, 16, "2026-09-07", "2026", "自定义")
        val document = ScheduleShareCodec.createEmpty("辅修课表", "每周三与五上课", calendar)
        val parsed = ScheduleShareCodec.parse(document)
        assertEquals("辅修课表", parsed.name)
        assertEquals("每周三与五上课", parsed.remarks)
        assertEquals(calendar.startDate, parsed.calendar.startDate)
        assertEquals(0, parsed.courseCount)
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.inspect(document) }
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.export(calendar, emptyList(), "非法空表")
        }
        val unmarked = JsonParser.parseString(document).asJsonObject.apply { remove("schedule_empty") }
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parse(unmarked.toString()) }
    }

    @Test fun metadataEditKeepsOriginalCoursesAndRejectsOversizedRemarks() {
        val original = ScheduleShareCodec.export(
            CalendarInfo(1, 4, "2026-09-07", "2026", "1"),
            listOf(block(1, 1, 1, 1, date = "2026-09-07")),
        )
        val edited = ScheduleShareCodec.withMetadata(original, "新名称", "备注")
        val parsed = ScheduleShareCodec.parse(edited)
        assertEquals("新名称", parsed.name)
        assertEquals("备注", parsed.remarks)
        assertEquals(1, parsed.courseCount)
        assertEquals("示例课程", parsed.blocks.single().name)
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.withMetadata(original, "新名称", "x".repeat(ScheduleShareCodec.MAX_REMARKS_LENGTH + 1))
        }
    }

    @Test fun exchangeKeepsMetadataParityAndSparseDates() {
        val cal = CalendarInfo(1, 30, "2026-09-07", "2026", "1")
        val odd = block(1, 1, 5, 6, date = "2026-09-07").copy(weekParity = 1)
        val even = odd.copy(week = 2, date = "2026-09-14", weekParity = 2)
        val original = ScheduleShareCodec.export(cal, listOf(odd, even), "合成课表", "课表备注")
        val root = JsonParser.parseString(original).asJsonObject
        val rules = root.getAsJsonObject("settings").getAsJsonObject("teaching_week_reorganizations")
        assertEquals(1, rules["schema_version"].asInt)
        assertEquals(0, rules.getAsJsonArray("rules").size())
        assertEquals(listOf(odd, even), ScheduleShareCodec.parseExchange(original).blocks)
        val course = root.getAsJsonArray("courses")[0].asJsonObject.apply {
            addProperty("colorRes", 4282668390L)
            addProperty("note", "课程备注")
            add("weekNotes", JsonParser.parseString("""{"1":"周备注"}"""))
            addProperty("unrelated", "不应透传")
        }
        var saved: String? = null
        val library = ScheduleLibrary({ saved }, { saved = it })
        library.import(root.toString(), 0, origin = IndependentScheduleOrigin.FILE_IMPORT)
        val selected = ScheduleLibrary({ saved }, { error("只读") }).snapshot().selected!!
        val out = JsonParser.parseString(ScheduleShareCodec.exportIndependent(selected.schedule)).asJsonObject
        course.remove("unrelated")
        assertEquals(course, out.getAsJsonArray("courses")[0])
        assertEquals("课表备注", out["schedule_remarks"].asString)
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.export(cal.copy(allWeek = 31), listOf(odd)) }
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.export(cal, listOf(odd.copy(name = " "))) }
        assertEquals(60, ScheduleShareCodec.parse(ScheduleShareCodec.createEmpty("本地", "", cal.copy(allWeek = 60))).calendar.allWeek)
    }

    @Test fun exchangeRefusesMetadataThatNexioWouldDropOrTruncate() {
        val text = requireNotNull(javaClass.getResource("/nexio-share.json")).readText()
        val invalid = listOf(
            "colorRes" to "1.5", "colorRes" to "4294967296", "colorRes" to "{}",
            "note" to "false", "note" to "\"${"字".repeat(51)}\"",
            "weekNotes" to "[]", "weekNotes" to """{"01":"重复"}""", "weekNotes" to """{"17":"越界"}""",
            "weekNotes" to """{"1":{"附加字段":true}}""", "weekNotes" to """{"1":"${"字".repeat(51)}"}""",
            "customStartTime" to "{}", "customEndTime" to "\"25:00\"",
        )
        for ((key, raw) in invalid) {
            val root = JsonParser.parseString(text).asJsonObject
            root.getAsJsonArray("courses")[0].asJsonObject.add(key, JsonParser.parseString(raw))
            val document = root.toString()
            assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(document) }
            val oldLocal = ScheduleShareCodec.parse(document)
            assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.exportIndependent(oldLocal) }
        }
        val root = JsonParser.parseString(text).asJsonObject
        root.getAsJsonArray("courses")[0].asJsonObject.addProperty("note", "字".repeat(50))
        root.getAsJsonObject("settings").addProperty("current_week", -350)
        assertEquals(1, ScheduleShareCodec.parseExchange(root.toString()).calendar.week)
    }

    @Test fun originalNexioFileCanBeSavedAndReexportedWithoutItsStringRoutine() {
        val input = requireNotNull(javaClass.getResource("/nexio-original.json")).readText()
        val root = JsonParser.parseString(input).asJsonObject
        val routine = root.getAsJsonArray("routines").single().asString
        val output = ScheduleShareCodec.exportIndependent(ScheduleShareCodec.parseExchange(input))
        val exported = JsonParser.parseString(output).asJsonObject
        for (key in listOf("schedule_name", "settings", "courses", "times", "holiday")) assertEquals(key, root[key], exported[key])
        assertTrue(exported.getAsJsonArray("routines").isEmpty())
        val entries = routine.substringAfter("sectionTimes={").substringBefore('}')
        val reversed = entries.split(", ").reversed().joinToString(", ")
        assertEquals(2, ScheduleShareCodec.parseExchange(input.replace(entries, reversed)).courseCount)
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.parseExchange(input.replace("morning_1=08:30", "morning_1=08:31"))
        }
    }

    @Test fun nexioFileFromSqliteSurvivesPreviewSaveAndReload() {
        val input = requireNotNull(javaClass.getResourceAsStream("/nexio-share.json")).use { decodeIncomingText(it.readBytes()) }
        val file = IncomingFile("分享.json", "application/json", textContent = input, sizeBytes = input.toByteArray().size.toLong())
        val plan = inspectImportFile(file).plan as FileImportPlan.Schedule
        var saved: String? = null
        ScheduleLibrary({ saved }, { saved = it }).import(plan.document, 0, origin = IndependentScheduleOrigin.FILE_IMPORT)
        val restored = ScheduleLibrary({ saved }, { error("只读") }).snapshot().selected!!.schedule
        assertEquals(2, restored.courseCount)
        assertEquals(listOf("2026-09-07", "2026-09-20", "2026-09-21"), restored.blocks.map { it.date }.sorted())
        assertEquals("合成备注", restored.remarks)
        val output = JsonParser.parseString(ScheduleShareCodec.exportIndependent(restored)).asJsonObject
        assertEquals(JsonParser.parseString(input).asJsonObject["courses"], output["courses"])
    }

    @Test fun realFileDefaultsAreInertButEffectiveRulesAreNot() {
        val cal = CalendarInfo(1, 16, "2026-09-07", "2026", "1")
        val b = block(1, 1, 1, 2, date = "2026-09-07")
        val text = ScheduleShareCodec.export(cal, List(600) { b.copy(name = "课程$it") })
        assertTrue(text.length > MAX_INCOMING_TEXT_CHARS)
        assertEquals(text, decodeIncomingText(text.toByteArray()))
        val root = JsonParser.parseString(text).asJsonObject
        val slots = com.google.gson.JsonObject()
        for (period in listOf("morning", "afternoon", "evening")) {
            root.getAsJsonObject("times").getAsJsonObject(period).entrySet().forEach { (key, v) -> slots.add("${period}_$key", v) }
        }
        val routine = com.google.gson.JsonObject().apply { add("sectionTimes", slots) }
        val exclusion = JsonParser.parseString("""{"schema_version":1,"enabled":false,"startSection":1,"endSection":1}""").asJsonObject
        root.getAsJsonObject("holiday").add("holiday_end_course_exclusion", exclusion)
        root.getAsJsonArray("routines").add(routine)
        assertEquals(600, ScheduleShareCodec.parseExchange(root.toString()).courseCount)
        exclusion.addProperty("enabled", true)
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
        exclusion.addProperty("enabled", false)
        routine.add("sectionNames", JsonParser.parseString("""{"morning_1":"自定义节名"}"""))
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
        routine.remove("sectionNames")
        val sectionNames = root.getAsJsonObject("times").getAsJsonObject("section_names")
        sectionNames.addProperty("morning_1", "自定义节名")
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
        sectionNames.remove("morning_1")
        slots.addProperty("morning_1", "09:00-09:45")
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parseExchange(root.toString()) }
        val empty = ScheduleShareCodec.createEmpty("空表", "", cal)
        assertTrue(inspectImportFile(IncomingFile("a.json", "application/json", textContent = empty, sizeBytes = 123)).plan == null)
    }

    @Test fun rejectsMoreThanSupportedAcademicWeeks() {
        assertThrows(IllegalArgumentException::class.java) {
            ScheduleShareCodec.export(CalendarInfo(1, 61, "2026-09-07", "2026", "1"), listOf(block(1, 1, 1, 1)))
        }
    }

    private fun block(
        week: Int, day: Int, start: Int, end: Int, name: String = "示例课程", date: String = "",
    ) = CourseBlock(week, day, start, end, name, "示例教室", "示例教师", date)
}
