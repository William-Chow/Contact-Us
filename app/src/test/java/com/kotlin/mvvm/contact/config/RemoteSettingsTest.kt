package com.kotlin.mvvm.contact.config

import com.kotlin.mvvm.contact.ads.AdRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class RemoteSettingsTest {

    private fun clamp(gapMinutes: Long = 4, firstDayHours: Long = 24, on: Boolean = true) =
        RemoteSettings.clamp(on, on, on, on, gapMinutes, firstDayHours, on)

    @Test
    fun theDefaultsAreTodaysRules() {
        val d = RemoteSettings.defaults
        val values = RemoteSettings.clamp(
            d[RemoteSettings.KEY_BANNER] as Boolean, d[RemoteSettings.KEY_NATIVE] as Boolean,
            d[RemoteSettings.KEY_INTERSTITIAL] as Boolean, d[RemoteSettings.KEY_REWARDED] as Boolean,
            d[RemoteSettings.KEY_GAP_MINUTES] as Long, d[RemoteSettings.KEY_FIRST_DAY_HOURS] as Long,
            d[RemoteSettings.KEY_RATING_PROMPT] as Boolean
        )
        assertEquals(RemoteSettings.Values(), values)
        assertEquals(AdRules.MIN_FULL_SCREEN_GAP_MS, values.fullScreenGapMs)
        assertEquals(AdRules.FIRST_DAY_MS, values.firstDayMs)
    }

    @Test
    fun remoteValuesCanOnlyMakeAdsRarer() {
        assertEquals(AdRules.MIN_FULL_SCREEN_GAP_MS, clamp(gapMinutes = 1).fullScreenGapMs)
        assertEquals(AdRules.MIN_FULL_SCREEN_GAP_MS, clamp(gapMinutes = 0).fullScreenGapMs)
        assertEquals(AdRules.MIN_FULL_SCREEN_GAP_MS, clamp(gapMinutes = -50).fullScreenGapMs)
        assertEquals(AdRules.FIRST_DAY_MS, clamp(firstDayHours = 2).firstDayMs)
        assertEquals(AdRules.FIRST_DAY_MS, clamp(firstDayHours = -1).firstDayMs)

        assertEquals(TimeUnit.MINUTES.toMillis(30), clamp(gapMinutes = 30).fullScreenGapMs)
        assertEquals(TimeUnit.HOURS.toMillis(72), clamp(firstDayHours = 72).firstDayMs)
    }

    @Test
    fun absurdValuesAreCapped() {
        assertEquals(TimeUnit.DAYS.toMillis(1), clamp(gapMinutes = 999_999).fullScreenGapMs)
        assertEquals(TimeUnit.DAYS.toMillis(30), clamp(firstDayHours = 999_999).firstDayMs)
    }

    @Test
    fun formatsCanBeSwitchedOff() {
        val off = clamp(on = false)
        assertFalse(off.bannerEnabled)
        assertFalse(off.nativeEnabled)
        assertFalse(off.interstitialEnabled)
        assertFalse(off.rewardedEnabled)
        assertFalse(off.ratingPromptEnabled)
        assertTrue(clamp().bannerEnabled)
    }

    @Test
    fun keysAreNamespacedForTheSharedProject() {
        RemoteSettings.defaults.keys.forEach { assertTrue(it, it.startsWith("contact_")) }
    }
}
