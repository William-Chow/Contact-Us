package com.kotlin.mvvm.contact.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * The app's own Analytics events: a few steps that say whether people get value from the app.
 * First open, sessions, screens and ad impressions are recorded by the SDK itself.
 *
 * Never put a contact's name, number, birthday or the wish text in a parameter: values here are
 * fixed words chosen by the app only.
 */
object Events {

    /** The answer to the contacts permission prompt (import). Param [P_GRANTED]: 1 or 0. */
    const val CONTACTS_PERMISSION = "contacts_permission"

    /** The first birthday saved on this install, however it got there. */
    const val FIRST_BIRTHDAY_ADDED = "first_birthday_added"

    /** A wish handed to another app. Params [P_METHOD] (text / card) and [P_DESIGN] for cards. */
    const val WISH_SENT = "wish_sent"

    /** The "sent" card closed. Param [P_VIA]: done (leads on to the interstitial) or dismiss. */
    const val SENT_CARD_CLOSED = "sent_card_closed"

    /** Premium card designs unlocked for 24 h. Param [P_VIA]: rewarded_ad or no_ad (fallback). */
    const val PREMIUM_UNLOCKED = "premium_unlocked"

    /** The first of a home screen widget placed. Param [P_WIDGET]: upcoming / next_birthdays. */
    const val WIDGET_ADDED = "widget_added"

    const val P_GRANTED = "granted"
    const val P_METHOD = "method"
    const val P_DESIGN = "design"
    const val P_VIA = "via"
    const val P_WIDGET = "widget"

    /** All event names, for the test that keeps them within Analytics' naming rules. */
    val all = listOf(
        CONTACTS_PERMISSION, FIRST_BIRTHDAY_ADDED, WISH_SENT,
        SENT_CARD_CLOSED, PREMIUM_UNLOCKED, WIDGET_ADDED
    )

    fun log(context: Context, name: String, vararg params: Pair<String, Any>) {
        val bundle = Bundle().apply {
            params.forEach { (key, value) ->
                when (value) {
                    is Long -> putLong(key, value)
                    is Int -> putLong(key, value.toLong())
                    else -> putString(key, value.toString())
                }
            }
        }
        // Statistics must never break the app (unit tests have no Firebase, for one).
        runCatching { FirebaseAnalytics.getInstance(context.applicationContext).logEvent(name, bundle) }
    }
}
