package com.kotlin.mvvm.contact.ads

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.config.RemoteSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The three full-screen formats, each in the one place it belongs:
 * - App open: a cold start from the launcher, shown only while the splash screen still covers the
 *   app, so it never lands over content someone is about to tap.
 * - Interstitial: after a birthday wish has gone out and the user closes the "sent" card, between
 *   two screens of the app. Never between a tap and the send, never when switching back to the
 *   app (AdMob reserves that for app-open ads), and a moment after the tap that closed the card,
 *   not under it.
 * - Rewarded: only when the user asks to unlock the premium card designs.
 * All of it waits for UMP consent and follows [AdRules]. Everything runs on the main thread.
 */
object FullScreenAds {

    private const val TAG = "FullScreenAds"

    private val main = Handler(Looper.getMainLooper())

    private fun now() = System.currentTimeMillis()

    private fun canRequestAds() = ConsentManager.state.value.canRequestAds

    private fun request() = AdRequest.Builder().build()

    // --- App open -------------------------------------------------------------------------------

    /**
     * Off since 2026-12-15. The AdMob account was suspended on 2026-12-13 for invalid traffic and
     * the app-open format had the worst click-through of any (26.8% over the old unit, against
     * about 10% for clean traffic). The 6.3 rules below (cold start only, under the splash, not on
     * day one, every 4 h) made it much safer, but one more strike means a permanent ban, so the
     * format stays off at least until the account is back (about 2027-01-11) and the banner and
     * interstitial numbers have been watched for a while. The code is kept: flip this to turn it on.
     */
    const val APP_OPEN_ENABLED = false

    /** Splash time the ad may use before the app shows without it. */
    private const val APP_OPEN_WAIT_MS = 4_000L

    /**
     * Whether this cold start may hold the splash screen for an app-open ad. Consent is not
     * checked here: UMP only reports it once this session's update has run, which [showAppOpen]
     * waits for under the splash.
     */
    fun appOpenAllowed(context: Context, coldLaunchFromLauncher: Boolean): Boolean {
        if (!APP_OPEN_ENABLED || TestLab.isRunning(context)) return false
        val prefs = AdPrefs.get(context)
        return AdRules.appOpenAllowed(
            now = now(),
            installedAt = prefs.installedAt,
            lastFullScreenAt = prefs.lastFullScreenAt,
            lastAppOpenAt = prefs.lastAppOpenAt,
            coldLaunchFromLauncher = coldLaunchFromLauncher,
            gapMs = RemoteSettings.current.fullScreenGapMs,
            firstDayMs = RemoteSettings.current.firstDayMs
        )
    }

    /**
     * Gathers consent for this session (UMP's stored answer isn't reported before that), then
     * loads an app-open ad and shows it if all of that is done within [APP_OPEN_WAIT_MS] while
     * [activity] is still in front. [onSplashCanGo] fires once: when the ad is on screen, or when
     * there will be no ad. An ad that arrives later is dropped rather than shown over the app, and
     * a consent form that has to go up ends the wait with no ad.
     */
    fun showAppOpen(activity: Activity, onSplashCanGo: () -> Unit) {
        var settled = false
        val timeout = Runnable { if (!settled) { settled = true; onSplashCanGo() } }
        fun settle() {
            main.removeCallbacks(timeout)
            if (settled) return
            settled = true
            onSplashCanGo()
        }
        main.postDelayed(timeout, APP_OPEN_WAIT_MS)
        var requested = false
        fun load() {
            if (settled || requested) return
            requested = true
            // Once the ad is about to go up, the timeout must not drop the splash from under it.
            loadAppOpen(activity, isSettled = { settled }, beforeShow = { main.removeCallbacks(timeout) }, settle = ::settle)
        }
        if (canRequestAds()) load()
        if (!ConsentManager.isSettled) {
            ConsentManager.gather(
                activity,
                onFormShowing = { settle() },
                onReady = { allowed -> if (allowed) load() else settle() }
            )
        } else if (!canRequestAds()) {
            settle()
        }
    }

