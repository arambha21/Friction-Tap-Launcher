package com.dd.friction.data.usage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dd.friction.domain.model.DailyAppOpens
import com.dd.friction.domain.model.DailyCount
import com.dd.friction.domain.model.UsageSnapshot
import com.dd.friction.domain.repository.UsageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStoreUsageRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : UsageRepository {

    override val usage: Flow<UsageSnapshot> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toUsageSnapshot() }
        .distinctUntilChanged()

    override val dailyOpens: Flow<DailyCount?> = usage
        .map { it.dailyOpens }
        .distinctUntilChanged()

    override suspend fun recordOpen(
        day: LocalDate,
        packageName: String,
        nowEpochMillis: Long,
        freezeDurationMinutesForCount: (Int) -> Int,
        isEmergency: Boolean,
    ) {
        dataStore.edit { prefs ->
            val current = prefs.toUsageSnapshot()

            val nextDaily = current.dailyOpens?.increment(day) ?: DailyCount(day, 1)
            prefs[Keys.DATE] = nextDaily.date.toString()
            prefs[Keys.COUNT] = nextDaily.count

            if (isEmergency) {
                val nextEmergency = current.emergencyOpens?.increment(day) ?: DailyCount(day, 1)
                prefs[Keys.EMERGENCY_DATE] = nextEmergency.date.toString()
                prefs[Keys.EMERGENCY_COUNT] = nextEmergency.count
            }

            val nextAppOpens = current.appOpens?.increment(day, packageName)
                ?: DailyAppOpens(day, mapOf(packageName to 1))
            prefs[Keys.APP_OPENS_DATE] = nextAppOpens.date.toString()
            prefs[Keys.APP_OPENS_COUNTS] = encodeIntMap(nextAppOpens.counts)

            val opensForApp = nextAppOpens.countOn(day, packageName)
            val freezeMinutes = freezeDurationMinutesForCount(opensForApp)
            val updatedFrozen = current.frozenUntilMillis
                .filterValues { it > nowEpochMillis }
                .toMutableMap()
            if (freezeMinutes > 0) {
                updatedFrozen[packageName] = nowEpochMillis + freezeMinutes * MILLIS_PER_MINUTE
            } else {
                updatedFrozen.remove(packageName)
            }
            if (updatedFrozen.isEmpty()) {
                prefs.remove(Keys.FROZEN_UNTIL)
            } else {
                prefs[Keys.FROZEN_UNTIL] = encodeLongMap(updatedFrozen)
            }
        }
    }

    private fun Preferences.toUsageSnapshot(): UsageSnapshot = UsageSnapshot(
        dailyOpens = toDailyCount(Keys.DATE, Keys.COUNT),
        emergencyOpens = toDailyCount(Keys.EMERGENCY_DATE, Keys.EMERGENCY_COUNT),
        appOpens = toDailyAppOpens(),
        frozenUntilMillis = this[Keys.FROZEN_UNTIL]?.let(::decodeLongMap).orEmpty(),
    )

    private fun Preferences.toDailyCount(
        dateKey: Preferences.Key<String>,
        countKey: Preferences.Key<Int>,
    ): DailyCount? {
        val date = this[dateKey]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return null
        return DailyCount(date, this[countKey] ?: 0)
    }

    private fun Preferences.toDailyAppOpens(): DailyAppOpens? {
        val date = this[Keys.APP_OPENS_DATE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return null
        val counts = this[Keys.APP_OPENS_COUNTS]?.let(::decodeIntMap).orEmpty()
        return DailyAppOpens(date, counts)
    }

    // Plain newline-separated key=value encoding avoids reflection/serialization issues under R8.
    private fun encodeIntMap(map: Map<String, Int>): String =
        map.entries.joinToString(ENTRY_SEPARATOR) { (k, v) -> "$k$KV_SEPARATOR$v" }

    private fun decodeIntMap(raw: String): Map<String, Int> = buildMap {
        raw.lineSequence().forEach { line ->
            val sep = line.indexOf(KV_SEPARATOR)
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep)
            val value = line.substring(sep + 1).toIntOrNull() ?: return@forEach
            put(key, value)
        }
    }

    private fun encodeLongMap(map: Map<String, Long>): String =
        map.entries.joinToString(ENTRY_SEPARATOR) { (k, v) -> "$k$KV_SEPARATOR$v" }

    private fun decodeLongMap(raw: String): Map<String, Long> = buildMap {
        raw.lineSequence().forEach { line ->
            val sep = line.indexOf(KV_SEPARATOR)
            if (sep <= 0) return@forEach
            val key = line.substring(0, sep)
            val value = line.substring(sep + 1).toLongOrNull() ?: return@forEach
            put(key, value)
        }
    }

    private object Keys {
        val DATE = stringPreferencesKey("opens_date")
        val COUNT = intPreferencesKey("opens_count")
        val EMERGENCY_DATE = stringPreferencesKey("emergency_date")
        val EMERGENCY_COUNT = intPreferencesKey("emergency_count")
        val APP_OPENS_DATE = stringPreferencesKey("app_opens_date")
        val APP_OPENS_COUNTS = stringPreferencesKey("app_opens_counts")
        val FROZEN_UNTIL = stringPreferencesKey("frozen_until_millis")
    }

    private companion object {
        const val ENTRY_SEPARATOR = "\n"
        const val KV_SEPARATOR = "="
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
