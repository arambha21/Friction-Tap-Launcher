package com.dd.friction.domain.model

/**
 * Rules for the words the user puts on the home screen. In [FrictionSettings] a null value
 * means "use the built-in text", which stays in strings.xml so it can still be translated.
 */
object HomeText {
    /** Matches the built-in set and keeps the clock, reminders and apps on one screen. */
    const val MAX_REMINDERS = 4

    /** The reminder face is large, so a long line would turn into a wall of text. */
    const val MAX_REMINDER_LENGTH = 30

    const val MAX_MENU_HINT_LENGTH = 40

    private val WHITESPACE = Regex("\\s+")

    /** One line of text: spacing and line breaks collapse, and the result fits [maxLength]. */
    fun clean(text: String, maxLength: Int): String =
        text.replace(WHITESPACE, " ").trim().take(maxLength).trim()

    /** Drops blank lines and keeps at most [MAX_REMINDERS]. An empty list hides the reminders. */
    fun cleanReminders(lines: List<String>): List<String> =
        lines.map { clean(it, MAX_REMINDER_LENGTH) }
            .filter { it.isNotEmpty() }
            .take(MAX_REMINDERS)

    /** A blank hint falls back to the built-in one, since the hint is also the menu button. */
    fun cleanMenuHint(text: String?): String? =
        text?.let { clean(it, MAX_MENU_HINT_LENGTH) }?.takeIf { it.isNotEmpty() }
}
