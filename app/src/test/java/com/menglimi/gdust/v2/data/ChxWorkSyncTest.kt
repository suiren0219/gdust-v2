package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChxWorkSyncTest {
    private val course = ChxWorkCourse(11, 22, 33, "课程", "https://mooc1.chaoxing.com/course")
    private val item = ChxWorkItem("作业一", "未交", "https://mooc1.chaoxing.com/task", 44, 55, "enc", "剩余1小时")

    @Test fun concurrentSyncsWithSameKeyShareOneLoad() = runBlocking {
        val sync = ChxWorkSync()
        val key = key()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var loads = 0
        val load: suspend (ChxWorkSync.Details) -> String = {
            loads++
            started.complete(Unit)
            release.await()
            "完成"
        }

        val first = async(start = CoroutineStart.UNDISPATCHED) { sync.run(key, {}, load) }
        started.await()
        val second = async(start = CoroutineStart.UNDISPATCHED) { sync.run(key, {}, load) }
        release.complete(Unit)

        assertEquals("完成", first.await())
        assertEquals("完成", second.await())
        assertEquals(1, loads)
    }

    @Test fun interleavedScopesKeepSeparateFlightsAndShareOnlyWithinEachScope() = runBlocking {
        val sync = ChxWorkSync()
        val manualKey = key()
        val nightKey = manualKey.copy(scope = "night")
        val release = CompletableDeferred<Unit>()
        val loads = mutableListOf<String>()
        val load: suspend (ChxWorkSync.Details) -> String = { details ->
            loads += details.key.scope
            release.await()
            details.key.scope
        }

        val manual = async(start = CoroutineStart.UNDISPATCHED) { sync.run(manualKey, {}, load) }
        val night = async(start = CoroutineStart.UNDISPATCHED) { sync.run(nightKey, {}, load) }
        val manualFollower = async(start = CoroutineStart.UNDISPATCHED) { sync.run(manualKey, {}, load) }
        val nightFollower = async(start = CoroutineStart.UNDISPATCHED) { sync.run(nightKey, {}, load) }
        val startedLoads = loads.toList()
        release.complete(Unit)

        assertEquals("manual", manual.await())
        assertEquals("night", night.await())
        assertEquals("manual", manualFollower.await())
        assertEquals("night", nightFollower.await())
        assertEquals(listOf("manual", "night"), startedLoads)
        assertEquals(listOf("manual", "night"), loads)
    }

    @Test fun startingAnotherScopeDoesNotExpireEitherCommit() = runBlocking {
        for (firstScope in listOf("manual", "night")) {
            val sync = ChxWorkSync()
            val firstKey = key().copy(scope = firstScope)
            val secondKey = firstKey.copy(scope = if (firstScope == "manual") "night" else "manual")
            val releaseFirst = CompletableDeferred<Unit>()
            val releaseSecond = CompletableDeferred<Unit>()
            val commits = mutableListOf<String>()
            val first = async(start = CoroutineStart.UNDISPATCHED) {
                sync.run(firstKey, {}, { details ->
                    releaseFirst.await()
                    sync.commit(details, null, {}) { commits += firstKey.scope; firstKey.scope }
                })
            }
            val second = async(start = CoroutineStart.UNDISPATCHED) {
                sync.run(secondKey, {}, { details ->
                    releaseSecond.await()
                    sync.commit(details, null, {}) { commits += secondKey.scope; secondKey.scope }
                })
            }

            releaseSecond.complete(Unit)
            assertEquals(secondKey.scope, second.await())
            releaseFirst.complete(Unit)
            assertEquals(firstKey.scope, first.await())
            assertEquals(listOf(secondKey.scope, firstKey.scope), commits)
        }
    }

    @Test fun detailCacheIsReusedUntilTtlExpires() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0

        assertEquals(dueAt, readAndCommit(sync, key, item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        elapsed += ChxWorkSync.DETAIL_TTL_MILLIS - 1
        assertEquals(dueAt, readAndCommit(sync, key, item, listedAt + 60_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        assertEquals(1, loads)

        elapsed++
        assertEquals(dueAt, readAndCommit(sync, key, item, listedAt + 120_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        assertEquals(2, loads)
    }

    @Test fun nightDoesNotReusePublishOrClearManualDetailCache() = runBlocking {
        val sync = ChxWorkSync { 0L }
        val manualKey = key()
        val nightKey = manualKey.copy(scope = "night")
        val listedAt = 1_000_000L
        val manualDeadline = listedAt + 3_600_000L
        val nightDeadline = listedAt + 7_200_000L
        var manualLoads = 0
        var nightLoads = 0

        repeat(2) {
            assertEquals(nightDeadline, readAndCommit(sync, nightKey, item, listedAt) {
                nightLoads++
                ChxWorkDetailParseResult(nightDeadline)
            })
        }
        assertEquals(2, nightLoads)
        assertEquals(manualDeadline, readAndCommit(sync, manualKey, item, listedAt) {
            manualLoads++
            ChxWorkDetailParseResult(manualDeadline)
        })
        assertEquals(1, manualLoads)

        assertEquals(nightDeadline, readAndCommit(sync, nightKey, item, listedAt) {
            nightLoads++
            ChxWorkDetailParseResult(nightDeadline)
        })
        assertEquals(3, nightLoads)
        assertEquals(manualDeadline, readAndCommit(sync, manualKey, item, listedAt) {
            manualLoads++
            ChxWorkDetailParseResult(manualDeadline)
        })
        assertEquals(1, manualLoads)
    }

    @Test fun changedTitleInvalidatesCachedDetail() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0

        readAndCommit(sync, key, item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        }
        readAndCommit(sync, key, item.copy(title = "作业一（更新）"), listedAt + 30_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt + 600_000L)
        }

        assertEquals(2, loads)
    }

    @Test fun changedRemainingTimeOutsideDisplayPrecisionInvalidatesCachedDetail() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0

        readAndCommit(sync, key, item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        }
        readAndCommit(sync, key, item.copy(remainingText = "剩余4小时"), listedAt + 30_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt + 3 * 3_600_000L)
        }

        assertEquals(2, loads)
    }

    @Test fun completedItemClearsPendingCacheWithoutDetailRequest() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0

        readAndCommit(sync, key, item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        }
        assertEquals(0L, readAndCommit(sync, key, item.copy(status = "已完成"), listedAt + 30_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        assertEquals(dueAt, readAndCommit(sync, key, item, listedAt + 40_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        assertEquals(2, loads)
    }

    @Test fun cacheIsSeparatedByIdentityAndExplicitInvalidation() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0

        for (key in listOf(key(uid = "A"), key(uid = "B"))) {
            readAndCommit(sync, key, item, listedAt) {
                loads++
                ChxWorkDetailParseResult(dueAt)
            }
        }
        sync.invalidate()
        readAndCommit(sync, key(uid = "B"), item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        }

        assertEquals(3, loads)
    }

    @Test fun activeFollowerRetriesAfterLeaderCancellation() = runBlocking {
        val sync = ChxWorkSync()
        val key = key()
        val started = CompletableDeferred<Unit>()
        val retryStarted = CompletableDeferred<Unit>()
        val releaseRetry = CompletableDeferred<Unit>()
        var loads = 0

        val leader = async(start = CoroutineStart.UNDISPATCHED) {
            sync.run(key, {}, {
                loads++
                started.complete(Unit)
                kotlinx.coroutines.awaitCancellation()
            })
        }
        started.await()
        val follower = async(start = CoroutineStart.UNDISPATCHED) {
            sync.run(key, {}, {
                loads++
                retryStarted.complete(Unit)
                releaseRetry.await()
                "重新同步"
            })
        }
        leader.cancelAndJoin()
        retryStarted.await()
        releaseRetry.complete(Unit)

        assertEquals("重新同步", follower.await())
        assertEquals(2, loads)
    }

    @Test fun oldIdentityCannotPublishCacheAfterNewIdentityStarts() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val oldKey = key(uid = "A")
        val newKey = key(uid = "B")
        val oldStarted = CompletableDeferred<Unit>()
        val releaseOld = CompletableDeferred<Unit>()
        val newStarted = CompletableDeferred<Unit>()
        val listedAt = 1_000_000L
        val oldDeadline = listedAt + 3_600_000L
        val newDeadline = listedAt + 7_200_000L
        var oldLoads = 0
        var newLoads = 0

        val oldSync = async {
            runCatching {
                sync.run(oldKey, {}, { details ->
                    details.deadline(course, item, listedAt, {}) {
                        oldLoads++
                        oldStarted.complete(Unit)
                        releaseOld.await()
                        ChxWorkDetailParseResult(oldDeadline)
                    }
                    releaseOld.await()
                    sync.commit(details, null, {}) { "旧身份" }
                })
            }.exceptionOrNull()
        }
        oldStarted.await()
        val newSync = async {
            sync.run(newKey, {}, { details ->
                newStarted.complete(Unit)
                details.deadline(course, item, listedAt, {}) {
                    newLoads++
                    ChxWorkDetailParseResult(newDeadline)
                }
                sync.commit(details, null, {}) { "新身份" }
            })
        }
        newStarted.await()
        assertEquals("新身份", newSync.await())
        releaseOld.complete(Unit)
        assertTrue(oldSync.await() is CancellationException)

        var reusedDeadline = 0L
        assertEquals("新身份复用", sync.run(newKey, {}, { details ->
            reusedDeadline = details.deadline(course, item, listedAt, {}) {
                newLoads++
                ChxWorkDetailParseResult(newDeadline)
            }
            sync.commit(details, null, {}) { "新身份复用" }
        }))
        assertEquals(newDeadline, reusedDeadline)
        assertEquals(1, oldLoads)
        assertEquals(1, newLoads)
    }

    @Test fun staleRequestCannotReuseCachedDetailWhenRiskGateCheckFails() = runBlocking {
        var elapsed = 0L
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        var loads = 0
        readAndCommit(sync, key, item, listedAt) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        }

        val failure = runCatching {
            sync.run(key, { throw ChxCourseReadException("同步已暂停") }) {
                it.deadline(course, item, listedAt + 60_000L, { throw ChxCourseReadException("同步已暂停") }) {
                    loads++
                    ChxWorkDetailParseResult(dueAt)
                }
                "不会到达"
            }
        }.exceptionOrNull()

        assertTrue(failure is ChxCourseReadException)
        assertEquals(1, loads)
    }

    @Test fun canceledLeaderDoesNotCacheDetails() = runBlocking {
        var elapsed = 0L
        var loads = 0
        val sync = ChxWorkSync { elapsed }
        val key = key()
        val listedAt = 1_000_000L
        val dueAt = listedAt + 3_600_000L
        val started = CompletableDeferred<Unit>()
        val leader = async(start = CoroutineStart.UNDISPATCHED) {
            sync.run(key, {}, { details ->
                details.deadline(course, item, listedAt, {}) {
                    loads++
                    started.complete(Unit)
                    kotlinx.coroutines.awaitCancellation()
                }
                "不会完成"
            })
        }
        started.await()
        leader.cancelAndJoin()

        assertTrue(leader.isCancelled)
        assertEquals(dueAt, readAndCommit(sync, key, item, listedAt + 10_000L) {
            loads++
            ChxWorkDetailParseResult(dueAt)
        })
        assertEquals(2, loads)
    }

    @Test fun commitRejectsJobCanceledWhileWaitingForRepositoryLock() = runBlocking {
        val sync = ChxWorkSync()
        val key = key()
        var details: ChxWorkSync.Details? = null
        sync.run(key, {}, { details = it; "loaded" })
        val value = requireNotNull(details)
        val enteredAction = CountDownLatch(1)
        val releaseAction = CountDownLatch(1)
        val waitingStarted = CountDownLatch(1)
        val waitingThread = AtomicReference<Thread>()
        val writeStarted = AtomicReference(false)
        val parent = kotlinx.coroutines.CoroutineScope(currentCoroutineContext())
        val blocker = parent.async(Dispatchers.Default) {
            synchronized(sync.commitLock) {
                enteredAction.countDown()
                check(releaseAction.await(5, TimeUnit.SECONDS))
            }
        }
        assertTrue(enteredAction.await(5, TimeUnit.SECONDS))
        val cancelledJob = Job()
        val commitJob = parent.async(Dispatchers.Default) {
            waitingThread.set(Thread.currentThread())
            waitingStarted.countDown()
            runCatching {
                sync.commit(value, cancelledJob, {}) {
                    writeStarted.set(true)
                }
            }.exceptionOrNull()
        }
        assertTrue(waitingStarted.await(5, TimeUnit.SECONDS))
        val waiter = requireNotNull(waitingThread.get())
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (waiter.state != Thread.State.BLOCKED && System.nanoTime() < deadline) Thread.yield()
        assertEquals(Thread.State.BLOCKED, waiter.state)
        cancelledJob.cancel()
        releaseAction.countDown()
        blocker.await()

        assertTrue(commitJob.await() is CancellationException)
        assertFalse(writeStarted.get())
    }

    @Test fun canceledLeaderDoesNotLeaveStaleFlight() = runBlocking {
        val sync = ChxWorkSync()
        val key = key()
        val started = CompletableDeferred<Unit>()
        val canceled = async {
            sync.run(key, {}, { started.complete(Unit); kotlinx.coroutines.awaitCancellation() })
        }
        started.await()
        canceled.cancelAndJoin()

        assertTrue(canceled.isCancelled)
        assertEquals("重新同步", sync.run(key, {}, { "重新同步" }))
    }

    private suspend fun readAndCommit(
        sync: ChxWorkSync,
        key: ChxWorkSync.Key,
        item: ChxWorkItem,
        listedAt: Long,
        load: suspend () -> ChxWorkDetailParseResult?,
    ): Long {
        var result = 0L
        sync.run(key, {}, { details ->
            result = details.deadline(course, item, listedAt, {}, load)
            sync.commit(details, null, {}) { "完成" }
        })
        return result
    }

    private fun key(uid: String = "A") = ChxWorkSync.Key(
        accountVersion = 1,
        chxVersion = 2,
        identity = ChxRequestControl.Identity(epoch = if (uid == "A") 1 else 2, uid = uid),
    )
}
