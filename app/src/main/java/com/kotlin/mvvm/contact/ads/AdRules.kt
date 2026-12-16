package com.kotlin.mvvm.contact.ads

import java.util.concurrent.TimeUnit

/**
 * When each ad format may appear. Pure, so the pacing is unit-tested instead of trusted.
 *
 * The rules come from what went wrong before and from AdMob's placement policy:
 * - Nothing full-screen in the first 24 hours after install, while someone is still deciding
 *   whether to keep the app.
 * - Full-screen ads (app open, interstitial and the rewarded ad the user asked for) at least
 *   [MIN_FULL_SCREEN_GAP_MS] apart, whichever format came last.
 * - The app-open ad only on a cold start from the launcher, at most once per [APP_OPEN_GAP_MS],
 *   and only while the splash screen still covers the app (see FullScreenAds): the 5.x app-open
 *   ad appeared under a Skip button and ran a 34-47% click-through rate, i.e. accidental taps.
 * - The interstitial never under the finger that closed the "sent" card: it waits
 *   [INTERSTITIAL_DELAY_MS] and gives up if the user does anything meanwhile.
 * - The native ad never as the first row, and only in a list with enough of the user's own rows.
 */
object AdRules {

    val FIRST_DAY_MS: Long = TimeUnit.HOURS.toMillis(24)
    val MIN_FULL_SCREEN_GAP_MS: Long = TimeUnit.MINUTES.toMillis(4)
    val APP_OPEN_GAP_MS: Long = TimeUnit.HOURS.toMillis(4)

    /** From the tap that closes the "sent" card to the interstitial. */
    const val INTERSTITIAL_DELAY_MS = 1_200L

    /** How long the premium card designs stay unlocked after a rewarded ad. */
    val PREMIUM_UNLOCK_MS: Long = TimeUnit.HOURS.toMillis(24)

    /** Loaded full-screen and native ads are thrown away after this; AdMob's own limit is 1-4 h. */
    val LOADED_AD_MAX_AGE_MS: Long = TimeUnit.MINUTES.toMillis(55)

    /** The native ad goes after this many of the user's rows, never above them. */
    const val NATIVE_AFTER_ROWS = 3

    /**
     * True for the first 24 hours after install. A clock that is behind the install time counts
     * as the first day too, so a wrong clock never brings ads forward.
     */
    fun isFirstDay(now: Long, installedAt: Long, firstDayMs: Long = FIRST_DAY_MS): Boolean =
        now - installedAt < firstDayMs.coerceAtLeast(FIRST_DAY_MS)

    /** [last] is 0 when it never happened. A clock set back since then doesn't block forever. */
    private fun atLeastSince(now: Long, last: Long, gap: Long): Boolean =
        last <= 0L || last > now || now - last >= gap

    /**
     * [gapMs] and [firstDayMs] come from Remote Config and may only be longer than the rules
     * here; shorter values are ignored (see RemoteSettings).
     */
    fun interstitialAllowed(
        now: Long,
        installedAt: Long,
        lastFullScreenAt: Long,
        gapMs: Long = MIN_FULL_SCREEN_GAP_MS,
        firstDayMs: Long = FIRST_DAY_MS
    ): Boolean =
        !isFirstDay(now, installedAt, firstDayMs) &&
            atLeastSince(now, lastFullScreenAt, gapMs.coerceAtLeast(MIN_FULL_SCREEN_GAP_MS))

    /**
     * Whether an interstitial that has waited since [askedAt] may still come up. A touch or key
     * since then ([lastInteractionAt]) means the user has moved on, and the ad would land under
     * their next tap; so does a screen that is no longer in front ([inFront]). Both times come
     * from the same clock.
     */
    fun delayedInterstitialAllowed(askedAt: Long, lastInteractionAt: Long, inFront: Boolean): Boolean =
        inFront && lastInteractionAt <= askedAt

    fun appOpenAllowed(
        now: Long,
        installedAt: Long,
        lastFullScreenAt: Long,
        lastAppOpenAt: Long,
        coldLaunchFromLauncher: Boolean,
        gapMs: Long = MIN_FULL_SCREEN_GAP_MS,
        firstDayMs: Long = FIRST_DAY_MS
    ): Boolean =
        coldLaunchFromLauncher &&
            !isFirstDay(now, installedAt, firstDayMs) &&
            atLeastSince(now, lastFullScreenAt, gapMs.coerceAtLeast(MIN_FULL_SCREEN_GAP_MS)) &&
            atLeastSince(now, lastAppOpenAt, APP_OPEN_GAP_MS)

    /**
     * How many of the user's rows come before the native ad, or null for no ad: a short list
     * would be mostly ad, and the ad is never the first thing in it.
     */
    fun nativeAdSlot(rowCount: Int): Int? = if (rowCount >= NATIVE_AFTER_ROWS) NATIVE_AFTER_ROWS else null

    fun isPremiumUnlocked(now: Long, unlockedUntil: Long): Boolean = now < unlockedUntil

    /** A second unlock while one is running extends it from now, it doesn't stack. */
    fun premiumUnlockedUntil(now: Long): Long = now + PREMIUM_UNLOCK_MS

    fun isFresh(now: Long, loadedAt: Long): Boolean = loadedAt in 1..now && now - loadedAt < LOADED_AD_MAX_AGE_MS
}
