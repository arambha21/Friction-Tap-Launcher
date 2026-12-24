package com.dd.friction.ui.gate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.dd.friction.di.ApplicationScope
import com.dd.friction.domain.model.FrictionSettings
import com.dd.friction.domain.model.IntentionRule
import com.dd.friction.domain.repository.AppLauncher
import com.dd.friction.domain.repository.AppRepository
import com.dd.friction.domain.repository.SettingsRepository
import com.dd.friction.domain.repository.UsageRepository
import com.dd.friction.domain.time.TimeSource
import com.dd.friction.domain.usecase.RecordDistractionOpenUseCase
import com.dd.friction.ui.navigation.GateRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GateUiState(
    val isLoaded: Boolean = false,
    val appLabel: String = "",
    val requiredTaps: Int = FrictionSettings.DEFAULT_REQUIRED_TAPS,
    val tapCount: Int = 0,
    val requireIntention: Boolean = true,
    val intentionSatisfied: Boolean = false,
    val freezeRemainingSeconds: Long = 0L,
    val appOpensToday: Int = 0,
    val nextFreezeMinutes: Int = 0,
    val emergenciesRemaining: Int = FrictionSettings.DAILY_EMERGENCY_LIMIT,
) {
    val isFrozen: Boolean
        get() = freezeRemainingSeconds > 0L

    val tapsRemaining: Int
        get() = (requiredTaps - tapCount).coerceAtLeast(0)

    val canOpen: Boolean
        get() = isLoaded && !isFrozen && tapsRemaining == 0 && (!requireIntention || intentionSatisfied)

    val canEmergencyOpen: Boolean
        get() = isLoaded && emergenciesRemaining > 0
}

@HiltViewModel
class GateViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    appRepository: AppRepository,
    settingsRepository: SettingsRepository,
    usageRepository: UsageRepository,
    private val appLauncher: AppLauncher,
    private val recordDistractionOpen: RecordDistractionOpenUseCase,
    private val timeSource: TimeSource,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<GateRoute>()

    var intention by mutableStateOf("")
        private set

    var tapCount by mutableIntStateOf(0)
        private set

    private val nowMillis = MutableStateFlow(timeSource.now().toInstant().toEpochMilli())
    private var tickerJob: Job? = null

    val uiState: StateFlow<GateUiState> = combine(
        appRepository.installedApps,
        settingsRepository.settings,
        usageRepository.usage,
        nowMillis,
        snapshotFlow { intention },
        snapshotFlow { tapCount },
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val apps = args[0] as List<com.dd.friction.domain.model.InstalledApp>
        val settings = args[1] as FrictionSettings
        val usage = args[2] as com.dd.friction.domain.model.UsageSnapshot
        val currentMillis = args[3] as Long
        val currentIntention = args[4] as String
        val currentTaps = args[5] as Int

        val today = timeSource.now().toLocalDate()
        val app = apps.firstOrNull {
            it.packageName == route.packageName && it.activityName == route.activityName
        }
        val opensToday = usage.appOpensOn(today, route.packageName)

        GateUiState(
            isLoaded = true,
            appLabel = app?.label ?: route.packageName,
            requiredTaps = settings.requiredTaps,
            tapCount = currentTaps.coerceAtMost(settings.requiredTaps),
            requireIntention = settings.requireIntention,
            intentionSatisfied = IntentionRule.isSatisfied(currentIntention),
            freezeRemainingSeconds = usage.freezeRemainingSeconds(route.packageName, currentMillis),
            appOpensToday = opensToday,
            nextFreezeMinutes = settings.freezeDurationMinutes(opensToday + 1),
            emergenciesRemaining = usage.emergenciesRemaining(today),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = GateUiState(),
    )

    fun startGate() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                nowMillis.value = timeSource.now().toInstant().toEpochMilli()
                delay(MILLIS_PER_SECOND)
            }
        }
    }

    fun stopGate() {
        tickerJob?.cancel()
        tickerJob = null
        tapCount = 0
    }

    fun onIntentionChange(value: String) {
        intention = value
    }

    fun onTapUnlock() {
        val state = uiState.value
        if (state.isFrozen || state.tapsRemaining <= 0) return
        tapCount += 1
    }

    /** Returns true when the app was opened and the gate should close. */
    fun open(): Boolean {
        if (!uiState.value.canOpen) return false
        val launched = appLauncher.launch(route.packageName, route.activityName)
        // Recorded on the app scope so leaving the screen cannot cancel the write.
        if (launched) appScope.launch { recordDistractionOpen(route.packageName, isEmergency = false) }
        return launched
    }

    /** Uses one daily emergency open to bypass taps, reason, and freeze. */
    fun emergencyOpen(): Boolean {
        if (!uiState.value.canEmergencyOpen) return false
        val launched = appLauncher.launch(route.packageName, route.activityName)
        if (launched) appScope.launch { recordDistractionOpen(route.packageName, isEmergency = true) }
        return launched
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val MILLIS_PER_SECOND = 1_000L
    }
}
