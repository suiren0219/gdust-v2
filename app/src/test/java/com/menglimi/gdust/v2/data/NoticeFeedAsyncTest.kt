package com.menglimi.gdust.v2.data

import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeFeedAsyncTest {
    @Test
    fun initialRestoreCannotCancelARefreshStartedWhileReadingTheSession() {
        val io = QueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val session = PortalSession("account-a", "synthetic-token", 0L)
            val latest = listOf(notice("最新通知"))
            var fetches = 0
            val feed = NoticeFeed(
                currentSession = { session },
                fetch = { _, _ -> fetches++; latest },
                fetchAcademic = { emptyList() },
                clock = { 2_000L },
                loadSnapshot = { DataSnapshot(listOf(notice("旧缓存")), 1_000L) },
                ioDispatcher = io,
            )
            val restore = scope.launch { feed.restoreInitialAsync() }
            feed.refresh(scope)
            io.drain()
            assertTrue(restore.isCompleted)
            assertEquals(1, fetches)
            assertEquals(latest, feed.state.value.notices)
            assertEquals(2_000L, feed.state.value.updatedAt)
            assertFalse(feed.state.value.loading)
        } finally {
            scope.cancel()
            io.drain()
        }
    }

    @Test
    fun initialRestoreCannotSwitchBackAfterTheUserSelectsAnotherSource() {
        val io = QueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val feed = NoticeFeed(
                currentSession = { PortalSession("account-a", "synthetic-token", 0L) },
                fetch = { _, _ -> error("No fetch expected") },
                fetchAcademic = { error("No fetch expected") },
                loadSnapshot = { DataSnapshot(listOf(notice("旧门户缓存")), 1_000L) },
                ioDispatcher = io,
            )
            scope.launch { feed.restoreInitialAsync() }
            feed.select(NoticeSource.ACADEMIC)
            io.drain()
            assertEquals(NoticeFeedState(source = NoticeSource.ACADEMIC), feed.state.value)
        } finally {
            scope.cancel()
            io.drain()
        }
    }

    @Test
    fun initialRestoreCannotRepopulateAfterClear() {
        val io = QueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val feed = NoticeFeed(
                currentSession = { PortalSession("account-a", "synthetic-token", 0L) },
                fetch = { _, _ -> emptyList() },
                fetchAcademic = { emptyList() },
                loadSnapshot = { DataSnapshot(listOf(notice("旧缓存")), 1_000L) },
                ioDispatcher = io,
            )
            scope.launch { feed.restoreInitialAsync() }
            feed.clear()
            io.drain()
            assertEquals(NoticeFeedState(), feed.state.value)
        } finally {
            scope.cancel()
            io.drain()
        }
    }

    @Test
    fun delayedCommitCannotRebuildLoggedOutCacheOrOverwriteAnotherAccount() {
        listOf(false, true).forEach { switchAccount ->
            val io = QueuedDispatcher()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val guard = SessionGuard()
                val expectedVersion = guard.current()
                var session: PortalSession? = PortalSession("account-a", "synthetic-token", expectedVersion)
                val saved = mutableMapOf("account-b" to listOf(notice("B的原缓存")))
                var commitAttempts = 0
                val feed = NoticeFeed(
                    currentSession = { session },
                    fetch = { _, _ -> listOf(notice("A的迟到通知")) },
                    fetchAcademic = { emptyList() },
                    ioDispatcher = io,
                    commitSnapshot = { expectedSession, _, snapshot ->
                        commitAttempts++
                        guard.withCurrent(expectedVersion) {
                            check(expectedSession == session)
                            saved[checkNotNull(session).account] = snapshot.data
                        }
                    },
                )
                feed.refresh(scope)
                io.runNext()
                val nextVersion = guard.invalidate()
                session = if (switchAccount) PortalSession("account-b", "synthetic-b", nextVersion) else null
                saved.remove("account-a")
                io.drain()
                assertEquals(1, commitAttempts)
                assertEquals(setOf("account-b"), saved.keys)
                assertEquals(listOf(notice("B的原缓存")), saved["account-b"])
                assertTrue(feed.state.value.notices.isEmpty())
            } finally {
                scope.cancel()
                io.drain()
            }
        }
    }

    @Test
    fun currentSessionCommitReceivesTheIdentityThatFetchedTheSnapshot() {
        val io = QueuedDispatcher()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val session = PortalSession("account-a", "synthetic-token", 0L)
            var committed: PortalSession? = null
            var legacyWrites = 0
            val feed = NoticeFeed(
                currentSession = { session },
                fetch = { _, _ -> listOf(notice("通知")) },
                fetchAcademic = { emptyList() },
                saveSnapshot = { _, _ -> legacyWrites++ },
                ioDispatcher = io,
                commitSnapshot = { identity, _, _ -> committed = identity },
            )
            feed.refresh(scope)
            io.drain()
            assertEquals(session, committed)
            assertEquals(0, legacyWrites)
            assertEquals(listOf(notice("通知")), feed.state.value.notices)
            assertFalse(feed.state.value.loading)
        } finally {
            scope.cancel()
            io.drain()
        }
    }

    private fun notice(title: String) = Notice(
        title, "https://example.invalid/notice", "门户通知", "测试部门", 1_000L,
    )

    private class QueuedDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks.addLast(block)
        }

        fun runNext() = tasks.removeFirst().run()

        fun drain() {
            while (tasks.isNotEmpty()) runNext()
        }
    }
}
