package com.dd.friction.domain.model

/** Every edit the user can make to [FrictionSettings]. */
sealed interface SettingChange {
    data class RequiredTaps(val taps: Int) : SettingChange
    data class FreezeWait(val minutes: Int) : SettingChange
    data class EscalationWait(val minutes: Int) : SettingChange
    data class RequireIntention(val enabled: Boolean) : SettingChange
    data class ShowIcons(val enabled: Boolean) : SettingChange
    data class AddDistraction(val packageName: String) : SettingChange
    data class RemoveDistraction(val packageName: String, val label: String) : SettingChange
    data class AddHomeApp(val packageName: String, val label: String) : SettingChange
    data class RemoveHomeApp(val packageName: String) : SettingChange
    data class Search(val mode: SearchMode) : SettingChange
    data class Theme(val mode: ThemeMode) : SettingChange

    /** Replaces the home screen reminders. Null goes back to the built-in set. */
    data class HomeReminders(val lines: List<String>?) : SettingChange

    /** Replaces the line at the bottom of the home screen. Null or blank goes back to the built-in text. */
    data class MenuHint(val text: String?) : SettingChange

    /**
     * Adding friction is free; removing it requires typing [UnlockPhrase]. This keeps a weak
     * moment from quietly undoing the setup.
     */
    fun reducesFriction(current: FrictionSettings): Boolean = when (this) {
        is RequiredTaps ->
            taps.coerceIn(FrictionSettings.MIN_REQUIRED_TAPS, FrictionSettings.MAX_REQUIRED_TAPS) <
                current.requiredTaps
        is FreezeWait ->
            minutes.coerceIn(FrictionSettings.MIN_FREEZE_WAIT_MINUTES, FrictionSettings.MAX_FREEZE_WAIT_MINUTES) <
                current.freezeWaitMinutes
        is EscalationWait ->
            minutes.coerceIn(
                FrictionSettings.MIN_ESCALATION_WAIT_MINUTES,
                FrictionSettings.MAX_ESCALATION_WAIT_MINUTES,
            ) < current.escalationWaitMinutes
        is RequireIntention -> !enabled && current.requireIntention
        is ShowIcons -> enabled && !current.showIcons
        is AddDistraction -> false
        is RemoveDistraction -> packageName in current.distractionPackages
        // A distraction on the home screen skips the shuffled menu, even though the wait still applies.
        is AddHomeApp -> packageName in current.distractionPackages && packageName !in current.homePackages
        is RemoveHomeApp -> false
        is Search -> mode.frictionLevel < current.searchMode.frictionLevel
        // Light and dark are both plain black and white, so neither is easier on the habit.
        is Theme -> false
        // The words on the home screen are the user's own. They change no wait, gate or search rule.
        is HomeReminders, is MenuHint -> false
    }
}

fun FrictionSettings.withChange(change: SettingChange): FrictionSettings = when (change) {
    is SettingChange.RequiredTaps -> copy(
        requiredTaps = change.taps.coerceIn(FrictionSettings.MIN_REQUIRED_TAPS, FrictionSettings.MAX_REQUIRED_TAPS),
    )
    is SettingChange.FreezeWait -> copy(
        freezeWaitMinutes = change.minutes.coerceIn(
            FrictionSettings.MIN_FREEZE_WAIT_MINUTES,
            FrictionSettings.MAX_FREEZE_WAIT_MINUTES,
        ),
    )
    is SettingChange.EscalationWait -> copy(
        escalationWaitMinutes = change.minutes.coerceIn(
            FrictionSettings.MIN_ESCALATION_WAIT_MINUTES,
            FrictionSettings.MAX_ESCALATION_WAIT_MINUTES,
        ),
    )
    is SettingChange.RequireIntention -> copy(requireIntention = change.enabled)
    is SettingChange.ShowIcons -> copy(showIcons = change.enabled)
    is SettingChange.AddDistraction -> copy(distractionPackages = distractionPackages + change.packageName)
    is SettingChange.RemoveDistraction -> copy(distractionPackages = distractionPackages - change.packageName)
    is SettingChange.AddHomeApp -> when {
        change.packageName in homePackages -> this
        homePackages.size >= FrictionSettings.MAX_HOME_APPS -> this
        else -> copy(homePackages = homePackages + change.packageName)
    }
    is SettingChange.RemoveHomeApp -> copy(homePackages = homePackages - change.packageName)
    is SettingChange.Search -> copy(searchMode = change.mode)
    is SettingChange.Theme -> copy(themeMode = change.mode)
    is SettingChange.HomeReminders -> copy(homeReminders = change.lines?.let(HomeText::cleanReminders))
    is SettingChange.MenuHint -> copy(menuHint = HomeText.cleanMenuHint(change.text))
}