    private fun loadAppOpen(
        activity: Activity,
        isSettled: () -> Boolean,
        beforeShow: () -> Unit,
        settle: () -> Unit
    ) {
        AppOpenAd.load(
            activity,
            activity.getString(R.string.admob_app_open_ad_unit_id),
            request(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    if (isSettled() || !isInFront(activity)) {
                        settle()
                        return
                    }
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() = settle()
                        override fun onAdFailedToShowFullScreenContent(error: AdError) = settle()
                        override fun onAdDismissedFullScreenContent() = settle()
                    }
                    beforeShow()
                    recordShown(activity, appOpen = true)
                    ad.show(activity)
                }

                override fun onAdFailedToLoad(error: LoadAdError) = settle()
            }
        )
    }

    /** A cold start from the launcher icon, not a widget, notification, recents or restore. */
    fun isLauncherIntent(intent: Intent?): Boolean =
        intent != null &&
            intent.action == Intent.ACTION_MAIN &&
            intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    // --- Interstitial ---------------------------------------------------------------------------

    private var interstitial: InterstitialAd? = null
    private var interstitialLoadedAt = 0L
    private var interstitialLoading = false

    /** Gets an interstitial ready while the user writes a wish, so none has to load later. */
    fun preloadInterstitial(context: Context) {
        if (!canRequestAds() || interstitialLoading || !RemoteSettings.current.interstitialEnabled) return
        if (AdRules.isFirstDay(now(), AdPrefs.get(context).installedAt, RemoteSettings.current.firstDayMs)) return
        if (interstitial != null && AdRules.isFresh(now(), interstitialLoadedAt)) return
        interstitialLoading = true
        InterstitialAd.load(
            context.applicationContext,
            context.getString(R.string.admob_interstitial_ad_unit_id),
            request(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoadedAt = now()
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialLoading = false
                }
            }
        )
    }

    /** When the user last touched the app or pressed a key (elapsedRealtime). */
    private var lastInteractionAt = 0L
    private var pendingInterstitial: Runnable? = null

    /** Any touch or key in a screen that can show the interstitial (Activity.onUserInteraction). */
    fun noteInteraction() {
        lastInteractionAt = SystemClock.elapsedRealtime()
    }

    /** The screen went away (another screen, another app, screen off): the waiting ad is off. */
    fun cancelPendingInterstitial() {
        pendingInterstitial?.let { main.removeCallbacks(it) }
        pendingInterstitial = null
    }

    /**
     * Shows the waiting interstitial [AdRules.INTERSTITIAL_DELAY_MS] from now, if the pacing
     * allows one and the user has left the screen alone by then. One that is called off doesn't
     * count as shown: the ad and the pacing stay as they were for the next wish.
     */
    fun showInterstitialSoon(activity: Activity) {
        cancelPendingInterstitial()
        if (!interstitialDue(activity)) return
        val askedAt = SystemClock.elapsedRealtime()
        val show = Runnable {
            pendingInterstitial = null
            // The focus check covers what leaves the activity resumed: a dialog of ours, the
            // notification shade.
            val inFront = isResumed(activity) && activity.hasWindowFocus()
            if (!AdRules.delayedInterstitialAllowed(askedAt, lastInteractionAt, inFront)) {
                Log.i(TAG, "interstitial called off: the user has moved on")
                return@Runnable
            }
            val ad = interstitial
            if (ad == null || !interstitialDue(activity)) return@Runnable
            interstitial = null
            recordShown(activity, appOpen = false)
            ad.show(activity)
        }
        pendingInterstitial = show
        main.postDelayed(show, AdRules.INTERSTITIAL_DELAY_MS)
    }

    private fun interstitialDue(context: Context): Boolean {
        val prefs = AdPrefs.get(context)
        val remote = RemoteSettings.current
        return interstitial != null && canRequestAds() && remote.interstitialEnabled &&
            AdRules.isFresh(now(), interstitialLoadedAt) &&
            AdRules.interstitialAllowed(now(), prefs.installedAt, prefs.lastFullScreenAt, remote.fullScreenGapMs, remote.firstDayMs)
    }

    // --- Rewarded -------------------------------------------------------------------------------

    enum class RewardOutcome {
        /** Watched to the end: unlock. */
        EARNED,

        /** Closed before the reward: stay locked. */
        CLOSED_EARLY,

        /** No ad could be had (offline, no fill, no consent): the app unlocks anyway. */
        UNAVAILABLE
    }

    private const val REWARDED_WAIT_MS = 8_000L

    private var rewarded: RewardedAd? = null
    private var rewardedLoadedAt = 0L
    private var rewardedLoading = false
    private var rewardedWaiter: ((RewardedAd?) -> Unit)? = null

    private val _rewardedBusy = MutableStateFlow(false)

    /** True while the user waits for the ad they asked for. */
    val rewardedBusy: StateFlow<Boolean> = _rewardedBusy.asStateFlow()

    /** Starts loading when the premium designs are on screen and still locked. */
    fun preloadRewarded(context: Context) {
        if (!canRequestAds() || rewardedLoading || !RemoteSettings.current.rewardedEnabled) return
        if (rewarded != null && AdRules.isFresh(now(), rewardedLoadedAt)) return
        rewardedLoading = true
        RewardedAd.load(
            context.applicationContext,
            context.getString(R.string.admob_rewarded_ad_unit_id),
            request(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewarded = ad
                    rewardedLoadedAt = now()
                    rewardedLoading = false
                    rewardedWaiter?.let { waiter ->
                        rewardedWaiter = null
                        waiter(takeRewarded())
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedLoading = false
                    rewardedWaiter?.let { waiter ->
                        rewardedWaiter = null
                        waiter(null)
                    }
                }
            }
        )
    }

    private fun takeRewarded(): RewardedAd? {
        val ad = rewarded?.takeIf { AdRules.isFresh(now(), rewardedLoadedAt) }
        rewarded = null
        return ad
    }

    /**
     * Shows the rewarded ad the user asked for, loading it first if needed (up to
     * [REWARDED_WAIT_MS]), and reports how it went.
     */
    fun showRewarded(activity: Activity, onOutcome: (RewardOutcome) -> Unit) {
        if (_rewardedBusy.value) return
        // Switched off remotely: the premium designs unlock without an ad, as when none loads.
        if (!canRequestAds() || !RemoteSettings.current.rewardedEnabled) {
            onOutcome(RewardOutcome.UNAVAILABLE)
            return
        }
        _rewardedBusy.value = true
        var answered = false
        fun answer(outcome: RewardOutcome) {
            if (answered) return
            answered = true
            _rewardedBusy.value = false
            onOutcome(outcome)
        }
        fun present(ad: RewardedAd?) {
            if (ad == null || !isInFront(activity)) {
                answer(if (ad == null) RewardOutcome.UNAVAILABLE else RewardOutcome.CLOSED_EARLY)
                return
            }
            var earned = false
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() =
                    answer(if (earned) RewardOutcome.EARNED else RewardOutcome.CLOSED_EARLY)

                override fun onAdFailedToShowFullScreenContent(error: AdError) =
                    answer(RewardOutcome.UNAVAILABLE)
            }
            recordShown(activity, appOpen = false)
            ad.show(activity) { earned = true }
        }

        val ready = takeRewarded()
        if (ready != null) {
            present(ready)
            return
        }
        val timeout = Runnable {
            if (rewardedWaiter != null) {
                rewardedWaiter = null
                answer(RewardOutcome.UNAVAILABLE)
            }
        }
        rewardedWaiter = { ad ->
            main.removeCallbacks(timeout)
            present(ad)
        }
        main.postDelayed(timeout, REWARDED_WAIT_MS)
        preloadRewarded(activity)
    }

    // --- Shared ---------------------------------------------------------------------------------

    private fun recordShown(context: Context, appOpen: Boolean) {
        val prefs = AdPrefs.get(context)
        val at = now()
        prefs.lastFullScreenAt = at
        if (appOpen) prefs.lastAppOpenAt = at
    }

    private fun isInFront(activity: Activity): Boolean = isAtLeast(activity, Lifecycle.State.STARTED)

    private fun isResumed(activity: Activity): Boolean = isAtLeast(activity, Lifecycle.State.RESUMED)

    private fun isAtLeast(activity: Activity, state: Lifecycle.State): Boolean =
        !activity.isFinishing && !activity.isDestroyed &&
            (activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(state) != false
}
