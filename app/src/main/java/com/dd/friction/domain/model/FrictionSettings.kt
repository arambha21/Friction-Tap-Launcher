package com.dd.friction.domain.model

data class FrictionSettings(
    val distractionPackages: Set<String> = DEFAULT_DISTRACTIONS,
    val requiredTaps: Int = DEFAULT_REQUIRED_TAPS,
    val freezeWaitMinutes: Int = DEFAULT_FREEZE_WAIT_MINUTES,
    val escalationWaitMinutes: Int = DEFAULT_ESCALATION_WAIT_MINUTES,
    val requireIntention: Boolean = true,
    val showIcons: Boolean = false,
    /**
     * Packages shown on the home screen, in display order. Until the user edits the list,
     * the data layer fills it with the device's dialer, SMS app and WhatsApp.
     */
    val homePackages: List<String> = emptyList(),
    val searchMode: SearchMode = SearchMode.DEFAULT,
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    /** Home screen reminders as the user wrote them, or null for the built-in set. Empty hides them. */
    val homeReminders: List<String>? = null,
    /** The line at the bottom of the home screen, or null for the built-in "swipe up for menu". */
    val menuHint: String? = null,
) {
    /**
     * Minutes to auto-freeze a distraction app after its [appOpensToday]-th open today (1-based).
     * Repeat opens add [escalationWaitMinutes] per extra open, capped at [MAX_TOTAL_FREEZE_MINUTES].
     */
    fun freezeDurationMinutes(appOpensToday: Int): Int {
        val repeats = (appOpensToday - 1).coerceAtLeast(0)
        val total = freezeWaitMinutes + repeats * escalationWaitMinutes
        return total.coerceIn(0, MAX_TOTAL_FREEZE_MINUTES)
    }

    companion object {
        const val MIN_REQUIRED_TAPS = 0
        const val MAX_REQUIRED_TAPS = 500
        const val DEFAULT_REQUIRED_TAPS = 100
        const val TAP_STEP = 5

        const val MIN_FREEZE_WAIT_MINUTES = 0
        const val MAX_FREEZE_WAIT_MINUTES = 60
        const val DEFAULT_FREEZE_WAIT_MINUTES = 5

        const val MIN_ESCALATION_WAIT_MINUTES = 0
        const val MAX_ESCALATION_WAIT_MINUTES = 30
        const val DEFAULT_ESCALATION_WAIT_MINUTES = 5

        const val MAX_TOTAL_FREEZE_MINUTES = 240
        const val DAILY_EMERGENCY_LIMIT = 3

        /** Keeps the clock, reminders and app list on one screen without crowding. */
        const val MAX_HOME_APPS = 5

        /** Common time sinks, pre-marked on first run. Apps that are not installed are ignored. */
        val DEFAULT_DISTRACTIONS = setOf(
            // Browsers
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.opera.browser",
            "com.microsoft.emmx",
            "com.sec.android.app.sbrowser",
            // Video and streaming
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.amazon.avod.thirdpartyclient",
            "in.startv.hotstar",
            "com.jio.media.ondemand",
            // Social
            "com.instagram.android",
            "com.facebook.katana",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.snapchat.android",
            "com.pinterest",
            "com.linkedin.android",
            "com.zhiliaoapp.musically",
            "in.mohalla.sharechat",
        )
    }
}
