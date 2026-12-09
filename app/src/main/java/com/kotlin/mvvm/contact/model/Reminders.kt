package com.kotlin.mvvm.contact.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * What is coming up: birthdays and people the user wanted to keep in touch with. Pure, so the
 * Upcoming screen, the widget and the daily notifications all agree and it is unit-tested.
 */
object Reminders {

    /** Birthdays this many days ahead are listed under Coming up. */
    const val BIRTHDAY_HORIZON_DAYS = 30

    /** Keep-in-touch reminders this many days ahead are listed under Coming up. */
    const val CATCH_UP_HORIZON_DAYS = 7

    sealed interface Item {
        val contact: Contact
        val date: LocalDate

        /** Days from today; 0 is today and a negative number is overdue. */
        val daysAway: Int
    }

    data class BirthdayItem(
        override val contact: Contact,
        override val date: LocalDate,
        override val daysAway: Int,
        /** The age turned on [date], when the birth year is known. */
        val turning: Int?
    ) : Item

    data class CatchUpItem(
        override val contact: Contact,
        override val date: LocalDate,
        override val daysAway: Int
    ) : Item

    fun nextBirthday(contact: Contact, today: LocalDate): BirthdayItem? {
        val birthday = contact.birthday ?: return null
        val date = birthday.nextOccurrence(today)
        return BirthdayItem(contact, date, daysBetween(today, date), birthday.ageAt(date))
    }

    /**
     * When the user should next be in touch: the interval after they last were, or after the
     * reminder was turned on if they haven't been since. Null when there is no reminder.
     */
    fun catchUpDue(contact: Contact, zone: ZoneId): LocalDate? {
        val days = contact.keepInTouchDays?.takeIf { it > 0 } ?: return null
        val from = listOfNotNull(contact.lastContactedAt, contact.keepInTouchFrom).maxOrNull()
            ?: return null
        return toDate(from, zone).plusDays(days.toLong())
    }

    fun nextCatchUp(contact: Contact, today: LocalDate, zone: ZoneId): CatchUpItem? {
        val due = catchUpDue(contact, zone) ?: return null
        return CatchUpItem(contact, due, daysBetween(today, due))
    }

    /**
     * Everything to show on the Upcoming screen: birthdays in the next [BIRTHDAY_HORIZON_DAYS]
     * days, and keep-in-touch reminders that are overdue or due within [CATCH_UP_HORIZON_DAYS].
     * Most urgent first; on the same day birthdays come before reminders.
     */
    fun upcoming(contacts: List<Contact>, today: LocalDate, zone: ZoneId): List<Item> {
        val birthdays = contacts.mapNotNull { nextBirthday(it, today) }
            .filter { it.daysAway <= BIRTHDAY_HORIZON_DAYS }
        val catchUps = contacts.mapNotNull { nextCatchUp(it, today, zone) }
            .filter { it.daysAway <= CATCH_UP_HORIZON_DAYS }
        return (birthdays + catchUps).sortedWith(
            compareBy<Item> { it.daysAway.coerceAtLeast(0) }
                .thenBy { if (it is BirthdayItem) 0 else 1 }
                .thenBy { it.daysAway }
                .thenBy { ContactNames.displayName(it.contact.firstName, it.contact.lastName).lowercase() }
        )
    }

    /**
     * The next [limit] birthdays however far off, soonest first, for the Next birthdays widget and
     * the card after a wish. Temporary contacts from Chat without saving are left out.
     */
    fun nextBirthdays(contacts: List<Contact>, today: LocalDate, limit: Int): List<BirthdayItem> =
        contacts.asSequence()
            .filter { it.expiresAt == null }
            .mapNotNull { nextBirthday(it, today) }
            .sortedWith(
                compareBy<BirthdayItem> { it.daysAway }
                    .thenBy { ContactNames.displayName(it.contact.firstName, it.contact.lastName).lowercase() }
            )
            .take(limit)
            .toList()

    fun toDate(epochMillis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun daysBetween(from: LocalDate, to: LocalDate): Int =
        ChronoUnit.DAYS.between(from, to).toInt()
}
