package com.kotlin.mvvm.contact.reminders

import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Reminders
import java.time.LocalDate
import java.time.ZoneId

/**
 * Decides which notifications the daily check posts. Pure, so it is unit-tested without
 * WorkManager or a clock.
 *
 * - A birthday is announced on the day, and also the day before when the user asked for that.
 * - A keep-in-touch reminder is announced on the day it falls due and, while the person still
 *   hasn't been contacted, again every [CATCH_UP_REPEAT_DAYS] days. Because each announcement has
 *   its own key, one that falls on a day the check didn't run still goes out on the next run.
 */
object ReminderPlanner {

    const val CATCH_UP_REPEAT_DAYS = 7

    sealed interface Planned {
        /** Unique per announcement, so it is posted once (see [ReminderSettings.notifiedKeys]). */
        val key: String
        val contact: Contact
    }

    data class BirthdayToday(override val contact: Contact, val date: LocalDate, val turning: Int?) : Planned {
        override val key get() = "bday:${contact.id}:$date"
    }

    data class BirthdayTomorrow(override val contact: Contact, val date: LocalDate, val turning: Int?) : Planned {
        override val key get() = "eve:${contact.id}:$date"
    }

    data class CatchUp(override val contact: Contact, val due: LocalDate, val daysOverdue: Int) : Planned {
        override val key get() = "catch:${contact.id}:$due:${daysOverdue / CATCH_UP_REPEAT_DAYS}"
    }

    fun plan(
        contacts: List<Contact>,
        today: LocalDate,
        zone: ZoneId,
        prefs: ReminderPrefs,
        alreadyNotified: Set<String>
    ): List<Planned> {
        val planned = mutableListOf<Planned>()
        if (prefs.birthdays) {
            contacts.forEach { contact ->
                val birthday = contact.birthday ?: return@forEach
                val next = birthday.nextOccurrence(today)
                when (Reminders.daysBetween(today, next)) {
                    0 -> planned += BirthdayToday(contact, next, birthday.ageAt(next))
                    1 -> if (prefs.dayBefore) planned += BirthdayTomorrow(contact, next, birthday.ageAt(next))
                }
            }
        }
        if (prefs.catchUps) {
            contacts.forEach { contact ->
                val due = Reminders.catchUpDue(contact, zone) ?: return@forEach
                val overdue = Reminders.daysBetween(due, today)
                if (overdue >= 0) planned += CatchUp(contact, due, overdue)
            }
        }
        return planned.filterNot { it.key in alreadyNotified }
    }
}
