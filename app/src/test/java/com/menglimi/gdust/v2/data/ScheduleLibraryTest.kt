package com.menglimi.gdust.v2.data

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class ScheduleLibraryTest {
    @Test fun fileImportPreservesSourceWhenRestoringAndKeepsCloudDefault() {
        var stored: String? = null
        val library = ScheduleLibrary({ stored }, { stored = it })
        val cloud = library.import(document("云课表"), 1)
        val file = library.import(document("文件课表"), 0, origin = IndependentScheduleOrigin.FILE_IMPORT)
        val restored = ScheduleLibrary({ stored }, { stored = it }).snapshot()
        assertEquals(IndependentScheduleOrigin.FILE_IMPORT, restored.selected?.origin)
        assertEquals(file.id, restored.selectedId)
        assertEquals(IndependentScheduleOrigin.CLOUD_IMPORT, restored.schedules.first { it.id == cloud.id }.origin)
    }
    @Test fun importingUsesOneAtomicWriteAndKeepsEveryExistingSchedule() {
        val cache = mutableMapOf("blocks" to "original-school-blocks", "calendar" to "original-school-calendar")
        var writes = 0
        val library = ScheduleLibrary({ cache[ScheduleLibrary.KEY] }, { cache[ScheduleLibrary.KEY] = it; writes++ })
        val first = library.import(document("学校课表"), 1, 10)
        assertEquals("学校课表 · 2", first.name)
        assertEquals(1, writes)
        assertEquals(first.id, library.snapshot().selectedId)
        val second = library.import(document("学校课表"), 2, 20)
        assertEquals("学校课表 · 3", second.name)
        assertEquals(2, library.snapshot().schedules.size)
        assertEquals("original-school-blocks", cache["blocks"])
        cache["blocks"] = "new-school-sync"
        assertEquals(second.id, library.snapshot().selectedId)
        library.select(ScheduleCatalog.SCHOOL)
        assertEquals(2, library.snapshot().schedules.size)
        library.select(first.id)
        assertEquals(first.id, library.snapshot().selectedId)
        assertEquals("new-school-sync", cache["blocks"])
    }

    @Test fun invalidImportOrCorruptCatalogNeverWrites() {
        var stored: String? = null
        var writes = 0
        val library = ScheduleLibrary({ stored }, { stored = it; writes++ })
        assertThrows(Exception::class.java) { library.import("{}", 1) }
        assertThrows(Exception::class.java) { library.import(document(), -1) }
        assertEquals(0, writes)
        stored = "{broken"
        assertThrows(Exception::class.java) { library.import(document(), 1) }
        assertEquals("{broken", stored)
        assertEquals(0, writes)
    }

    @Test fun failedPersistenceLeavesPreviousSelectionAndDocumentIntact() {
        var stored: String? = null
        var fail = false
        val library = ScheduleLibrary({ stored }, { if (fail) error("synthetic-write-failure"); stored = it })
        val first = library.import(document(), 1)
        val before = stored
        fail = true
        assertThrows(IllegalStateException::class.java) { library.import(document(), 2) }
        assertEquals(before, stored)
        assertEquals(first.id, library.snapshot().selectedId)
    }

    @Test fun createAndEditKeepNameRemarksAndOnlyTouchIndependentCatalog() {
        val cache = mutableMapOf("blocks" to "school-blocks", "calendar" to "school-calendar")
        val library = ScheduleLibrary({ cache[ScheduleLibrary.KEY] }, { cache[ScheduleLibrary.KEY] = it })
        val calendar = CalendarInfo(1, 16, "2026-09-07", "2026", "custom")
        val created = library.create("辅修", "仅周三上课", calendar, now = 10)
        assertEquals(IndependentScheduleOrigin.LOCAL, created.origin)
        assertEquals("仅周三上课", created.schedule.remarks)
        assertEquals(0, created.schedule.courseCount)
        assertEquals(created.id, library.snapshot().selectedId)
        assertEquals("school-blocks", cache["blocks"])
        assertEquals("school-calendar", cache["calendar"])
        val restored = ScheduleLibrary({ cache[ScheduleLibrary.KEY] }, { cache[ScheduleLibrary.KEY] = it }).snapshot()
        assertEquals(IndependentScheduleOrigin.LOCAL, restored.selected?.origin)
        assertEquals(created.schedule.document, restored.selected?.schedule?.document)

        val updated = library.update(created.id, "第二专业", "周三与周五", now = 20)
        assertEquals("第二专业", updated.name)
        assertEquals("第二专业", updated.schedule.name)
        assertEquals("周三与周五", updated.schedule.remarks)
        assertEquals(IndependentScheduleOrigin.LOCAL, library.snapshot().selected?.origin)
        assertEquals(calendar.startDate, updated.schedule.calendar.startDate)
    }

    @Test fun duplicateNamesAreSuffixedForNewAndEditedSchedules() {
        var stored: String? = null
        val library = ScheduleLibrary({ stored }, { stored = it })
        val calendar = CalendarInfo(1, 16, "2026-09-07", "2026", "custom")
        val first = library.create("辅修", "", calendar)
        val second = library.create("辅修", "", calendar)
        assertEquals("辅修", first.name)
        assertEquals("辅修 · 2", second.name)
        val renamed = library.update(second.id, "辅修", "memo")
        assertEquals("辅修 · 2", renamed.name)
        assertEquals("辅修 · 2", renamed.schedule.name)
    }

    @Test fun legacyCatalogWithoutOriginStillLoadsAsCloudImport() {
        var stored: String? = null
        val library = ScheduleLibrary({ stored }, { stored = it })
        val imported = library.import(document("旧版云课表"), revision = 4)
        val legacy = JsonParser.parseString(requireNotNull(stored)).asJsonObject.apply {
            getAsJsonArray("schedules")[0].asJsonObject.remove("origin")
        }.toString()
        val restored = ScheduleLibrary({ legacy }, { stored = it }).snapshot().schedules.single()
        assertEquals(imported.id, restored.id)
        assertEquals(IndependentScheduleOrigin.CLOUD_IMPORT, restored.origin)
    }

    @Test fun deletingIndependentSchedulesFallsBackToSchoolAndNeverTouchesSchoolSnapshot() {
        val cache = mutableMapOf("blocks" to "original-school-blocks", "calendar" to "original-school-calendar")
        val library = ScheduleLibrary({ cache[ScheduleLibrary.KEY] }, { cache[ScheduleLibrary.KEY] = it })
        val first = library.create("第一张", "", CalendarInfo(1, 16, "2026-09-07", "2026", "custom"))
        val second = library.create("第二张", "", CalendarInfo(1, 16, "2026-09-07", "2026", "custom"))
        library.select(first.id)
        library.delete(first.id)
        assertEquals(ScheduleCatalog.SCHOOL, library.snapshot().selectedId)
        assertEquals(listOf(second.id), library.snapshot().schedules.map { it.id })
        assertEquals("original-school-blocks", cache["blocks"])
        assertEquals("original-school-calendar", cache["calendar"])
    }

    @Test fun schoolScheduleCannotBeEditedOrDeletedAndCloudImportKeepsOrigin() {
        var stored: String? = null
        val library = ScheduleLibrary({ stored }, { stored = it })
        val calendar = CalendarInfo(1, 16, "2026-09-07", "2026", "custom")
        assertThrows(IllegalArgumentException::class.java) { library.update(ScheduleCatalog.SCHOOL, "new", "") }
        assertThrows(IllegalArgumentException::class.java) { library.delete(ScheduleCatalog.SCHOOL) }
        val imported = library.import(document("云端课表"), 7)
        assertEquals(IndependentScheduleOrigin.CLOUD_IMPORT, imported.origin)
        assertEquals("云端课表", imported.schedule.name)
        assertEquals(1, imported.schedule.courseCount)
        assertThrows(IllegalArgumentException::class.java) { library.import(
            ScheduleShareCodec.createEmpty("空表", "", calendar), revision = 8,
        ) }
        assertThrows(IllegalArgumentException::class.java) { library.create("", "", calendar) }
        assertThrows(IllegalArgumentException::class.java) {
            library.create("本地", "x".repeat(ScheduleShareCodec.MAX_REMARKS_LENGTH + 1), calendar)
        }
    }

    @Test fun catalogSnapshotParsesOnlySelectedScheduleAndCachesItsParsedValue() {
        val firstId = "first"
        val secondId = "second"
        var stored: String? = catalog(
            firstId,
            Triple(firstId, "第一张", document("第一张")),
            Triple(secondId, "第二张", document("第二张")),
        )
        var parses = 0
        var writes = 0
        val library = ScheduleLibrary(
            read = { stored },
            write = { stored = it; writes++ },
            parseSchedule = { parses++; ScheduleShareCodec.parse(it) },
        )

        val snapshot = library.snapshot()
        assertEquals(1, parses)
        assertEquals(listOf(firstId, secondId), snapshot.schedules.map { it.id })
        assertEquals("第一张", snapshot.schedules.first().schedule.name)
        assertEquals(1, parses)
        assertEquals("第一张", snapshot.schedules.first().schedule.name)
        assertEquals(1, parses)

        library.select(secondId)
        assertEquals(2, parses)
        assertEquals(1, writes)
        assertEquals(secondId, library.snapshot().selectedId)
        assertEquals(2, parses)
    }

    @Test fun corruptUnselectedScheduleIsRejectedOnSelectionWithoutChangingCatalog() {
        val badId = "corrupt"
        var stored: String? = catalog(
            ScheduleCatalog.SCHOOL,
            Triple(badId, "损坏课表", "not-json"),
            Triple("valid", "有效课表", document("有效课表")),
        )
        val before = stored
        var writes = 0
        val library = ScheduleLibrary({ stored }, { stored = it; writes++ })

        assertEquals(ScheduleCatalog.SCHOOL, library.snapshot().selectedId)
        assertThrows(Exception::class.java) { library.select(badId) }

        assertEquals(before, stored)
        assertEquals(0, writes)
    }

    @Test fun selectedWeeksTakePrecedenceAndOriginalMetadataSurvives() {
        val root = JsonParser.parseString(document()).asJsonObject
        val course = root.getAsJsonArray("courses")[0].asJsonObject
        course.addProperty("weekType", 2)
        course.addProperty("startWeek", 2)
        course.addProperty("endWeek", 4)
        course.addProperty("note", "synthetic-note")
        val parsed = ScheduleShareCodec.parse(root.toString())
        assertEquals(listOf(1), parsed.blocks.map { it.week })
        assertEquals("synthetic-note", JsonParser.parseString(parsed.document).asJsonObject.getAsJsonArray("courses")[0].asJsonObject["note"].asString)
        course.addProperty("startSection", 1.5)
        assertThrows(IllegalArgumentException::class.java) { ScheduleShareCodec.parse(root.toString()) }
    }

    private fun catalog(selectedId: String, vararg schedules: Triple<String, String, String>): String =
        com.google.gson.JsonObject().apply {
            addProperty("version", 1)
            addProperty("selectedId", selectedId)
            add("schedules", com.google.gson.JsonArray().apply {
                schedules.forEach { (id, name, document) ->
                    add(com.google.gson.JsonObject().apply {
                        addProperty("id", id)
                        addProperty("name", name)
                        addProperty("revision", 0)
                        addProperty("savedAt", 1)
                        addProperty("document", document)
                        addProperty("origin", IndependentScheduleOrigin.LOCAL.name)
                    })
                }
            })
        }.toString()

    private fun document(name: String = "Synthetic") = ScheduleShareCodec.export(CalendarInfo(1, 4, "2026-09-07", "2026", "1"),
        listOf(CourseBlock(1, 1, 1, 1, "Synthetic", "Room", "Teacher", "2026-09-07")), name)
}
