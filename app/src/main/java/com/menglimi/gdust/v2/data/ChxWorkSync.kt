package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

/** 同 scope 仅合并进行中的同步；仅 manual 跨次缓存详情，不持久化 URL、签名、Cookie 或原始页面。 */
internal class ChxWorkSync(
    private val elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    data class Key(
        val accountVersion: Long,
        val chxVersion: Long,
        val identity: ChxRequestControl.Identity,
        val scope: String = "manual",
    ) {
        internal fun sessionKey(): Key = copy(scope = "manual")
    }
    internal data class DetailKey(val courseId: Long, val classId: Long, val cpi: Long, val workId: Long, val answerId: Long)
    internal data class Detail(val title: String, val remainingText: String, val deadline: Long, val readAt: Long)
    private data class FlightKey(val key: Key, val generation: Long)
    internal val commitLock = Any()
    private val lock = Any()
    private val flights = mutableMapOf<FlightKey, CompletableDeferred<String>>()
    private var generation = 0L
    private var activeSessionKey: Key? = null
    private var cacheKey: Key? = null
    private var cache = emptyMap<DetailKey, Detail>()

    fun invalidate() = synchronized(commitLock) {
        synchronized(lock) {
            generation++
            activeSessionKey = null
            cacheKey = null
            cache = emptyMap()
        }
    }

    suspend fun run(key: Key, checkCurrent: () -> Unit, load: suspend (Details) -> String): String {
        while (true) {
            currentCoroutineContext().ensureActive()
            checkCurrent()
            val flightKey: FlightKey
            val result: CompletableDeferred<String>
            val details: Details?
            synchronized(commitLock) {
                synchronized(lock) {
                    // scope 仅隔离 flight；同一会话的 manual/night 共享代次。
                    val sessionKey = key.sessionKey()
                    if (activeSessionKey != sessionKey) {
                        generation++
                        activeSessionKey = sessionKey
                        cacheKey = null
                        cache = emptyMap()
                    }
                    flightKey = FlightKey(key, generation)
                    val existing = flights[flightKey]
                    result = existing ?: CompletableDeferred<String>().also { flights[flightKey] = it }
                    details = if (existing == null) Details(key, generation,
                        if (key.scope == "manual" && cacheKey == key) cache else emptyMap(), elapsedMillis) else null
                }
            }
            if (details == null) {
                try {
                    return result.await().also {
                        currentCoroutineContext().ensureActive()
                        checkCurrent()
                    }
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    checkCurrent()
                    synchronized(lock) {
                        if (flights[flightKey] === result && result.isCompleted) flights.remove(flightKey)
                    }
                    continue
                }
            }
            try {
                val summary = load(details)
                currentCoroutineContext().ensureActive()
                checkCurrent()
                result.complete(summary)
                return summary
            } catch (failure: Throwable) {
                result.completeExceptionally(failure)
                throw failure
            } finally {
                synchronized(lock) { if (flights[flightKey] === result) flights.remove(flightKey) }
            }
        }
    }

    /** 在持有会话及身份锁时提交；取消或旧代次不得执行副作用。 */
    fun <T> commit(
        details: Details,
        job: Job?,
        checkCurrent: () -> Unit,
        action: () -> T,
    ): T {
        job?.ensureActive()
        checkCurrent()
        return synchronized(commitLock) {
            job?.ensureActive()
            checkCurrent()
            job?.ensureActive()
            if (details.generation != generation || activeSessionKey != details.key.sessionKey()) {
                throw CancellationException("学习通同步身份已变更")
            }
            val result = action()
            synchronized(lock) {
                if (details.key.scope == "manual" && details.generation == generation &&
                    activeSessionKey == details.key.sessionKey()) {
                    cacheKey = details.key
                    cache = details.snapshot()
                }
            }
            result
        }
    }

    internal class Details(
        val key: Key,
        val generation: Long,
        initial: Map<DetailKey, Detail>,
        private val elapsedMillis: () -> Long,
    ) {
        private data class Resolved(val title: String, val remainingText: String, val deadline: Long)
        private val entries = initial.toMutableMap()
        private val resolved = mutableMapOf<DetailKey, Resolved>()
        private val detailLocks = mutableMapOf<DetailKey, Mutex>()
        private val lock = Any()

        suspend fun deadline(
            course: ChxWorkCourse,
            item: ChxWorkItem,
            listedAtMillis: Long,
            checkCurrent: () -> Unit,
            load: suspend () -> ChxWorkDetailParseResult?,
        ): Long {
            currentCoroutineContext().ensureActive()
            checkCurrent()
            val id = DetailKey(course.courseId, course.classId, course.cpi, item.workId, item.answerId)
            val detailLock = synchronized(lock) { detailLocks.getOrPut(id) { Mutex() } }
            return detailLock.withLock {
                currentCoroutineContext().ensureActive()
                checkCurrent()
                if (item.status != "未交" || item.detailUrl.isBlank()) {
                    synchronized(lock) { entries.remove(id); resolved.remove(id) }
                    return@withLock 0L
                }
                val previous = synchronized(lock) { resolved[id] }
                if (previous != null && previous.title == item.title && previous.remainingText == item.remainingText &&
                    (previous.deadline == 0L || previous.deadline > listedAtMillis)) {
                    return@withLock previous.deadline
                }
                val cached = synchronized(lock) { entries.remove(id) }
                val deadline = if (cached != null && fresh(cached) && cached.title == item.title &&
                    cached.deadline > listedAtMillis && agreesWithList(cached, item, listedAtMillis)) {
                    synchronized(lock) { entries[id] = cached }
                    cached.deadline
                } else {
                    val loaded = try {
                        load()?.deadlineMillis ?: 0L
                    } catch (failure: Throwable) {
                        if (failure !is CancellationException) synchronized(lock) {
                            resolved[id] = Resolved(item.title, item.remainingText, 0L)
                        }
                        throw failure
                    }
                    currentCoroutineContext().ensureActive()
                    checkCurrent()
                    if (loaded > listedAtMillis) synchronized(lock) {
                        entries[id] = Detail(item.title, item.remainingText, loaded, elapsedMillis())
                    }
                    loaded
                }
                synchronized(lock) { resolved[id] = Resolved(item.title, item.remainingText, deadline) }
                deadline
            }
        }

        fun snapshot(): Map<DetailKey, Detail> = synchronized(lock) {
            entries.filterValues(::fresh).entries.sortedByDescending { it.value.readAt }
                .take(MAX_DETAILS).associate { it.toPair() }
        }

        private fun fresh(detail: Detail): Boolean = (elapsedMillis() - detail.readAt) in 0 until DETAIL_TTL_MILLIS

        private fun agreesWithList(detail: Detail, item: ChxWorkItem, listedAtMillis: Long): Boolean {
            val remaining = ChxWorkParser.remainingMillis(item.remainingText)
            if (remaining <= 0L) return item.remainingText == detail.remainingText
            // 列表可能只显示天或小时；按最小显示单位容纳舍入，不把签名变化当作截止变化。
            val precision = when {
                item.remainingText.contains("分钟") -> 60_000L
                item.remainingText.contains("小时") -> 3_600_000L
                else -> 86_400_000L
            }
            val difference = detail.deadline - listedAtMillis - remaining
            return abs(difference) <= precision + 60_000L
        }
    }

    companion object {
        internal const val DETAIL_TTL_MILLIS = 10 * 60_000L
        private const val MAX_DETAILS = 256
    }
}
