package com.dd.friction.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.dd.friction.data.apps.LaunchablePackages
import com.dd.friction.di.IoDispatcher
import com.dd.friction.domain.model.FrictionSettings
import com.dd.friction.domain.model.HomeText
import com.dd.friction.domain.model.SearchMode
import com.dd.friction.domain.model.SettingChange
import com.dd.friction.domain.model.ThemeMode
import com.dd.friction.domain.model.withChange
import com.dd.friction.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val launchablePackages: LaunchablePackages,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : SettingsRepository {

    override val settings: Flow<FrictionSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toSettings() }
        .flowOn(ioDispatcher)
        .distinctUntilChanged()

    override suspend fun apply(change: SettingChange) {
        dataStore.edit { prefs ->
            // The first home screen edit stores the device defaults, so they become the user's list.
            val updated = prefs.toSettings().withChange(change)
            prefs.write(updated)
        }
    }

    private fun Preferences.toSettings(): FrictionSettings {
        val defaults = FrictionSettings()
        val storedHome = this[Keys.HOME_PACKAGES]?.let { decodeList(it, LIST_SEPARATOR) }
        return FrictionSettings(
            distractionPackages = this[Keys.DISTRACTIONS] ?: defaults.distractionPackages,
            requiredTaps = (this[Keys.REQUIRED_TAPS] ?: defaults.requiredTaps)
                .coerceIn(FrictionSettings.MIN_REQUIRED_TAPS, FrictionSettings.MAX_REQUIRED_TAPS),
            freezeWaitMinutes = (this[Keys.FREEZE_WAIT_MINUTES] ?: defaults.freezeWaitMinutes)
                .coerceIn(FrictionSettings.MIN_FREEZE_WAIT_MINUTES, FrictionSettings.MAX_FREEZE_WAIT_MINUTES),
            escalationWaitMinutes = (this[Keys.ESCALATION_WAIT_MINUTES] ?: defaults.escalationWaitMinutes)
                .coerceIn(FrictionSettings.MIN_ESCALATION_WAIT_MINUTES, FrictionSettings.MAX_ESCALATION_WAIT_MINUTES),
            requireIntention = this[Keys.REQUIRE_INTENTION] ?: defaults.requireIntention,
            showIcons = this[Keys.SHOW_ICONS] ?: defaults.showIcons,
            // Uninstalled apps drop out so they never hold a slot the user cannot see.
            homePackages = (storedHome ?: launchablePackages.defaultHomePackages())
                .filter(launchablePackages::isLaunchable)
                .distinct()
                .take(FrictionSettings.MAX_HOME_APPS),
            searchMode = this[Keys.SEARCH_MODE]
                ?.let { stored -> SearchMode.entries.firstOrNull { it.name == stored } }
                ?: defaults.searchMode,
            themeMode = this[Keys.THEME_MODE]
                ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
                ?: defaults.themeMode,
            // No stored value means the user never edited the text, so the built-in words show.
            homeReminders = this[Keys.HOME_REMINDERS]
                ?.let { HomeText.cleanReminders(decodeList(it, REMINDER_SEPARATOR)) },
            menuHint = HomeText.cleanMenuHint(this[Keys.MENU_HINT]),
        )
    }

    private fun MutablePreferences.write(settings: FrictionSettings) {
        this[Keys.DISTRACTIONS] = settings.distractionPackages
        this[Keys.REQUIRED_TAPS] = settings.requiredTaps
        this[Keys.FREEZE_WAIT_MINUTES] = settings.freezeWaitMinutes
        this[Keys.ESCALATION_WAIT_MINUTES] = settings.escalationWaitMinutes
        this[Keys.REQUIRE_INTENTION] = settings.requireIntention
        this[Keys.SHOW_ICONS] = settings.showIcons
        this[Keys.HOME_PACKAGES] = settings.homePackages.joinToString(LIST_SEPARATOR)
        this[Keys.SEARCH_MODE] = settings.searchMode.name
        this[Keys.THEME_MODE] = settings.themeMode.name
        val reminders = settings.homeReminders
        if (reminders == null) {
            remove(Keys.HOME_REMINDERS)
        } else {
            this[Keys.HOME_REMINDERS] = reminders.joinToString(REMINDER_SEPARATOR)
        }
        val menuHint = settings.menuHint
        if (menuHint == null) {
            remove(Keys.MENU_HINT)
        } else {
            this[Keys.MENU_HINT] = menuHint
        }
    }

    // Package names never contain commas, so a joined string keeps the order a Set would lose.
    // Reminders are cleaned to a single line first, so a line break can separate them.
    private fun decodeList(value: String, separator: String): List<String> =
        value.split(separator).filter { it.isNotBlank() }

    private object Keys {
        val DISTRACTIONS = stringSetPreferencesKey("distraction_packages")
        val REQUIRED_TAPS = intPreferencesKey("required_taps")
        val FREEZE_WAIT_MINUTES = intPreferencesKey("freeze_wait_minutes")
        val ESCALATION_WAIT_MINUTES = intPreferencesKey("escalation_wait_minutes")
        val REQUIRE_INTENTION = booleanPreferencesKey("require_intention")
        val SHOW_ICONS = booleanPreferencesKey("show_icons")
        val HOME_PACKAGES = stringPreferencesKey("home_packages")
        val SEARCH_MODE = stringPreferencesKey("search_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HOME_REMINDERS = stringPreferencesKey("home_reminders")
        val MENU_HINT = stringPreferencesKey("menu_hint")
    }

    private companion object {
        const val LIST_SEPARATOR = ","
        const val REMINDER_SEPARATOR = "\n"
    }
}
