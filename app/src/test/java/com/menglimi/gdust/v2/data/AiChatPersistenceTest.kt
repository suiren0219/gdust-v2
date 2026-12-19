package com.menglimi.gdust.v2.data

import com.menglimi.gdust.v2.ui.screens.AiChatLine
import com.menglimi.gdust.v2.ui.screens.archiveCurrentAiChat
import com.menglimi.gdust.v2.ui.screens.encodeAiChat
import com.menglimi.gdust.v2.ui.screens.isValidAiChatArchive
import java.util.ArrayDeque
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test

class AiChatPersistenceTest {
    /** 显式推进真实 worker，不依赖 sleep 或新增 coroutines-test 依赖。 */
    private class PausedDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks.addLast(block)
        }
        fun drain() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }

    private class Fixture(val dispatcher: PausedDispatcher = PausedDispatcher()) {
        val guard = SessionGuard()
        var account = "account-a"
        var disk: String? = null
        var history: String? = null
        var allowWrites = true
        var allowArchive = true
        val writes = mutableListOf<String>()
        val persistence = AiChatPersistence(
            guard = guard,
            currentAccount = { account },
            readCurrent = { disk },
            writeCurrent = {
                writes += it
                if (allowWrites) disk = it
                allowWrites
            },
            archiveAndReset = { archive, current ->
                if (allowArchive && isValidAiChatArchive(archive, current, history)) {
                    history = archive
                    disk = "[]"
                    true
                } else false
            },
            dispatcher = dispatcher,
        )
    }

    private val question = listOf(AiChatLine(1, "user", "本轮问题"))
    private val answered = question + AiChatLine(2, "assistant", "本轮回答")

    @Test fun handedOffSaveSurvivesPageScopeCancellationAndActivityRestore() {
        val fixture = Fixture()
        val pageDispatcher = PausedDispatcher()
        val page = CoroutineScope(SupervisorJob() + pageDispatcher)
        val json = encodeAiChat(answered)
        var accepted = false
        page.launch { accepted = fixture.persistence.enqueue(0, fixture.account, json) }
        pageDispatcher.drain()
        // 页面交接完便销毁；持久化 dispatcher 此时还没有推进。
        page.cancel()

        assertTrue(accepted)
        assertNull(fixture.disk)
        assertEquals(json, fixture.persistence.read())
        fixture.dispatcher.drain()
        assertEquals(json, fixture.disk)
        assertEquals(listOf(json), fixture.writes)
    }

    @Test fun rapidUpdatesCoalesceAndLaterSaveCannotBeOvertakenByOldWorker() {
        val fixture = Fixture()
        assertTrue(fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question)))
        assertTrue(fixture.persistence.enqueue(0, fixture.account, encodeAiChat(answered)))
        fixture.dispatcher.drain()
        assertEquals(listOf(encodeAiChat(answered)), fixture.writes)

        val newer = answered + AiChatLine(3, "user", "后续问题")
        assertTrue(fixture.persistence.enqueue(0, fixture.account, encodeAiChat(newer)))
        fixture.dispatcher.drain()
        assertEquals(encodeAiChat(newer), fixture.disk)
        assertEquals(2, fixture.writes.size)
    }

    @Test fun versionChangeDropsQueuedSnapshotAndDoesNotCancelFutureSaves() {
        val fixture = Fixture()
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question))
        fixture.guard.withCurrent(0) {
            fixture.guard.invalidate()
            fixture.account = "account-b"
            fixture.disk = "[]"
        }
        fixture.dispatcher.drain()
        assertTrue(fixture.writes.isEmpty())
        assertEquals("[]", fixture.persistence.read())
        assertFalse(fixture.persistence.enqueue(0, "account-a", encodeAiChat(answered)))
        assertTrue(fixture.persistence.enqueue(1, "account-b", encodeAiChat(answered)))
        fixture.dispatcher.drain()
        assertEquals(encodeAiChat(answered), fixture.disk)
    }

    @Test fun accountMismatchAtCommitIsRejectedEvenWhenVersionDidNotChange() {
        val fixture = Fixture()
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question))
        fixture.guard.withCurrent(0) {
            fixture.account = "account-b"
            fixture.disk = "[]"
        }
        fixture.dispatcher.drain()
        assertTrue(fixture.writes.isEmpty())
        assertFalse(fixture.persistence.enqueue(0, "account-a", encodeAiChat(answered)))
        assertEquals("[]", fixture.persistence.read())
    }

    @Test fun archiveBeforeFirstDiskSaveUsesLatestSnapshotAndClearsOldWorker() {
        val fixture = Fixture()
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question))
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(answered))
        val archive = archiveCurrentAiChat(null, answered, 10L, "archived")!!

        assertNull(fixture.disk)
        assertTrue(fixture.persistence.archive(archive))
        assertEquals(archive, fixture.history)
        fixture.dispatcher.drain()
        assertEquals("[]", fixture.disk)
        assertEquals("[]", fixture.persistence.read())
        assertTrue(fixture.writes.isEmpty())

        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question))
        fixture.dispatcher.drain()
        assertEquals(encodeAiChat(question), fixture.disk)
        assertEquals(archive, fixture.history)
    }

    @Test fun rejectedOrFailedArchiveRetainsLatestAndPendingMessages() {
        val fixture = Fixture()
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(answered))
        val partialArchive = archiveCurrentAiChat(null, question, 10L, "partial")!!
        assertFalse(fixture.persistence.archive(partialArchive))
        val archive = archiveCurrentAiChat(null, answered, 10L, "complete")!!
        fixture.allowArchive = false
        assertFalse(fixture.persistence.archive(archive))
        assertEquals(encodeAiChat(answered), fixture.persistence.read())
        fixture.dispatcher.drain()
        assertEquals(encodeAiChat(answered), fixture.disk)
        assertNull(fixture.history)
    }

    @Test fun synchronousResetSupersedesOldPendingSave() {
        val fixture = Fixture()
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(answered))
        assertTrue(fixture.persistence.saveNow("[]"))
        fixture.dispatcher.drain()
        assertEquals(listOf("[]"), fixture.writes)
        assertEquals("[]", fixture.disk)
        assertEquals("[]", fixture.persistence.read())
    }

    @Test fun failedDiskWriteRetainsMessagesAndDoesNotDisableLaterSaves() {
        val fixture = Fixture()
        fixture.allowWrites = false
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(question))
        fixture.dispatcher.drain()
        assertNull(fixture.disk)
        assertEquals(encodeAiChat(question), fixture.persistence.read())
        fixture.allowWrites = true
        fixture.persistence.enqueue(0, fixture.account, encodeAiChat(answered))
        fixture.dispatcher.drain()
        assertEquals(encodeAiChat(answered), fixture.disk)
    }

    @Test fun accountSwitchCannotPassBetweenWorkerValidationAndDiskWrite() {
        val guard = SessionGuard()
        val dispatcher = PausedDispatcher()
        val writeEntered = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        val switchStarted = CountDownLatch(1)
        val switchFinished = AtomicBoolean(false)
        val saved = mutableListOf<Pair<String, String>>()
        var account = "account-a"
        val persistence = AiChatPersistence(
            guard, { account }, { null },
            writeCurrent = { json ->
                writeEntered.countDown()
                check(releaseWrite.await(5, TimeUnit.SECONDS))
                saved += account to json
                true
            },
            archiveAndReset = { _, _ -> false },
            dispatcher = dispatcher,
        )
        val pool = Executors.newFixedThreadPool(2)
        try {
            assertTrue(persistence.enqueue(0, "account-a", "old"))
            val worker = pool.submit { dispatcher.drain() }
            assertTrue(writeEntered.await(5, TimeUnit.SECONDS))
            val switch = pool.submit {
                switchStarted.countDown()
                synchronized(guard) {
                    guard.invalidate()
                    account = "account-b"
                    switchFinished.set(true)
                }
            }
            assertTrue(switchStarted.await(5, TimeUnit.SECONDS))
            assertFalse(switchFinished.get())
            releaseWrite.countDown()
            worker.get(5, TimeUnit.SECONDS)
            switch.get(5, TimeUnit.SECONDS)
            assertEquals(listOf("account-a" to "old"), saved)
            assertFalse(persistence.enqueue(0, "account-a", "late"))
            assertTrue(persistence.enqueue(1, "account-b", "new"))
            dispatcher.drain()
            assertEquals(listOf("account-a" to "old", "account-b" to "new"), saved)
        } finally {
            releaseWrite.countDown()
            pool.shutdownNow()
        }
    }
}
