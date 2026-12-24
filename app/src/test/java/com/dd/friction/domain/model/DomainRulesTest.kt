package com.dd.friction.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyCountTest {

    private val monday = LocalDate.of(2026, 10, 26)
    private val tuesday = monday.plusDays(1)

    @Test
    fun `count from an earlier day reads as zero`() {
        assertEquals(0, DailyCount(monday, 5).countOn(tuesday))
    }

    @Test
    fun `increment on the same day adds one`() {
        assertEquals(DailyCount(monday, 3), DailyCount(monday, 2).increment(monday))
    }

    @Test
    fun `increment on a new day starts over`() {
        assertEquals(DailyCount(tuesday, 1), DailyCount(monday, 9).increment(tuesday))
    }
}

class IntentionRuleTest {

    @Test
    fun `short or empty reasons are rejected`() {
        assertFalse(IntentionRule.isSatisfied(""))
        assertFalse(IntentionRule.isSatisfied("bored"))
        assertFalse(IntentionRule.isSatisfied("a b c d"))
    }

    @Test
    fun `a real sentence is accepted`() {
        assertTrue(IntentionRule.isSatisfied("check train timings"))
    }
}

class UnlockPhraseTest {

    @Test
    fun `phrase must match fully`() {
        assertFalse(UnlockPhrase.matches("I choose distraction"))
        assertTrue(UnlockPhrase.matches("  i choose   DISTRACTION over focus "))
    }
}

class SettingChangeTest {

    private val settings = FrictionSettings(
        distractionPackages = setOf("com.netflix.mediaclient"),
        requiredTaps = 100,
        freezeWaitMinutes = 5,
        escalationWaitMinutes = 5,
        requireIntention = true,
        showIcons = false,
    )

    @Test
    fun `default friction settings match expected values`() {
        val defaults = FrictionSettings()
        assertEquals(100, defaults.requiredTaps)
        assertEquals(5, defaults.freezeWaitMinutes)
        assertEquals(5, defaults.escalationWaitMinutes)
        assertEquals(3, FrictionSettings.DAILY_EMERGENCY_LIMIT)
    }

    @Test
    fun `lowering friction needs confirmation`() {
        assertTrue(SettingChange.RequiredTaps(50).reducesFriction(settings))
        assertTrue(SettingChange.FreezeWait(2).reducesFriction(settings))
        assertTrue(SettingChange.EscalationWait(2).reducesFriction(settings))
        assertTrue(SettingChange.RequireIntention(false).reducesFriction(settings))
        assertTrue(SettingChange.ShowIcons(true).reducesFriction(settings))
        assertTrue(SettingChange.RemoveDistraction("com.netflix.mediaclient", "Netflix").reducesFriction(settings))
    }

    @Test
    fun `raising friction is free`() {
        assertFalse(SettingChange.RequiredTaps(150).reducesFriction(settings))
        assertFalse(SettingChange.FreezeWait(10).reducesFriction(settings))
        assertFalse(SettingChange.EscalationWait(10).reducesFriction(settings))
        assertFalse(SettingChange.RequireIntention(true).reducesFriction(settings))
        assertFalse(SettingChange.ShowIcons(false).reducesFriction(settings))
        assertFalse(SettingChange.AddDistraction("com.instagram.android").reducesFriction(settings))
    }

    @Test
    fun `changes clamp and apply to settings`() {
        val updated = settings
            .withChange(SettingChange.AddDistraction("com.instagram.android"))
            .withChange(SettingChange.RemoveDistraction("com.netflix.mediaclient", "Netflix"))
            .withChange(SettingChange.RequiredTaps(999))
            .withChange(SettingChange.FreezeWait(-5))
            .withChange(SettingChange.EscalationWait(45))
        assertEquals(setOf("com.instagram.android"), updated.distractionPackages)
        assertEquals(FrictionSettings.MAX_REQUIRED_TAPS, updated.requiredTaps)
        assertEquals(FrictionSettings.MIN_FREEZE_WAIT_MINUTES, updated.freezeWaitMinutes)
        assertEquals(FrictionSettings.MAX_ESCALATION_WAIT_MINUTES, updated.escalationWaitMinutes)
    }
}

class FreezePolicyTest {

    @Test
    fun `default base and escalation add up per repeat open`() {
        val settings = FrictionSettings(freezeWaitMinutes = 5, escalationWaitMinutes = 5)
        assertEquals(listOf(5, 10, 15, 20, 25), (1..5).map(settings::freezeDurationMinutes))
    }

    @Test
    fun `zero base with escalation only freezes on repeat opens`() {
        val settings = FrictionSettings(freezeWaitMinutes = 0, escalationWaitMinutes = 5)
        assertEquals(listOf(0, 5, 10), (1..3).map(settings::freezeDurationMinutes))
    }

    @Test
    fun `both zero disables auto-freeze`() {
        val settings = FrictionSettings(freezeWaitMinutes = 0, escalationWaitMinutes = 0)
        assertEquals(listOf(0, 0, 0), (1..3).map(settings::freezeDurationMinutes))
    }

    @Test
    fun `total freeze duration is capped`() {
        val settings = FrictionSettings(freezeWaitMinutes = 60, escalationWaitMinutes = 30)
        assertEquals(FrictionSettings.MAX_TOTAL_FREEZE_MINUTES, settings.freezeDurationMinutes(20))
    }
}

class UsageSnapshotTest {

    private val monday = LocalDate.of(2026, 10, 26)
    private val tuesday = monday.plusDays(1)

    @Test
    fun `daily app opens increment per package and reset on a new day`() {
        val first = DailyAppOpens(monday).increment(monday, "a").increment(monday, "a").increment(monday, "b")
        assertEquals(2, first.countOn(monday, "a"))
        assertEquals(1, first.countOn(monday, "b"))
        assertEquals(0, first.countOn(tuesday, "a"))

        val nextDay = first.increment(tuesday, "a")
        assertEquals(1, nextDay.countOn(tuesday, "a"))
        assertEquals(0, nextDay.countOn(tuesday, "b"))
    }

    @Test
    fun `emergencies remaining starts at three, floors at zero, and resets next day`() {
        assertEquals(3, UsageSnapshot().emergenciesRemaining(monday))
        assertEquals(2, UsageSnapshot(emergencyOpens = DailyCount(monday, 1)).emergenciesRemaining(monday))
        assertEquals(0, UsageSnapshot(emergencyOpens = DailyCount(monday, 3)).emergenciesRemaining(monday))
        assertEquals(0, UsageSnapshot(emergencyOpens = DailyCount(monday, 5)).emergenciesRemaining(monday))
        assertEquals(3, UsageSnapshot(emergencyOpens = DailyCount(monday, 3)).emergenciesRemaining(tuesday))
    }

    @Test
    fun `freeze remaining seconds rounds up and expires to zero`() {
        val snapshot = UsageSnapshot(frozenUntilMillis = mapOf("com.app" to 10_000L))
        assertEquals(2L, snapshot.freezeRemainingSeconds("com.app", nowEpochMillis = 8_001L))
        assertEquals(1L, snapshot.freezeRemainingSeconds("com.app", nowEpochMillis = 9_999L))
        assertEquals(0L, snapshot.freezeRemainingSeconds("com.app", nowEpochMillis = 10_000L))
        assertEquals(0L, snapshot.freezeRemainingSeconds("com.app", nowEpochMillis = 15_000L))
        assertEquals(0L, snapshot.freezeRemainingSeconds("com.other", nowEpochMillis = 0L))
    }
}
