package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Repository 持有；页面销毁只取消请求，不取消已经交接的本机快照。 */
internal class AiChatPersistence(
    private val guard: SessionGuard,
    private val currentAccount: () -> String,
    private val readCurrent: () -> String?,
    private val writeCurrent: (String) -> Boolean,
    private val archiveAndReset: (String, String?) -> Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private data class Snapshot(val version: Long, val account: String, val json: String)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    // 以下状态与实际读写共用 SessionGuard 的监视器，归档后不存在锁外持有旧快照的 worker。
    private var latest: Snapshot? = null
    private var pending: Snapshot? = null
    private var draining = false

    fun enqueue(version: Long, account: String, json: String): Boolean = try {
        guard.withCurrent(version) {
            if (currentAccount() != account) return@withCurrent false
            val snapshot = Snapshot(version, account, json)
            latest = snapshot
            pending = snapshot
            if (!draining) {
                draining = true
                scope.launch { drain() }
            }
            true
        }
    } catch (_: CancellationException) {
        false
    }

    /** 新 Activity 可立即恢复已交接但尚未写盘的消息；失败的写盘也不清掉进程内快照。 */
    fun read(): String? = synchronized(guard) {
        currentSnapshot()?.json ?: readCurrent()
    }

    /** 兼容同步保存入口；成功写入代表明确替换当前会话，作废此前排队的保存。 */
    fun saveNow(json: String): Boolean = synchronized(guard) {
        if (!writeCurrent(json)) return@synchronized false
        latest = Snapshot(guard.current(), currentAccount(), json)
        pending = null
        true
    }

    /** 使用最新已接收快照归档；归档失败不丢消息，成功则同时清空旧队列和内存当前会话。 */
    fun archive(historyJson: String): Boolean = synchronized(guard) {
        val current = currentSnapshot()?.json ?: readCurrent()
        if (!archiveAndReset(historyJson, current)) return@synchronized false
        latest = Snapshot(guard.current(), currentAccount(), "[]")
        pending = null
        true
    }

    private fun currentSnapshot(): Snapshot? = latest?.takeIf {
        it.version == guard.current() && it.account == currentAccount()
    }

    private fun drain() {
        while (true) {
            synchronized(guard) {
                val snapshot = pending ?: run {
                    draining = false
                    return
                }
                pending = null
                try {
                    guard.withCurrent(snapshot.version) {
                        if (currentAccount() == snapshot.account) writeCurrent(snapshot.json)
                    }
                } catch (_: CancellationException) {
                    // 退出或换号的快照作废；worker 继续接收新会话，不取消整个进程队列。
                } catch (_: Exception) {
                    // 保留 latest 供页面重建恢复；下一次消息仍可正常入队并重试保存。
                }
            }
        }
    }
}
