package com.menglimi.gdust.v2.data

import java.io.File
import okhttp3.FormBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GdustTimetablePackTest {
    private val calendar = CalendarInfo(
        week = 4,
        allWeek = 16,
        startDate = "2026-09-07",
        year = "2026",
        semester = "3",
    )
    private val packText by lazy { GdustTimetablePackFixtures.readBundledJson() }
    private val pack by lazy { GdustTimetablePack.parse(packText) }

    @Test
    fun bundledPackBuildsOnlyTheDeclaredGdustPostRequest() {
        val base = TeachingEndpoints.bases.first()
        val request = pack.buildRequest(base, calendar)
        val form = request.body as FormBody

        assertEquals("POST", request.method)
        assertEquals("xskbcx_cxXsgrkb.html", request.url.pathSegments.last())
        assertEquals("N2151", request.url.queryParameter("gnmkdm"))
        assertEquals("XMLHttpRequest", request.header("X-Requested-With"))
        assertEquals("application/json, text/javascript, */*; q=0.01", request.header("Accept"))
        assertEquals("$base/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151", request.header("Referer"))
        assertEquals(
            mapOf("xnm" to "2026", "xqm" to "3", "kzlx" to "ck", "xsdm" to "", "kclbdm" to ""),
            (0 until form.size).associate { form.name(it) to form.value(it) },
        )
        assertTrue(pack.allowsRequest(base, request.url))
    }

    @Test
    fun parserIgnoresUnsupportedRecordCapabilitiesInNewerPackVersions() {
        val newerPack = packText.replace(
            "\"capabilities\": [",
            "\"capabilities\": [{\"id\":\"grades\",\"kind\":\"records\"},",
        )
        val parsed = GdustTimetablePack.parse(newerPack)
        assertEquals("1.2.0", parsed.version)
    }

    @Test
    fun timetableRowsMapToExistingCourseModel() {
        val blocks = pack.parseSchedule(
            """{"kbList":[{"kcmc":"离散数学","xm":"李老师","cdmc":"东区 A101","jcs":"3-4节","xqj":"2","zcd":"1-2周"}]}""",
            calendar,
        )

        assertEquals(listOf(1, 2), blocks.map { it.week })
        assertTrue(blocks.all { it.name == "离散数学" })
        assertTrue(blocks.all { it.teacher == "李老师" })
        assertTrue(blocks.all { it.room == "东区 A101" })
        assertTrue(blocks.all { it.day == 2 && it.startSection == 3 && it.endSection == 4 })
    }

    @Test
    fun timetableRowsPreserveCoursesWithBlankTeacherOrRoom() {
        val blocks = pack.parseSchedule(
            """{"kbList":[
                {"kcmc":"线上通识课","xm":"","cdmc":"","jcs":"5-6节","xqj":"3","zcd":"1-2周"},
                {"kcmc":"体育实践","xm":"王老师","cdmc":"","jcs":"7-8节","xqj":"4","zcd":"1周"},
                {"kcmc":"","xm":"无效行","cdmc":"东区","jcs":"1-2节","xqj":"1","zcd":"1周"}
            ]}""",
            calendar,
        )

        assertEquals(3, blocks.size)
        val online = blocks.filter { it.name == "线上通识课" }
        assertEquals(listOf(1, 2), online.map { it.week })
        assertTrue(online.all { it.teacher.isEmpty() && it.room.isEmpty() })
        val pe = blocks.single { it.name == "体育实践" }
        assertEquals("王老师", pe.teacher)
        assertEquals("", pe.room)
    }

    @Test
    fun packAndScheduleRejectUnsupportedDataAndUrls() {
        val base = TeachingEndpoints.bases.first()
        val request = pack.buildRequest(base, calendar)
        val invalidText = packText.replace("\"method\": \"POST\"", "\"method\": \"GET\"")
        assertThrows(IllegalArgumentException::class.java) { GdustTimetablePack.parse(invalidText) }
        assertThrows(IllegalArgumentException::class.java) {
            pack.parseSchedule("""{"kbList":[{"kcmc":"超节次","xm":"教师","cdmc":"房间","jcs":"11节","xqj":1,"zcd":"1周"}]}""", calendar)
        }
        assertFalse(pack.allowsRequest(base, request.url.newBuilder().host("evil.invalid").build()))
        assertFalse(pack.allowsRequest(base, request.url.newBuilder().addQueryParameter("extra", "1").build()))
        assertFalse(pack.allowsRequest(base, request.url.newBuilder().encodedPath("/other").build()))
        assertThrows(IllegalArgumentException::class.java) {
            pack.buildRequest("https://evil.invalid", calendar)
        }
    }

    @Test
    fun offlinePackSelectionPrefersCacheThenBundledAsset() {
        val cached = GdustTimetablePack.parse(packText.replace("\"version\": \"1.2.0\"", "\"version\": \"1.2.1\""))
        assertSame(cached, cachedOrBundledTimetablePack(cached, pack))
        assertSame(pack, cachedOrBundledTimetablePack(null, pack))
        assertThrows(IllegalStateException::class.java) {
            cachedOrBundledTimetablePack(null, null)
        }
    }
}

internal object GdustTimetablePackFixtures {
    fun readBundledJson(): String {
        var directory: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(6) {
            val current = directory ?: return@repeat
            val candidates = listOf(
                File(current, "src/main/assets/campus-packs/gdust-timetable.json"),
                File(current, "app/src/main/assets/campus-packs/gdust-timetable.json"),
            )
            candidates.firstOrNull(File::isFile)?.let { return it.readText(Charsets.UTF_8) }
            directory = current.parentFile
        }
        error("找不到内置 GDUST 课表适配包测试资源")
    }
}
