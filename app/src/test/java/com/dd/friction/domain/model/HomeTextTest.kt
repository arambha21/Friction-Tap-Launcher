package com.dd.friction.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class HomeTextTest {

    @Test
    fun `text is cleaned to one trimmed line within the limit`() {
        assertEquals("GET UP. WALK.", HomeText.clean("  GET UP.\n  WALK.  ", maxLength = 30))
        assertEquals("abc", HomeText.clean("abc def", maxLength = 4))
    }

    @Test
    fun `blank reminders drop out and the list is capped`() {
        val lines = listOf("one", "  ", "two", "three", "four", "five")
        assertEquals(listOf("one", "two", "three", "four"), HomeText.cleanReminders(lines))
    }

    @Test
    fun `long reminders are cut to the limit`() {
        val long = "x".repeat(HomeText.MAX_REMINDER_LENGTH + 10)
        assertEquals(HomeText.MAX_REMINDER_LENGTH, HomeText.cleanReminders(listOf(long)).single().length)
    }

    @Test
    fun `a blank menu hint falls back to the built-in one`() {
        assertNull(HomeText.cleanMenuHint("   "))
        assertNull(HomeText.cleanMenuHint(null))
        assertEquals("up for apps", HomeText.cleanMenuHint(" up for apps "))
    }

    @Test
    fun `home text changes apply and reset`() {
        val custom = FrictionSettings()
            .withChange(SettingChange.HomeReminders(listOf(" Drink water ", "")))
            .withChange(SettingChange.MenuHint("up for apps"))
        assertEquals(listOf("Drink water"), custom.homeReminders)
        assertEquals("up for apps", custom.menuHint)

        val reset = custom
            .withChange(SettingChange.HomeReminders(null))
            .withChange(SettingChange.MenuHint(null))
        assertNull(reset.homeReminders)
        assertNull(reset.menuHint)
    }

    @Test
    fun `removing every reminder keeps an empty list instead of the defaults`() {
        val settings = FrictionSettings().withChange(SettingChange.HomeReminders(emptyList()))
        assertEquals(emptyList<String>(), settings.homeReminders)
    }

    @Test
    fun `changing home text never needs the unlock phrase`() {
        val settings = FrictionSettings(homeReminders = listOf("one"), menuHint = "hint")
        assertFalse(SettingChange.HomeReminders(emptyList()).reducesFriction(settings))
        assertFalse(SettingChange.HomeReminders(null).reducesFriction(settings))
        assertFalse(SettingChange.MenuHint(null).reducesFriction(settings))
    }
}
