package com.menglimi.gdust.v2.data

import kotlinx.coroutines.ensureActive

/** 夜间游标只包含稳定课程身份；不保存课程入口、签名或页面。 */
internal object ChxNightBatch {
    const val SIZE = 3

    data class CourseId(val courseId: Long, val classId: Long, val cpi: Long) : Comparable<CourseId> {
        override fun compareTo(other: CourseId): Int =
            compareValuesBy(this, other, CourseId::courseId, CourseId::classId, CourseId::cpi)

        fun encode(): String = "$courseId:$classId:$cpi"
    }

    data class Selection(val courses: List<ChxWorkCourse>, val cursor: String)

    fun id(course: ChxWorkCourse) = CourseId(course.courseId, course.classId, course.cpi)

    fun select(courses: List<ChxWorkCourse>, cursor: String): Selection {
        val ordered = courses.distinctBy(::id).sortedBy(::id)
        if (ordered.isEmpty()) return Selection(emptyList(), cursor)
        val previous = decode(cursor)
        val start = previous?.let { last -> ordered.indexOfFirst { id(it) > last }.takeIf { it >= 0 } } ?: 0
        val selected = (0 until minOf(SIZE, ordered.size)).map { ordered[(start + it) % ordered.size] }
        return Selection(selected, id(selected.last()).encode())
    }

    /** 选中课程串行读取；任何失败、取消或检查失效都不返回可提交的半批更新。 */
    suspend fun read(
        selection: Selection,
        checkCurrent: () -> Unit,
        load: suspend (ChxWorkCourse) -> Collection<Todo>,
    ): List<Todo> {
        require(selection.courses.size <= SIZE)
        val updates = mutableListOf<Todo>()
        for (course in selection.courses) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            checkCurrent()
            val loaded = load(course)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            checkCurrent()
            updates += loaded
        }
        checkCurrent()
        return updates
    }

    private fun decode(cursor: String): CourseId? {
        val parts = cursor.split(':').map { it.toLongOrNull() }
        if (parts.size != 3 || parts.any { it == null || it < 0 }) return null
        return CourseId(requireNotNull(parts[0]), requireNotNull(parts[1]), requireNotNull(parts[2]))
    }

    /** 换号或旧归属无法确认时隔离学习通记录，避免把旧账号的完成态带到新账号。 */
    fun mergeOwned(current: List<Todo>, updates: Collection<Todo>, previousOwner: String?, owner: String): List<Todo> =
        merge(if (previousOwner == owner) current else current.filterNot { it.source == "chaoxing" }, updates)

    /** 只按 workId upsert：不以标题移除通知、未选课程或失败课程的原条目。 */
    fun merge(current: List<Todo>, updates: Collection<Todo>): List<Todo> {
        val byId = updates.filter { it.id > 0 }.associateBy { it.id }.toMutableMap()
        val merged = current.map { existing ->
            val update = byId.remove(existing.id) ?: return@map existing
            existing.copy(
                text = update.text,
                done = existing.done || update.done,
                kind = if (existing.source == "manual") existing.kind else update.kind,
                course = update.course,
                dueAt = update.dueAt.takeIf { it > 0 } ?: existing.dueAt,
            )
        }
        return merged + byId.values
    }

    fun owner(account: String, uid: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest("${account.length}:$account${uid.length}:$uid".toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
