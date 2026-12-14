package com.kotlin.mvvm.contact.reminders

import android.content.Context
import android.content.Intent
import com.kotlin.mvvm.contact.analytics.Events

/**
 * Marks the intents behind a reminder notification and its buttons, so the screen they open can
 * log [Events.REMINDER_OPENED]. Only the kind of reminder travels, never who it is about.
 */
object ReminderTap {

    private const val EXTRA_KIND = "reminder_kind"

    fun kind(item: ReminderPlanner.Planned): String = when (item) {
        is ReminderPlanner.BirthdayToday -> "birthday_today"
        is ReminderPlanner.BirthdayTomorrow -> "birthday_tomorrow"
        is ReminderPlanner.CatchUp -> "catch_up"
    }

    fun mark(intent: Intent, item: ReminderPlanner.Planned): Intent = intent.putExtra(EXTRA_KIND, kind(item))

    /** Logs once per tap; [action] is open, wish, call or whatsapp. No-op for other launches. */
    fun logIfFromReminder(context: Context, intent: Intent?, action: String) {
        val kind = intent?.getStringExtra(EXTRA_KIND) ?: return
        Events.log(context, Events.REMINDER_OPENED, Events.P_KIND to kind, Events.P_ACTION to action)
    }
}
