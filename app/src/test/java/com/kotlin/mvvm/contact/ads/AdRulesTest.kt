package com.kotlin.mvvm.contact.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class AdRulesTest {

    private val installedAt = 1_000_000_000_000L
    private val hour = TimeUnit.HOURS.toMillis(1)
    private val minute = TimeUnit.MINUTES.toMillis(1)
    private val dayTwo = installedAt + 25 * hour

    @Test
    fun nothingFullScreenInTheFirstDay() {
        val firstDay = installedAt + 23 * hour
        assertTrue(AdRules.isFirstDay(firstDay, installedAt))
        assertFalse(AdRules.interstitialAllowed(firstDay, installedAt, lastFullScreenAt = 0L))
        assertFalse(appOpen(firstDay))
        assertFalse(AdRules.isFirstDay(dayTwo, installedAt))
        assertTrue(AdRules.interstitialAllowed(dayTwo, installedAt, lastFullScreenAt = 0L))
        assertTrue(appOpen(dayTwo))
    }

    @Test
    fun aClockBehindTheInstallTimeStillCountsAsTheFirstDay() {
        assertTrue(AdRules.isFirstDay(installedAt - 10 * hour, installedAt))
        assertFalse(appOpen(installedAt - 10 * hour))
    }

    @Test
    fun fullScreenAdsAreAtLeastFourMinutesApart() {
        val last = dayTwo
        assertFalse(AdRules.interstitialAllowed(last + 3 * minute, installedAt, last))
        assertTrue(AdRules.interstitialAllowed(last + 4 * minute, installedAt, last))
        // The app-open ad counts the last interstitial or rewarded ad too.
        assertFalse(appOpen(last + 3 * minute, lastFullScreenAt = last))
    }

    @Test
    fun theInterstitialWaitsAfterTheTapThatClosedTheCard() {
        assertTrue(AdRules.INTERSTITIAL_DELAY_MS >= 1_000L)
    }

    @Test
    fun theInterstitialIsCalledOffOnceTheUserCarriesOn() {
        val askedAt = 50_000L
        // Nothing since: the last touch was before the card, or the very tap that closed it.
        assertTrue(AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt = 0L, inFront = true))
        assertTrue(AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt = askedAt, inFront = true))
        // Any touch after it, however soon.
        assertFalse(AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt = askedAt + 1, inFront = true))
        assertFalse(AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt = askedAt + 1_199, inFront = true))
        // Another screen, a dialog or another app on top, touched or not.
        assertFalse(AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt = 0L, inFront = false))
    }

    @Test
    fun appOpenAtMostEveryFourHours() {
        val last = dayTwo
        assertFalse(appOpen(last + 3 * hour, lastFullScreenAt = last, lastAppOpenAt = last))
        assertTrue(appOpen(last + 4 * hour, lastFullScreenAt = last, lastAppOpenAt = last))
    }

    @Test
    fun appOpenOnlyOnAColdStartFromTheLauncher() {
        assertFalse(appOpen(dayTwo, cold = false))
        assertTrue(appOpen(dayTwo, cold = true))
    }

    @Test
    fun aClockSetBackDoesNotBlockAdsForever() {
        val last = dayTwo + 10 * hour
        assertTrue(AdRules.interstitialAllowed(dayTwo, installedAt, lastFullScreenAt = last))
        assertTrue(appOpen(dayTwo, lastFullScreenAt = last, lastAppOpenAt = last))
    }

    @Test
    fun nativeAdOnlyAfterThreeOfTheUsersOwnRows() {
        assertNull(AdRules.nativeAdSlot(0))
        assertNull(AdRules.nativeAdSlot(2))
        assertEquals(3, AdRules.nativeAdSlot(3))
        assertEquals(3, AdRules.nativeAdSlot(12))
    }

    @Test
    fun premiumDesignsStayUnlockedForADay() {
        val now = dayTwo
        val until = AdRules.premiumUnlockedUntil(now)
        assertEquals(now + 24 * hour, until)
        assertTrue(AdRules.isPremiumUnlocked(now + 23 * hour, until))
        assertFalse(AdRules.isPremiumUnlocked(now + 24 * hour, until))
        assertFalse(AdRules.isPremiumUnlocked(now, unlockedUntil = 0L))
    }

    @Test
    fun loadedAdsGoStaleBeforeAnHour() {
        val loaded = dayTwo
        assertTrue(AdRules.isFresh(loaded + 54 * minute, loaded))
        assertFalse(AdRules.isFresh(loaded + 55 * minute, loaded))
        assertFalse(AdRules.isFresh(loaded, loadedAt = 0L))
        assertFalse(AdRules.isFresh(loaded - minute, loaded))
    }

    private fun appOpen(
        now: Long,
        lastFullScreenAt: Long = 0L,
        lastAppOpenAt: Long = 0L,
        cold: Boolean = true
    ) = AdRules.appOpenAllowed(now, installedAt, lastFullScreenAt, lastAppOpenAt, cold)

    @Test
    fun remoteValuesOnlyEverWidenThePacing() {
        // Longer gap from Remote Config: 10 minutes after the last ad is still too soon at 30.
        val last = dayTwo
        assertFalse(AdRules.interstitialAllowed(last + 10 * minute, installedAt, last, gapMs = 30 * minute))
        assertTrue(AdRules.interstitialAllowed(last + 31 * minute, installedAt, last, gapMs = 30 * minute))
        // A shorter gap than the rule is ignored.
        assertFalse(AdRules.interstitialAllowed(last + 2 * minute, installedAt, last, gapMs = minute))
        // A longer no-ads start: day two is still blocked at 72 h; a shorter one is ignored.
        assertFalse(AdRules.interstitialAllowed(dayTwo, installedAt, 0L, firstDayMs = 72 * hour))
        assertTrue(AdRules.isFirstDay(installedAt + 23 * hour, installedAt, firstDayMs = hour))
    }
}
