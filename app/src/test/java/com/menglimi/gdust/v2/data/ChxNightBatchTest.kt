package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ChxNightBatchTest {
    private fun course(
        courseId: Long,
        classId: Long = 1L,
        cpi: Long = 1L,
        name: String = "课程 $courseId",
        url: String = "https://mooc1.chaoxing.com/course/$courseId",
    ) = ChxWorkCourse(courseId, classId, cpi, name, url)

    private fun ids(selection: ChxNightBatch.Selection): List<ChxNightBatch.CourseId> =
        selection.courses.map(ChxNightBatch::id)

    @Test fun selectionUsesNumericCourseClassCpiOrderRegardlessOfInputOrder() {
        val ordered = listOf(course(2, 2, 2), course(2, 2, 10), course(2, 10, 1), course(10, 1, 1))
        val shuffled = listOf(ordered[3], ordered[1], ordered[2], ordered[0])
        val expected = ordered.take(3).map(ChxNightBatch::id)

        assertEquals(expected, ids(ChxNightBatch.select(shuffled, "")))
        assertEquals(expected, ids(ChxNightBatch.select(shuffled.reversed(), "")))
        assertEquals("2:10:1", ChxNightBatch.select(shuffled, "").cursor)
        assertEquals(listOf(ordered[3], ordered[0], ordered[1]),
            ChxNightBatch.select(shuffled, "2:10:1").courses)
    }

    @Test fun selectionDeduplicatesTheFullTupleAndIgnoresNamesAndUrls() {
        val first = course(1, 2, 3)
        val sameCourseOtherClass = course(1, 3, 3)
        val sameCourseAndClassOtherCpi = course(1, 2, 4)
        val duplicate = first.copy(name = "改名课程", url = "https://mooc1.chaoxing.com/refreshed")
        val courses = listOf(sameCourseOtherClass, duplicate, sameCourseAndClassOtherCpi, first)
        val renamed = courses.reversed().map { it.copy(name = "展示名称已变更", url = "https://mooc1.chaoxing.com/new") }
        val expected = listOf(first, sameCourseAndClassOtherCpi, sameCourseOtherClass).map(ChxNightBatch::id)

        assertEquals(expected, ids(ChxNightBatch.select(courses, "")))
        assertEquals(expected, ids(ChxNightBatch.select(renamed, "")))
        assertEquals("1:3:3", ChxNightBatch.select(courses, "").cursor)
    }

    @Test fun eachBatchHasAtMostThreeDistinctCoursesEvenWhenTheRosterIsSmaller() {
        assertEquals(3, ChxNightBatch.SIZE)
        for (count in 0..8) {
            val courses = (1..count).map { course(it.toLong()) }
            for (cursor in listOf("", "2:1:1", "999:1:1")) {
                val selected = ChxNightBatch.select(courses + courses.reversed(), cursor)

                assertEquals(minOf(3, count), selected.courses.size)
                assertEquals(selected.courses.size, ids(selected).distinct().size)
                if (count == 0) assertEquals(cursor, selected.cursor)
                else assertEquals(ChxNightBatch.id(selected.courses.last()).encode(), selected.cursor)
            }
        }
    }

    @Test fun successiveBatchesWrapFromTheLastTupleToTheFirst() {
        val courses = (1L..7L).map { course(it) }
        val first = ChxNightBatch.select(courses.reversed(), "")
        val second = ChxNightBatch.select(courses, first.cursor)
        val third = ChxNightBatch.select(courses.reversed(), second.cursor)
        val afterLast = ChxNightBatch.select(courses, "7:1:1")

        assertEquals(listOf(1L, 2L, 3L), first.courses.map { it.courseId })
        assertEquals(listOf(4L, 5L, 6L), second.courses.map { it.courseId })
        assertEquals(listOf(7L, 1L, 2L), third.courses.map { it.courseId })
        assertEquals("2:1:1", third.cursor)
        assertEquals(first, afterLast)
    }

    @Test fun removedCursorCourseResumesAtTheNextTupleInsteadOfUsingItsOldIndex() {
        val original = listOf(10L, 20L, 30L, 40L, 50L).map { course(it) }
        val cursor = ChxNightBatch.select(original, "").cursor
        val changed = listOf(5L, 20L, 25L, 35L, 40L, 50L).map { course(it) }
        val selected = ChxNightBatch.select(changed.reversed(), cursor)

        assertEquals("30:1:1", cursor)
        assertEquals(listOf(35L, 40L, 50L), selected.courses.map { it.courseId })
        assertEquals("50:1:1", selected.cursor)
        assertEquals(listOf(5L, 20L, 25L),
            ChxNightBatch.select(changed, selected.cursor).courses.map { it.courseId })
    }

    @Test fun classAndCpiChangesAreComparedWithTheWholeSavedTuple() {
        val courses = listOf(course(10, 3, 1), course(11), course(10, 2, 8), course(10, 2, 6))
        val selected = ChxNightBatch.select(courses, "10:2:7")

        assertEquals(listOf(course(10, 2, 8), course(10, 3, 1), course(11)), selected.courses)
        assertEquals("11:1:1", selected.cursor)
    }

    @Test fun anEmptyRosterKeepsItsCursorAndAReplacedRosterWrapsSafely() {
        val cursor = "30:1:1"
        val empty = ChxNightBatch.select(emptyList(), cursor)
        val replacement = listOf(course(2), course(1))

        assertTrue(empty.courses.isEmpty())
        assertEquals(cursor, empty.cursor)
        assertEquals(listOf(course(1), course(2)), ChxNightBatch.select(replacement, empty.cursor).courses)
    }

    @Test fun malformedCursorsRestartAtTheFirstTuple() {
        val courses = listOf(course(2), course(10), course(3), course(1))
        val expected = ChxNightBatch.select(courses, "")
        val malformed = listOf("invalid", "1:2", "1:2:3:4", "1:x:3", "1:2:", "-1:2:3",
            "1:-2:3", "1:2:-3", "9223372036854775808:1:1")

        for (cursor in malformed) assertEquals(cursor, expected, ChxNightBatch.select(courses, cursor))
    }

    @Test fun mergeUpsertsByWorkIdWithoutConsumingSameTitleNotificationsOrOtherCourses() {
        val notification = Todo(1_700_000_000_000L, "作业一", true, TodoKind.HOMEWORK, "课程一", 500L, "chaoxing")
        val unrelatedManual = Todo(900L, "作业一", false, TodoKind.EXAM, "课程一", 600L, "manual")
        val unselectedCourse = Todo(20L, "其他课程原条目", false, TodoKind.HOMEWORK, "课程二", 700L, "chaoxing")
        val failedCourse = Todo(30L, "读取失败课程原条目", true, TodoKind.HOMEWORK, "课程三", 800L, "chaoxing")
        val oldWork = Todo(10L, "旧作业标题", false, TodoKind.GENERAL, "旧课程", 100L, "chaoxing")
        val current = listOf(notification, oldWork, unrelatedManual, unselectedCourse, failedCourse)
        val update = Todo(10L, "作业一", false, TodoKind.HOMEWORK, "课程一", 200L, "chaoxing")
        val newWorkWithSameTitle = update.copy(id = 11L)
        val updates = listOf(update, newWorkWithSameTitle)

        val merged = ChxNightBatch.merge(current, updates)

        assertEquals(listOf(notification, update, unrelatedManual, unselectedCourse, failedCourse, newWorkWithSameTitle), merged)
        assertEquals(current, listOf(notification, oldWork, unrelatedManual, unselectedCourse, failedCourse))
        assertEquals(listOf(update, newWorkWithSameTitle), updates)
        assertEquals(merged, ChxNightBatch.merge(merged, updates))
    }

    @Test fun mergePreservesManualClassificationSourceAndLocalCompletionOnTheSameWorkId() {
        val existing = Todo(10L, "手动编辑标题", true, TodoKind.EXAM, "旧课程", 100L, "manual")
        val update = Todo(10L, "同步标题", false, TodoKind.HOMEWORK, "新课程", 200L, "chaoxing")

        val merged = ChxNightBatch.merge(listOf(existing), listOf(update)).single()

        assertEquals(existing.copy(text = update.text, course = update.course, dueAt = update.dueAt), merged)
        assertEquals(TodoKind.EXAM, merged.kind)
        assertEquals("manual", merged.source)
        assertTrue(merged.done)
    }

    @Test fun mergeNeverRegressesCompletionAndKeepsTheStoredSource() {
        for (oldDone in listOf(false, true)) for (newDone in listOf(false, true)) {
            val existing = Todo(10L, "旧标题", oldDone, TodoKind.EXAM, "课程", 100L, "chaoxing")
            val update = existing.copy(text = "新标题", done = newDone, kind = TodoKind.HOMEWORK)
            val merged = ChxNightBatch.merge(listOf(existing), listOf(update)).single()

            assertEquals(update.copy(done = oldDone || newDone), merged)
            assertEquals("chaoxing", merged.source)
        }
    }

    @Test fun mergeRetainsKnownDeadlinesWhenTheUpdateHasNoUsableDeadline() {
        val existing = Todo(10L, "作业", false, TodoKind.HOMEWORK, "课程", 123_000L, "chaoxing")
        for (missingDue in listOf(0L, -1L)) {
            val update = existing.copy(text = "完成作业", done = true, dueAt = missingDue)
            assertEquals(update.copy(dueAt = existing.dueAt),
                ChxNightBatch.merge(listOf(existing), listOf(update)).single())
        }
        val revised = existing.copy(dueAt = 456_000L)
        assertEquals(listOf(revised), ChxNightBatch.merge(listOf(existing), listOf(revised)))
    }

    @Test fun emptyUpdatesKeepEveryExistingEntryAndInvalidWorkIdsAreNotInserted() {
        val current = listOf(Todo(0L, "旧条目", false), Todo(10L, "已有作业", true))
        val invalid = listOf(Todo(0L, "非法作业零", true), Todo(-1L, "非法作业负数", false))
        val valid = Todo(11L, "新增作业", false, TodoKind.HOMEWORK, "课程", source = "chaoxing")

        assertEquals(current, ChxNightBatch.merge(current, emptyList()))
        assertEquals(current, ChxNightBatch.merge(current, invalid))
        assertEquals(current + valid, ChxNightBatch.merge(current, invalid + valid))
        assertEquals(listOf(valid), ChxNightBatch.merge(emptyList(), invalid + valid))
        assertFalse(ChxNightBatch.merge(emptyList(), invalid + valid).any { it.id <= 0L })
    }

    @Test fun changedTodoOwnerCannotCarryOldAccountCompletionOrUnselectedWorkIntoNewAccount() {
        val oldDone = Todo(10L, "旧账号作业", true, TodoKind.HOMEWORK, "课程", 100L, "chaoxing")
        val oldOther = oldDone.copy(id = 20L)
        val manual = Todo(900L, "个人待办", false)
        val update = oldDone.copy(text = "新账号作业", done = false, dueAt = 0L)
        for (previous in listOf(null, "owner-a")) {
            assertEquals(listOf(manual, update),
                ChxNightBatch.mergeOwned(listOf(oldDone, manual, oldOther), listOf(update), previous, "owner-b"))
        }
        assertEquals(listOf(oldDone.copy(text = update.text), manual, oldOther),
            ChxNightBatch.mergeOwned(listOf(oldDone, manual, oldOther), listOf(update), "owner-b", "owner-b"))
    }

    @Test fun readFailureOnSecondCourseDoesNotCommitOrLoadTheThirdCourse() = runBlocking {
        val selected = ChxNightBatch.select(listOf(course(1), course(2), course(3)), "")
        val loaded = mutableListOf<ChxWorkCourse>()
        val committedBatches = mutableListOf<List<Todo>>()
        val failure = IllegalStateException("course 2 failed")

        val actual = try {
            val updates = ChxNightBatch.read(selected, {}, load = { current ->
                loaded += current
                if (current.courseId == 2L) throw failure
                listOf(Todo(current.courseId, "作业 ${current.courseId}", false))
            })
            committedBatches += updates
            null
        } catch (error: IllegalStateException) {
            error
        }

        assertSame(failure, actual)
        assertEquals(listOf(course(1), course(2)), loaded)
        assertTrue(committedBatches.isEmpty())
    }

    @Test fun readChecksGuardAfterLoadAndDoesNotCommitWhenTheGuardExpires() = runBlocking {
        val selected = ChxNightBatch.select(listOf(course(1), course(2), course(3)), "")
        val loaded = mutableListOf<ChxWorkCourse>()
        val committedBatches = mutableListOf<List<Todo>>()
        val failure = CancellationException("generation expired after load")
        var currentGeneration = true

        val actual = try {
            val updates = ChxNightBatch.read(selected, {
                if (!currentGeneration) throw failure
            }, load = { current ->
                loaded += current
                if (current.courseId == 3L) currentGeneration = false
                listOf(Todo(current.courseId, "作业 ${current.courseId}", false))
            })
            committedBatches += updates
            null
        } catch (cancelled: CancellationException) {
            cancelled
        }

        assertSame(failure, actual)
        assertEquals(selected.courses, loaded)
        assertTrue(committedBatches.isEmpty())
    }

    @Test fun cancelledLoadCannotReturnACommittableBatchOrLoadTheThirdCourse() = runBlocking {
        val selected = ChxNightBatch.select(listOf(course(1), course(2), course(3)), "")
        val loaded = mutableListOf<ChxWorkCourse>()
        val committedBatches = mutableListOf<List<Todo>>()
        var cancellationObserved = false

        val worker = launch {
            try {
                val updates = ChxNightBatch.read(selected, {}, load = { current ->
                    loaded += current
                    if (current.courseId == 2L) {
                        currentCoroutineContext().cancel(CancellationException("cancelled during read"))
                    }
                    // 取消后仍正常返回，验证 read 自身会拦截，不能依赖 loader 抛异常。
                    listOf(Todo(current.courseId, "作业 ${current.courseId}", false))
                })
                committedBatches += updates
            } catch (cancelled: CancellationException) {
                cancellationObserved = true
                throw cancelled
            }
        }
        worker.join()

        assertTrue(worker.isCancelled)
        assertTrue(cancellationObserved)
        assertEquals(listOf(course(1), course(2)), loaded)
        assertTrue(committedBatches.isEmpty())
    }

    @Test fun legalThreeCourseReadLoadsSeriallyAndCommitsOneCompleteBatch() = runBlocking {
        val selected = ChxNightBatch.select(listOf(course(2), course(1), course(3)), "2:1:1")
        val batches = mapOf(
            3L to listOf(Todo(31L, "课程三作业一", false), Todo(32L, "课程三作业二", false)),
            1L to listOf(Todo(11L, "课程一作业", false)),
            2L to listOf(Todo(21L, "课程二作业", true)),
        )
        val expectedUpdates = batches.getValue(3L) + batches.getValue(1L) + batches.getValue(2L)
        val events = mutableListOf<String>()
        val committedBatches = mutableListOf<Pair<String, List<Todo>>>()
        var activeLoads = 0
        var maxActiveLoads = 0

        val updates = ChxNightBatch.read(selected, {}, load = { current ->
            activeLoads++
            maxActiveLoads = maxOf(maxActiveLoads, activeLoads)
            events += "start:${current.courseId}"
            try {
                yield()
                batches.getValue(current.courseId)
            } finally {
                events += "end:${current.courseId}"
                activeLoads--
            }
        })
        events += "commit"
        committedBatches += selected.cursor to updates

        assertEquals(1, maxActiveLoads)
        assertEquals(0, activeLoads)
        assertEquals(expectedUpdates, updates)
        assertEquals(listOf("2:1:1" to expectedUpdates), committedBatches)
        assertEquals(listOf("start:3", "end:3", "start:1", "end:1", "start:2", "end:2", "commit"), events)
    }
}
