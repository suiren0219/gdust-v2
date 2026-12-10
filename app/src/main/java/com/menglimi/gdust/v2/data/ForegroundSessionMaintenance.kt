package com.menglimi.gdust.v2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 前台恢复与课表自动同步分开；每个账号版本限频，单服务失败不阻塞其余服务。 */
internal class ForegroundSessionMaintenance(
    private val now: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private val mutex = Mutex()
    private var lastVersion: Long? = null
    private var lastAttempt: Long? = null
    private var lastServices: Set<SchoolService> = emptySet()

    suspend fun run(
        version: Long,
        hasContext: () -> Boolean,
        checkCurrent: () -> Unit,
        probe: suspend (SchoolService) -> Boolean?,
        canRenew: (SchoolService) -> Boolean,
        renew: suspend (List<SchoolService>) -> Map<SchoolService, Result<Unit>>,
        services: Set<SchoolService> = SchoolService.entries.toSet(),
    ): Set<SchoolService> = mutex.withLock {
        checkCurrent()
        if (services.isEmpty() || !hasContext()) return@withLock emptySet()
        val time = now()
        if (lastVersion == version && lastServices == services &&
            lastAttempt?.let { time - it in 0 until INTERVAL_MILLIS } == true) {
            return@withLock emptySet()
        }
        lastVersion = version
        lastAttempt = time
        lastServices = services.toSet()
        try {
            val ready = linkedSetOf<SchoolService>()
            val missing = mutableListOf<SchoolService>()
            for (service in SchoolService.entries.filter { it in services }) {
                checkCurrent()
                val alive = try {
                    probe(service)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (mismatch: SchoolAccountMismatchException) {
                    throw mismatch
                } catch (_: Exception) {
                    null
                }
                checkCurrent()
                if (alive == true) ready += service
                else if (alive == false && canRenew(service)) missing += service
            }
            if (missing.isNotEmpty()) {
                checkCurrent()
                val recovered = renew(missing)
                checkCurrent()
                ready += missing.filter { recovered[it]?.isSuccess == true }
            }
            return@withLock ready
        } catch (cancelled: CancellationException) {
            // 离开前台或打开登录页的取消不占用下次前台重试额度。
            if (lastVersion == version && lastAttempt == time) lastAttempt = null
            throw cancelled
        }
    }

    companion object {
        const val INTERVAL_MILLIS = 5 * 60_000L
    }
}
