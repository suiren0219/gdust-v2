package com.menglimi.gdust.v2.data

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleSyncCoordinatorTest {
    @Test
    fun staleSessionCannotPersistSchedule() = runBlocking {
        val guard = SessionGuard()
        val coordinator = ScheduleSyncCoordinator(guard)
        var saved = false
        guard.invalidate()

        try {
            coordinator.persist(0) { saved = true }
        } catch (_: CancellationException) {
            // Expected: the old sync generation is rejected before disk I/O.
        }

        assertFalse(saved)
        coordinator.persist(1) { saved = true }
        assertTrue(saved)
    }

    @Test
    fun blockingPersistenceRunsOnConfiguredIoDispatcher() = runBlocking {
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "schedule-sync-io").apply { isDaemon = true }
        }
        val dispatcher = executor.asCoroutineDispatcher()
        try {
            val coordinator = ScheduleSyncCoordinator(SessionGuard(), dispatcher)
            val threadName = AtomicReference<String>()
            coordinator.persist(0) { threadName.set(Thread.currentThread().name) }
            assertTrue(threadName.get().startsWith("schedule-sync-io"))
        } finally {
            dispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun concurrentSyncSnapshotsNeverOverlapInsideCoordinator() = runBlocking {
        val coordinator = ScheduleSyncCoordinator(SessionGuard())
        val active = AtomicInteger()
        val maximum = AtomicInteger()

        coroutineScope {
            (1..32).map {
                async {
                    coordinator.withLock {
                        val now = active.incrementAndGet()
                        maximum.updateAndGet { old -> maxOf(old, now) }
                        Thread.sleep(1)
                        active.decrementAndGet()
                    }
                }
            }.awaitAll()
        }

        assertEquals(0, active.get())
        assertEquals(1, maximum.get())
    }
}
