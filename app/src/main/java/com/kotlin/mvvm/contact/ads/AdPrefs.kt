package com.kotlin.mvvm.contact.ads

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the ad pacing needs to remember between launches, in the app's own preferences. */
class AdPrefs private constructor(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("ads", Context.MODE_PRIVATE)

    /**
     * When the app was first installed on this phone. Android's own record, so people updating
     * from an earlier version are not treated as new; kept here the first time it is read.
     */
    var installedAt: Long
        get() {
            val stored = prefs.getLong(KEY_INSTALLED_AT, 0L)
            if (stored > 0L) return stored
            val installed = try {
                app.packageManager.getPackageInfo(app.packageName, 0).firstInstallTime
            } catch (e: Exception) {
                System.currentTimeMillis()
            }
            prefs.edit { putLong(KEY_INSTALLED_AT, installed) }
            return installed
        }
        set(value) = prefs.edit { putLong(KEY_INSTALLED_AT, value) }

    /** The last app-open, interstitial or rewarded ad, whichever came last. */
    var lastFullScreenAt: Long
        get() = prefs.getLong(KEY_LAST_FULL_SCREEN, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_FULL_SCREEN, value) }

    var lastAppOpenAt: Long
        get() = prefs.getLong(KEY_LAST_APP_OPEN, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_APP_OPEN, value) }

    private val _premiumUntil = MutableStateFlow(prefs.getLong(KEY_PREMIUM_UNTIL, 0L))

    /** Until when the premium card designs are unlocked (epoch millis; 0 = never unlocked). */
    val premiumUntil: StateFlow<Long> = _premiumUntil.asStateFlow()

    fun setPremiumUntil(value: Long) {
        prefs.edit { putLong(KEY_PREMIUM_UNTIL, value) }
        _premiumUntil.value = value
    }

    /** The user closed the "add the widget" card on Upcoming; it doesn't come back. */
    var widgetCardDismissed: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_CARD_DISMISSED, false)
        set(value) = prefs.edit { putBoolean(KEY_WIDGET_CARD_DISMISSED, value) }

    companion object {
        private const val KEY_INSTALLED_AT = "installed_at"
        private const val KEY_LAST_FULL_SCREEN = "last_full_screen"
        private const val KEY_LAST_APP_OPEN = "last_app_open"
        private const val KEY_PREMIUM_UNTIL = "premium_until"
        private const val KEY_WIDGET_CARD_DISMISSED = "widget_card_dismissed"

        @Volatile
        private var instance: AdPrefs? = null

        fun get(context: Context): AdPrefs =
            instance ?: synchronized(this) {
                instance ?: AdPrefs(context).also { instance = it }
            }
    }
}
