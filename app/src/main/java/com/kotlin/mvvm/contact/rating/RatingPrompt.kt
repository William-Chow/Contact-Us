package com.kotlin.mvvm.contact.rating

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import com.google.android.play.core.review.ReviewManagerFactory
import com.kotlin.mvvm.contact.ads.AdPrefs
import com.kotlin.mvvm.contact.ads.TestLab
import com.kotlin.mvvm.contact.analytics.Events
import com.kotlin.mvvm.contact.config.RemoteSettings
import java.util.concurrent.TimeUnit

/**
 * When to ask for a rating. Pure, so it is unit-tested.
 *
 * Once per install, through Google Play's own window (Play may still decide not to show it), and
 * only from someone who has had the app a few days and used it for what it is for: sending
 * birthday wishes. Never with a question of our own in front of it (Play's policy), never twice.
 */
object RatingRules {

    val MIN_INSTALLED_MS: Long = TimeUnit.DAYS.toMillis(3)
    const val MIN_WISHES_SENT = 2

    fun shouldAsk(now: Long, installedAt: Long, wishesSent: Int, alreadyAsked: Boolean, enabled: Boolean): Boolean =
        enabled && !alreadyAsked && wishesSent >= MIN_WISHES_SENT && now - installedAt >= MIN_INSTALLED_MS
}

/** Counts wishes and opens Play's rating window when [RatingRules] says it is time. */
object RatingPrompt {

    private const val PREFS = "rating"
    private const val KEY_WISHES_SENT = "wishes_sent"
    private const val KEY_ASKED = "asked"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recordWishSent(context: Context) {
        val prefs = prefs(context)
        prefs.edit { putInt(KEY_WISHES_SENT, prefs.getInt(KEY_WISHES_SENT, 0) + 1) }
    }

    /**
     * Asks Play for the rating window if it is time, and returns whether it did. The caller skips
     * the interstitial that moment: one interruption at a time.
     */
    fun askIfDue(activity: Activity): Boolean {
        if (TestLab.isRunning(activity)) return false
        val prefs = prefs(activity)
        val due = RatingRules.shouldAsk(
            now = System.currentTimeMillis(),
            installedAt = AdPrefs.get(activity).installedAt,
            wishesSent = prefs.getInt(KEY_WISHES_SENT, 0),
            alreadyAsked = prefs.getBoolean(KEY_ASKED, false),
            enabled = RemoteSettings.current.ratingPromptEnabled
        )
        if (!due) return false
        // Recorded before asking: Play shows the window at most a few times a year and never
        // says whether it did, so asking again later would mostly be a silent no-op anyway.
        prefs.edit { putBoolean(KEY_ASKED, true) }
        Events.log(activity, Events.RATING_PROMPT)
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { request ->
                if (request.isSuccessful && !activity.isFinishing && !activity.isDestroyed) {
                    manager.launchReviewFlow(activity, request.result)
                }
            }
        }
        return true
    }
}
