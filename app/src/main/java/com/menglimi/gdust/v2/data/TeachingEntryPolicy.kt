package com.menglimi.gdust.v2.data

/** Two approved teaching entry variants; URLs remain owned by [SchoolLoginWeb] and [ChxSso]. */
internal enum class TeachingEntry {
    CAMPUS,
    PUBLIC,

    ;

    internal fun other(): TeachingEntry = when (this) {
        CAMPUS -> PUBLIC
        PUBLIC -> CAMPUS
    }
}

/** Failure classes eligible for an automatic entry switch. Authentication is always user-driven. */
internal enum class TeachingEntryFailure {
    LOAD,
    HEALTH_CHECK,
    AUTHENTICATION_REQUIRED,
}

/**
 * Bounded, URL-free policy for the two teaching entry points.
 * The automatic-attempt set is persisted separately from the current selection so rotation does not
 * infer history from a single boolean or replay a one-time CAS ticket.
 */
internal class TeachingEntryPolicy(
    savedAttempts: List<String>? = null,
    current: TeachingEntry = TeachingEntry.CAMPUS,
) {
    private val attemptedAutomatic = TeachingEntry.entries
        .filter { it.name in savedAttempts.orEmpty() }
        .toMutableSet()

    var current: TeachingEntry = current
        private set

    fun snapshot(): List<String> = TeachingEntry.entries
        .filter { it in attemptedAutomatic }
        .map { it.name }

    fun wasAutomaticallyAttempted(entry: TeachingEntry): Boolean = entry in attemptedAutomatic

    /** Claims the initial campus-network attempt once for a fresh service round. */
    fun firstAutomaticAttempt(): TeachingEntry? {
        if (attemptedAutomatic.isNotEmpty()) return null
        attemptedAutomatic += TeachingEntry.CAMPUS
        current = TeachingEntry.CAMPUS
        return current
    }

    /** 加载或验证失败都不自动换页，保留用户当前的认证入口。 */
    fun automaticFallbackAfterFailure(
        failed: TeachingEntry,
        failure: TeachingEntryFailure,
    ): TeachingEntry? = null

    /** Manual switching is bidirectional and deliberately independent of the automatic budget. */
    fun manualSwitch(from: TeachingEntry = current): TeachingEntry = from.other().also { current = it }
}
