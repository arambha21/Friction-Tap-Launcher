package com.dd.friction.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dd.friction.domain.model.FrictionSettings
import com.dd.friction.domain.model.HomeText
import com.dd.friction.domain.model.InstalledApp
import com.dd.friction.domain.model.SettingChange
import com.dd.friction.domain.model.UnlockPhrase
import com.dd.friction.domain.repository.AppRepository
import com.dd.friction.domain.repository.SettingsRepository
import com.dd.friction.domain.usecase.ResolveHomeAppsUseCase
import com.dd.friction.ui.model.AppItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: FrictionSettings = FrictionSettings(),
    /** Installed apps that are marked as distractions, alphabetical. */
    val distractions: List<InstalledApp> = emptyList(),
    /** Apps on the home screen, in display order. */
    val homeApps: List<AppItem> = emptyList(),
    /** Apps that can still be added to the home screen, alphabetical. */
    val homeCandidates: List<AppItem> = emptyList(),
) {
    val canAddHomeApp: Boolean get() = homeApps.size < FrictionSettings.MAX_HOME_APPS
}

/** A home screen text open for editing. */
sealed interface HomeTextTarget {
    /** An [index] past the end of the list adds a new reminder. */
    data class Reminder(val index: Int) : HomeTextTarget

    data object MenuHint : HomeTextTarget
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val resolveHomeApps: ResolveHomeAppsUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        appRepository.installedApps,
        settingsRepository.settings,
    ) { apps, settings ->
        val distractions = settings.distractionPackages
        fun InstalledApp.toItem() = AppItem(this, packageName in distractions)
        val onePerPackage = apps.distinctBy { it.packageName }

        SettingsUiState(
            settings = settings,
            distractions = onePerPackage.filter { it.packageName in distractions },
            homeApps = resolveHomeApps(apps, settings.homePackages).map { it.toItem() },
            homeCandidates = onePerPackage
                .filter { it.packageName !in settings.homePackages }
                .map { it.toItem() },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState(),
    )

    /** A change waiting for the unlock phrase, or null. */
    var pendingChange by mutableStateOf<SettingChange?>(null)
        private set

    var confirmationText by mutableStateOf("")
        private set

    var isPickingHomeApp by mutableStateOf(false)
        private set

    val isConfirmationValid: Boolean
        get() = UnlockPhrase.matches(confirmationText)

    /** The home screen text being edited, or null. */
    var editingText by mutableStateOf<HomeTextTarget?>(null)
        private set

    var draftText by mutableStateOf("")
        private set

    val draftMaxLength: Int
        get() = when (editingText) {
            HomeTextTarget.MenuHint -> HomeText.MAX_MENU_HINT_LENGTH
            else -> HomeText.MAX_REMINDER_LENGTH
        }

    val isDraftValid: Boolean
        get() = draftText.isNotBlank()

    fun request(change: SettingChange) {
        viewModelScope.launch {
            val current = settingsRepository.settings.first()
            if (change.reducesFriction(current)) {
                confirmationText = ""
                pendingChange = change
            } else {
                settingsRepository.apply(change)
            }
        }
    }

    fun openHomeAppPicker() {
        if (uiState.value.canAddHomeApp) isPickingHomeApp = true
    }

    fun closeHomeAppPicker() {
        isPickingHomeApp = false
    }

    fun addHomeApp(app: InstalledApp) {
        isPickingHomeApp = false
        request(SettingChange.AddHomeApp(app.packageName, app.label))
    }

    fun removeHomeApp(app: InstalledApp) {
        request(SettingChange.RemoveHomeApp(app.packageName))
    }

    /**
     * The home screen text functions take the list the screen shows, since the built-in
     * reminders live in resources and the stored value is null until the first edit.
     */
    fun editReminder(index: Int, reminders: List<String>) {
        if (index !in reminders.indices && reminders.size >= HomeText.MAX_REMINDERS) return
        draftText = reminders.getOrElse(index) { "" }
        editingText = HomeTextTarget.Reminder(index)
    }

    fun editMenuHint(current: String) {
        draftText = current
        editingText = HomeTextTarget.MenuHint
    }

    fun onDraftChange(value: String) {
        draftText = value.take(draftMaxLength)
    }

    fun saveDraft(reminders: List<String>) {
        val target = editingText ?: return
        if (!isDraftValid) return
        val text = draftText
        closeEditor()
        when (target) {
            is HomeTextTarget.Reminder -> {
                val updated = reminders.toMutableList()
                if (target.index in updated.indices) {
                    updated[target.index] = text
                } else {
                    updated.add(text)
                }
                request(SettingChange.HomeReminders(updated))
            }
            HomeTextTarget.MenuHint -> request(SettingChange.MenuHint(text))
        }
    }

    fun closeEditor() {
        editingText = null
        draftText = ""
    }

    fun removeReminder(index: Int, reminders: List<String>) {
        request(SettingChange.HomeReminders(reminders.filterIndexed { i, _ -> i != index }))
    }

    fun resetHomeText() {
        request(SettingChange.HomeReminders(null))
        request(SettingChange.MenuHint(null))
    }

    fun onConfirmationChange(value: String) {
        confirmationText = value
    }

    fun confirm() {
        val change = pendingChange ?: return
        if (!isConfirmationValid) return
        dismiss()
        viewModelScope.launch { settingsRepository.apply(change) }
    }

    fun dismiss() {
        pendingChange = null
        confirmationText = ""
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
