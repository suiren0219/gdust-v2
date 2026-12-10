package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.ArrayDeque

/** 合成异常、临时私有目录和手动调度器；不访问 Android、设备或网络。 */
class ActivityLogSupportTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun defaultsOffAndDoesNotCreateLogFiles() {
        val fixture = fixture()
        fixture.core.record(entry())
        fixture.core.recordCrash(IOException("synthetic-private-message"))
        assertFalse(fixture.core.isEnabled())
        assertTrue(fixture.tasks.isEmpty())
        assertEquals("", fixture.core.snapshot())
        assertTrue(fixture.directory.listFiles().orEmpty().isEmpty())
    }

    @Test fun enabledPreferenceSurvivesRecreationAndClear() {
        val fixture = fixture()
        assertTrue(fixture.core.setEnabled(true))
        assertTrue(ActivityLogCore(fixture.store, {}).isEnabled())
        fixture.core.clear()
        assertTrue(ActivityLogCore(fixture.store, {}).isEnabled())
        fixture.core.setEnabled(false)
        assertFalse(ActivityLogCore(fixture.store, {}).isEnabled())
    }

    @Test fun ordinaryEventsWaitForSchedulerAndSnapshotFlushesAcceptedEvents() {
        val fixture = fixture()
        fixture.core.setEnabled(true)
        fixture.core.record(entry())
        assertEquals("", fixture.store.snapshot())
        assertTrue(fixture.core.snapshot().contains("\tAPP\tOPEN\tSUCCESS"))
        fixture.runAll()
        assertEquals(1, fixture.core.snapshot().lineSequence().count { it.isNotBlank() })
    }

    @Test fun unknownTokensCannotCarryPrivateText() {
        val marker = "synthetic-private-value"
        val text = ActivityLogFormatter.format(ActivityLogEntry(marker, marker, marker), 7)
        assertEquals("7\tOTHER\tOTHER\tOTHER", text)
        assertFalse(text.contains(marker))
    }

    @Test fun everyDeclaredFixedTokenIsAccepted() {
        for (category in ActivityLogCategory.entries) {
            assertEquals("1\t${category.name}\tOPEN\tSUCCESS", ActivityLogFormatter.format(entry(category = category.name), 1))
        }
        for (event in ActivityLogEvent.entries) {
            assertEquals("1\tAPP\t${event.name}\tSUCCESS", ActivityLogFormatter.format(entry(event = event.name), 1))
        }
        for (outcome in ActivityLogOutcome.entries) {
            assertEquals("1\tAPP\tOPEN\t${outcome.name}", ActivityLogFormatter.format(entry(outcome = outcome.name), 1))
        }
    }

    @Test fun failureNeverReadsMessageToStringOrFilename() {
        val error = object : RuntimeException() {
            override val message: String get() = throw AssertionError("message must not be read")
            override fun toString(): String = throw AssertionError("toString must not be read")
        }
        error.stackTrace = arrayOf(StackTraceElement("example.SafeClass", "safeMethod", "synthetic-private-filename", 19))
        val text = ActivityLogFormatter.format(entry(error = error), 1)
        assertTrue(text.contains("example.SafeClass#safeMethod@19"))
        assertFalse(text.contains("synthetic-private"))
        assertTrue(text.contains("exception="))
    }

    @Test fun causeMessagesAndSuppressedErrorsAreOmittedAndDepthAndFramesAreBounded() {
        var error: Throwable = IOException("synthetic-private-root")
        repeat(8) { error = IllegalStateException("synthetic-private-cause", error) }
        var cursor: Throwable? = error
        while (cursor != null) {
            cursor.stackTrace = Array(20) { StackTraceElement("example.Frame", "method", "synthetic-private-file", it) }
            cursor = cursor.cause
        }
        error.addSuppressed(IOException("synthetic-private-suppressed"))
        val text = ActivityLogFormatter.format(entry(error = error), 1)
        assertFalse(text.contains("synthetic-private"))
        assertEquals(ActivityLogFormatter.MAX_CAUSES - 1, Regex("->").findAll(text).count())
        assertEquals(ActivityLogFormatter.MAX_CAUSES * ActivityLogFormatter.MAX_FRAMES_PER_CAUSE, Regex("#method@").findAll(text).count())
    }

    @Test fun cyclicAndHostileCauseDoNotEscapeFormatting() {
        val cyclic = object : RuntimeException() {
            override val cause: Throwable get() = this
        }
        assertFalse(ActivityLogFormatter.format(entry(error = cyclic), 1).contains("->"))
        val hostile = object : RuntimeException() {
            override val cause: Throwable get() = throw OutOfMemoryError()
            override fun getStackTrace(): Array<StackTraceElement> = throw OutOfMemoryError()
        }
        assertTrue(ActivityLogFormatter.format(entry(error = hostile), 1).contains("exception="))
    }

    @Test fun logRotationAndLineLimitsIncludeNewlineAndKeepNewestRecords() {
        val directory = temporary.newFolder()
        val store = ActivityLogStore(directory, maxFileBytes = 128, maxLineBytes = 32)
        repeat(100) { store.append("event-$it-" + "x".repeat(100)) }
        val logs = directory.listFiles().orEmpty()
        assertEquals(2, logs.size)
        assertTrue(logs.all { it.length() <= 128 })
        assertTrue(store.snapshot().toByteArray(Charsets.UTF_8).size <= 256)
        assertTrue(store.snapshot().contains("event-99-"))
        assertFalse(store.snapshot().contains("event-0-"))
        assertTrue(store.snapshot().lineSequence().all { it.toByteArray(Charsets.UTF_8).size <= 31 })
    }

    @Test fun multibyteTruncationDoesNotSplitUtf8AndEmbeddedNewlinesDoNotInjectRecords() {
        val store = ActivityLogStore(temporary.newFolder(), maxFileBytes = 32, maxLineBytes = 8)
        store.append("\n\r" + "界".repeat(20))
        val text = store.snapshot()
        assertFalse(text.contains('\uFFFD'))
        assertFalse(text.contains('\r'))
        assertEquals(1, text.count { it == '\n' })
        assertTrue(text.toByteArray(Charsets.UTF_8).size <= 8)
    }

    @Test fun disableInvalidatesQueuedWritesButKeepsWrittenHistoryVisible() {
        val fixture = fixture()
        fixture.core.setEnabled(true)
        fixture.core.record(entry(event = "OPEN"))
        fixture.runAll()
        fixture.core.record(entry(event = "CLOSE"))
        fixture.core.setEnabled(false)
        fixture.runAll()
        fixture.core.record(entry(event = "SAVE"))
        val history = fixture.core.snapshot()
        assertTrue(history.contains("\tOPEN\t"))
        assertFalse(history.contains("\tCLOSE\t"))
        assertFalse(history.contains("\tSAVE\t"))
    }

    @Test fun clearInvalidatesQueuedWritesAndRemovesCrashWithoutChangingPreference() {
        val fixture = fixture()
        fixture.core.setEnabled(true)
        fixture.core.record(entry())
        fixture.core.recordCrash(IOException("synthetic-private"))
        fixture.core.clear()
        fixture.runAll()
        assertEquals("", fixture.core.snapshot())
        assertTrue(fixture.core.isEnabled())
        assertTrue(fixture.store.readEnabled())
    }

    @Test fun recordBeingFormattedCannotReturnAfterClearOrDisableAndReenable() {
        for (disable in listOf(false, true)) {
            val fixture = fixture()
            fixture.core.setEnabled(true)
            val error = object : RuntimeException() {
                override fun getStackTrace(): Array<StackTraceElement> {
                    if (disable) {
                        fixture.core.setEnabled(false)
                        fixture.core.setEnabled(true)
                    } else fixture.core.clear()
                    return emptyArray()
                }
            }
            fixture.core.record(entry(error = error))
            fixture.runAll()
            assertEquals("", fixture.core.snapshot())
        }
    }

    @Test fun newEventsAfterClearAreNotLostToOldScheduledDrain() {
        val fixture = fixture()
        fixture.core.setEnabled(true)
        fixture.core.record(entry(event = "OPEN"))
        fixture.core.clear()
        fixture.core.record(entry(event = "SAVE"))
        fixture.runAll()
        val text = fixture.core.snapshot()
        assertFalse(text.contains("\tOPEN\t"))
        assertTrue(text.contains("\tSAVE\t"))
    }

    @Test fun boundedPendingQueueDropsOldestAndSchedulesOnlyOneDrain() {
        val fixture = fixture(maxPendingRecords = 2)
        fixture.core.setEnabled(true)
        fixture.core.record(entry(event = "OPEN"))
        fixture.core.record(entry(event = "SAVE"))
        fixture.core.record(entry(event = "CLOSE"))
        assertEquals(1, fixture.tasks.size)
        fixture.runAll()
        val text = fixture.core.snapshot()
        assertFalse(text.contains("\tOPEN\t"))
        assertTrue(text.contains("\tSAVE\t"))
        assertTrue(text.contains("\tCLOSE\t"))
    }

    @Test fun synchronousCrashSurvivesOrdinaryRotationRecreationAndDisable() {
        val fixture = fixture(maxFileBytes = 128, maxLineBytes = 64)
        fixture.core.setEnabled(true)
        fixture.core.recordCrash(IOException("synthetic-private"))
        assertTrue(File(fixture.directory, ActivityLogStore.CRASH_FILE_NAME).isFile)
        repeat(100) {
            fixture.core.record(entry())
            fixture.runAll()
        }
        fixture.core.setEnabled(false)
        val recreated = ActivityLogCore(fixture.store, {})
        val text = recreated.snapshot()
        assertTrue(text.contains("# latest_uncaught"))
        assertTrue(text.contains("\tUNCAUGHT\tFAILED"))
        assertFalse(text.contains("synthetic-private"))
        recreated.clear()
        assertEquals("", recreated.snapshot())
    }

    @Test fun rejectedSchedulingAndUnavailableStorageDoNotEscapeAndEnableFailsClosed() {
        val directory = temporary.newFolder()
        val store = ActivityLogStore(directory)
        val core = ActivityLogCore(store, { throw OutOfMemoryError() })
        core.setEnabled(true)
        core.record(entry())
        assertEquals("", core.snapshot())
        val fileAsDirectory = temporary.newFile()
        val unavailable = ActivityLogCore(ActivityLogStore(fileAsDirectory), {})
        assertTrue(runCatching { unavailable.setEnabled(true) }.exceptionOrNull() is IOException)
        unavailable.record(entry())
        unavailable.recordCrash(IOException("synthetic-private"))
        unavailable.clear()
        assertFalse(unavailable.isEnabled())
        assertEquals("", unavailable.snapshot())
    }

    @Test fun uncaughtHandlerDelegatesOriginalObjectsEvenWhenCrashWriterFails() {
        val expectedThread = Thread.currentThread()
        val expectedError = IOException("synthetic-private")
        var calls = 0
        val handler = ActivityLogUncaughtHandler(Thread.UncaughtExceptionHandler { thread, error ->
            assertSame(expectedThread, thread)
            assertSame(expectedError, error)
            calls++
        }) { throw OutOfMemoryError() }
        handler.uncaughtException(expectedThread, expectedError)
        assertEquals(1, calls)
    }

    @Test fun uncaughtHandlerDoesNotSwallowPredecessorFailureOrRecurseThroughWriter() {
        val predecessorError = AssertionError("synthetic-predecessor")
        val throwing = ActivityLogUncaughtHandler(Thread.UncaughtExceptionHandler { _, _ -> throw predecessorError }) { }
        assertSame(predecessorError, runCatching {
            throwing.uncaughtException(Thread.currentThread(), IOException())
        }.exceptionOrNull())
        var writes = 0
        var delegated = 0
        lateinit var recursive: ActivityLogUncaughtHandler
        recursive = ActivityLogUncaughtHandler(Thread.UncaughtExceptionHandler { _, _ -> delegated++ }) { error ->
            writes++
            recursive.uncaughtException(Thread.currentThread(), error)
        }
        recursive.uncaughtException(Thread.currentThread(), IOException())
        assertEquals(1, writes)
        assertEquals(2, delegated)
    }

    @Test fun failedDisableStopsMemoryRecordingAndCanRetryPersistence() {
        val storage = FailingStorage().apply { enabled = true }
        val tasks = ArrayDeque<Runnable>()
        val core = ActivityLogCore(storage, { tasks.addLast(it) })
        core.record(entry())
        storage.writeFailure = IOException("synthetic-write-failure")
        assertSame(storage.writeFailure, runCatching { core.setEnabled(false) }.exceptionOrNull())
        assertFalse(core.isEnabled())
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
        assertEquals("", storage.text)
        assertTrue(storage.enabled)

        storage.writeFailure = null
        core.setEnabled(false)
        assertFalse(storage.enabled)
        assertFalse(ActivityLogCore(storage, {}).isEnabled())
    }

    @Test fun explicitSnapshotReportsReadAndPendingWriteFailures() {
        val storage = FailingStorage()
        val core = ActivityLogCore(storage, {})
        core.setEnabled(true)
        val readFailure = IOException("synthetic-read-failure")
        storage.readFailure = readFailure
        assertSame(readFailure, runCatching { core.snapshot() }.exceptionOrNull())
        storage.readFailure = null
        core.record(entry())
        storage.appendFailure = IOException("synthetic-append-failure")
        assertSame(storage.appendFailure, runCatching { core.snapshot() }.exceptionOrNull())
    }

    @Test fun failedClearReportsFailureAndInvalidatesOldQueuedWrites() {
        val storage = FailingStorage().apply { text = "existing-history\n" }
        val tasks = ArrayDeque<Runnable>()
        val core = ActivityLogCore(storage, { tasks.addLast(it) })
        core.setEnabled(true)
        core.record(entry(event = "OPEN"))
        storage.clearFailure = IOException("synthetic-clear-failure")
        assertSame(storage.clearFailure, runCatching { core.clear() }.exceptionOrNull())
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
        assertEquals("existing-history\n", core.snapshot())
        storage.clearFailure = null
        core.clear()
        core.record(entry(event = "SAVE"))
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
        assertTrue(core.snapshot().contains("\tSAVE\t"))
        assertFalse(core.snapshot().contains("\tOPEN\t"))
    }

    @Test fun backgroundAndCrashWriteFailuresRemainBestEffort() {
        val storage = FailingStorage()
        val tasks = ArrayDeque<Runnable>()
        val core = ActivityLogCore(storage, { tasks.addLast(it) })
        core.setEnabled(true)
        storage.appendFailure = IOException("synthetic-append-failure")
        core.record(entry())
        while (tasks.isNotEmpty()) tasks.removeFirst().run()
        core.recordCrash(IOException("synthetic-private-message"))
        assertEquals("", core.snapshot())
        assertTrue(core.isEnabled())
    }

    private class FailingStorage : ActivityLogStorage {
        var enabled = false
        var text = ""
        var writeFailure: IOException? = null
        var appendFailure: IOException? = null
        var readFailure: IOException? = null
        var clearFailure: IOException? = null

        override fun readEnabled() = enabled
        override fun writeEnabled(enabled: Boolean) {
            writeFailure?.let { throw it }
            this.enabled = enabled
        }
        override fun append(line: String) {
            appendFailure?.let { throw it }
            text += line + "\n"
        }
        override fun writeCrash(line: String) = append(line)
        override fun snapshot(): String {
            readFailure?.let { throw it }
            return text
        }
        override fun clear() {
            clearFailure?.let { throw it }
            text = ""
        }
    }

    private fun entry(
        category: String = "APP", event: String = "OPEN", outcome: String = "SUCCESS", error: Throwable? = null,
    ) = ActivityLogEntry(category, event, outcome, error)

    private fun fixture(
        maxPendingRecords: Int = 256,
        maxFileBytes: Int = ActivityLogStore.DEFAULT_MAX_FILE_BYTES,
        maxLineBytes: Int = ActivityLogStore.DEFAULT_MAX_LINE_BYTES,
    ): Fixture {
        val directory = temporary.newFolder()
        val store = ActivityLogStore(directory, maxFileBytes, maxLineBytes)
        val tasks = ArrayDeque<Runnable>()
        val core = ActivityLogCore(store, { tasks.addLast(it) }, { 1L }, maxPendingRecords)
        return Fixture(directory, store, core, tasks)
    }

    private data class Fixture(
        val directory: File,
        val store: ActivityLogStore,
        val core: ActivityLogCore,
        val tasks: ArrayDeque<Runnable>,
    ) {
        fun runAll() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }
}
