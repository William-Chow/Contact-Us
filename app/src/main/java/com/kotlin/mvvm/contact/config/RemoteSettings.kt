package com.kotlin.mvvm.contact.config

import android.content.Context
import android.content.pm.ApplicationInfo
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.kotlin.mvvm.contact.ads.AdRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/**
 * Settings that can change without a release, from Firebase Remote Config.
 *
 * Ads may only ever get *more* careful from here: every value is clamped so the remote side can
 * switch a format off or space ads out further, but never below the rules in [AdRules]
 * (24 hours with no full-screen ads after install, 4 minutes between full-screen ads). The AdMob
 * account was suspended for invalid traffic on 2026-12-13; a second strike is a permanent ban.
 *
 * The parameters live in the Firebase project shared with other apps, hence the `contact_` prefix.
 * With no network, or before the first fetch, the in-app defaults below apply (today's behaviour).
 */
object RemoteSettings {

    data class Values(
        val bannerEnabled: Boolean = true,
        val nativeEnabled: Boolean = true,
        val interstitialEnabled: Boolean = true,
        val rewardedEnabled: Boolean = true,
        val fullScreenGapMs: Long = AdRules.MIN_FULL_SCREEN_GAP_MS,
        val firstDayMs: Long = AdRules.FIRST_DAY_MS,
        val ratingPromptEnabled: Boolean = true
    )

    const val KEY_BANNER = "contact_ads_banner_on"
    const val KEY_NATIVE = "contact_ads_native_on"
    const val KEY_INTERSTITIAL = "contact_ads_interstitial_on"
    const val KEY_REWARDED = "contact_ads_rewarded_on"
    const val KEY_GAP_MINUTES = "contact_ads_full_screen_gap_minutes"
    const val KEY_FIRST_DAY_HOURS = "contact_ads_no_full_screen_hours"
    const val KEY_RATING_PROMPT = "contact_rating_prompt_on"

    val defaults: Map<String, Any> = mapOf(
        KEY_BANNER to true,
        KEY_NATIVE to true,
        KEY_INTERSTITIAL to true,
        KEY_REWARDED to true,
        KEY_GAP_MINUTES to TimeUnit.MILLISECONDS.toMinutes(AdRules.MIN_FULL_SCREEN_GAP_MS),
        KEY_FIRST_DAY_HOURS to TimeUnit.MILLISECONDS.toHours(AdRules.FIRST_DAY_MS),
        KEY_RATING_PROMPT to true
    )

    /** Upper bounds, so a typo (minutes typed as seconds, say) can't do anything silly either. */
    private val MAX_GAP_MS = TimeUnit.DAYS.toMillis(1)
    private val MAX_FIRST_DAY_MS = TimeUnit.DAYS.toMillis(30)

    /**
     * Turns raw remote numbers into values the app may use. Pure, so it is unit-tested: values
     * below today's rules are raised to them, and anything unreadable falls back to the rule.
     */
    fun clamp(
        banner: Boolean,
        native: Boolean,
        interstitial: Boolean,
        rewarded: Boolean,
        gapMinutes: Long,
        firstDayHours: Long,
        ratingPrompt: Boolean
    ): Values = Values(
        bannerEnabled = banner,
        nativeEnabled = native,
        interstitialEnabled = interstitial,
        rewardedEnabled = rewarded,
        fullScreenGapMs = TimeUnit.MINUTES.toMillis(gapMinutes.coerceAtLeast(0))
            .coerceIn(AdRules.MIN_FULL_SCREEN_GAP_MS, MAX_GAP_MS),
        firstDayMs = TimeUnit.HOURS.toMillis(firstDayHours.coerceAtLeast(0))
            .coerceIn(AdRules.FIRST_DAY_MS, MAX_FIRST_DAY_MS),
        ratingPromptEnabled = ratingPrompt
    )

    private val _values = MutableStateFlow(Values())

    /** What the app uses now. Observed by the banner and the native slot. */
    val values: StateFlow<Values> = _values.asStateFlow()

    val current: Values get() = _values.value

    /**
     * Applies the last fetched values at once (from disk, no network), then fetches new ones in
     * the background. Called from Application.onCreate. Never throws: Remote Config failing must
     * leave the app on its built-in rules.
     */
    fun start(context: Context) {
        runCatching {
            val config = FirebaseRemoteConfig.getInstance()
            val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            config.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    // Debug builds see console changes at once; real phones check twice a day.
                    .setMinimumFetchIntervalInSeconds(if (debuggable) 0L else TimeUnit.HOURS.toSeconds(12))
                    .build()
            )
            // Until the defaults are in, a missing key would read as false: [values] keeps the
            // built-in Values() meanwhile, and the stored values replace them once readable.
            config.setDefaultsAsync(defaults).addOnCompleteListener {
                runCatching { publish(config) }
                config.fetchAndActivate().addOnCompleteListener { runCatching { publish(config) } }
            }
        }
    }

    private fun publish(config: FirebaseRemoteConfig) {
        _values.value = clamp(
            banner = config.getBoolean(KEY_BANNER),
            native = config.getBoolean(KEY_NATIVE),
            interstitial = config.getBoolean(KEY_INTERSTITIAL),
            rewarded = config.getBoolean(KEY_REWARDED),
            gapMinutes = config.getLong(KEY_GAP_MINUTES),
            firstDayHours = config.getLong(KEY_FIRST_DAY_HOURS),
            ratingPrompt = config.getBoolean(KEY_RATING_PROMPT)
        )
    }
}
