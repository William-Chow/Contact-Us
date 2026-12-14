package com.kotlin.mvvm.contact.rating

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class RatingRulesTest {

    private val installedAt = 1_000_000_000_000L
    private val day = TimeUnit.DAYS.toMillis(1)

    private fun ask(daysIn: Long = 4, wishes: Int = 2, asked: Boolean = false, enabled: Boolean = true) =
        RatingRules.shouldAsk(installedAt + daysIn * day, installedAt, wishes, asked, enabled)

    @Test
    fun asksASettledUserOnce() {
        assertTrue(ask())
        assertFalse("never twice", ask(asked = true))
    }

    @Test
    fun waitsForThreeDaysAndTwoWishes() {
        assertFalse(ask(daysIn = 2))
        assertTrue(ask(daysIn = 3))
        assertFalse(ask(wishes = 1))
        assertFalse(ask(wishes = 0))
    }

    @Test
    fun aClockBehindTheInstallTimeNeverAsks() {
        assertFalse(ask(daysIn = -5))
    }

    @Test
    fun remoteConfigCanSwitchItOff() {
        assertFalse(ask(enabled = false))
    }
}
