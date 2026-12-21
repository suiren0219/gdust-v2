package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 门户、教务与后台同步共用；网络读取到快照落盘始终处于同一个串行区间。 */
internal class ScheduleSyncCoordinator(
    private val guard: SessionGuard,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }

    /** 阻塞写盘不占用调用方线程；会话校验和实际提交之间不能插入退出或换号。 */
    suspend fun persist(version: Long, save: () -> Unit) {
        currentCoroutineContext().ensureActive()
        withContext(dispatcher) {
            currentCoroutineContext().ensureActive()
            guard.withCurrent(version, save)
        }
        currentCoroutineContext().ensureActive()
        guard.withCurrent(version) { }
    }
}
