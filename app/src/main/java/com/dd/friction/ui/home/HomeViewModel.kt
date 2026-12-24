package com.dd.friction.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dd.friction.domain.model.InstalledApp
import com.dd.friction.domain.repository.AppLauncher
import com.dd.friction.domain.repository.AppRepository
import com.dd.friction.domain.repository.SettingsRepository
import com.dd.friction.domain.repository.SystemUi
import com.dd.friction.domain.repository.UsageRepository
import com.dd.friction.domain.time.TimeSource
import com.dd.friction.domain.usecase.ResolveHomeAppsUseCase
import com.dd.friction.ui.model.AppItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.ZonedDateTime
import javax.inject.Inject

data class HomeUiState(
    val now: ZonedDateTime,
    val opensToday: Int = 0,
    val apps: List<AppItem> = emptyList(),
    /** False until settings load, so the user's own words do not flash in after the built-in ones. */
    val isLoaded: Boolean = false,
    /** The user's reminders, or null for the built-in set. */
    val reminders: List<String>? = null,
    /** The user's bottom line, or null for the built-in hint. */
    val menuHint: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    appRepository: AppRepository,
    settingsRepository: SettingsRepository,
    usageRepository: UsageRepository,
    private val resolveHomeApps: ResolveHomeAppsUseCase,
    private val appLauncher: AppLauncher,
    private val systemUi: SystemUi,
    private val timeSource: TimeSource,
) : ViewModel() {

    /** Emits once a minute, aligned to the minute boundary. */
    private val minuteTicker: Flow<ZonedDateTime> = flow {
        while (true) {
            val now = timeSource.now()
            emit(now)
            val elapsedInMinute = now.second * MILLIS_PER_SECOND + now.nano / NANOS_PER_MILLI
            delay((MILLIS_PER_MINUTE - elapsedInMinute).coerceAtLeast(1L))
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        minuteTicker,
        usageRepository.usage,
        appRepository.installedApps,
        settingsRepository.settings,
    ) { now, usage, apps, settings ->
        val nowMillis = now.toInstant().toEpochMilli()
        HomeUiState(
            now = now,
            opensToday = usage.dailyOpens?.countOn(now.toLocalDate()) ?: 0,
            apps = resolveHomeApps(apps, settings.homePackages).map { app ->
                AppItem(
                    app = app,
                    isDistraction = app.packageName in settings.distractionPackages,
                    isFrozen = usage.freezeRemainingSeconds(app.packageName, nowMillis) > 0L,
                )
            },
            isLoaded = true,
            reminders = settings.homeReminders,
            menuHint = settings.menuHint,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HomeUiState(now = timeSource.now()),
    )

    fun launch(app: InstalledApp): Boolean = appLauncher.launch(app.packageName, app.activityName)

    fun onSwipeDown() {
        systemUi.expandNotifications()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val MILLIS_PER_SECOND = 1_000L
        const val MILLIS_PER_MINUTE = 60_000L
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
