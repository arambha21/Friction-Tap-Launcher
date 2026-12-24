package com.dd.friction.domain.model

import java.time.LocalDate

/** Per-package distraction open counts for [date]. */
data class DailyAppOpens(
    val date: LocalDate,
    val counts: Map<String, Int> = emptyMap(),
) {
    /** The count for [packageName] on [day]; an earlier date means zero opens today. */
    fun countOn(day: LocalDate, packageName: String): Int =
        if (day == date) counts[packageName] ?: 0 else 0

    fun increment(day: LocalDate, packageName: String): DailyAppOpens =
        if (day == date) {
            copy(counts = counts + (packageName to ((counts[packageName] ?: 0) + 1)))
        } else {
            DailyAppOpens(date = day, counts = mapOf(packageName to 1))
        }
}

/** Combined distraction usage, daily emergency opens, per-app counts, and active auto-freezes. */
data class UsageSnapshot(
    val dailyOpens: DailyCount? = null,
    val emergencyOpens: DailyCount? = null,
    val appOpens: DailyAppOpens? = null,
    val frozenUntilMillis: Map<String, Long> = emptyMap(),
) {
    fun emergenciesRemaining(day: LocalDate): Int =
        (FrictionSettings.DAILY_EMERGENCY_LIMIT - (emergencyOpens?.countOn(day) ?: 0)).coerceAtLeast(0)

    fun appOpensOn(day: LocalDate, packageName: String): Int =
        appOpens?.countOn(day, packageName) ?: 0

    fun freezeRemainingSeconds(packageName: String, nowEpochMillis: Long): Long {
        val until = frozenUntilMillis[packageName] ?: return 0L
        if (until <= nowEpochMillis) return 0L
        return (until - nowEpochMillis + MILLIS_BEFORE_CEIL) / MILLIS_PER_SECOND
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
        const val MILLIS_BEFORE_CEIL = 999L
    }
}
