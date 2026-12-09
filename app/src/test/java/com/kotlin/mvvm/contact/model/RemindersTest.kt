package com.kotlin.mvvm.contact.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RemindersTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 28)

    private fun millis(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun person(
        id: String,
        birthday: Birthday? = null,
        every: Int? = null,
        from: LocalDate? = null,
        contacted: LocalDate? = null,
        expiresAt: Long? = null
    ) = Contact(
        id = id,
        firstName = id,
        lastName = "",
        birthday = birthday,
        keepInTouchDays = every,
        keepInTouchFrom = from?.let(::millis),
        lastContactedAt = contacted?.let(::millis),
        expiresAt = expiresAt
    )

    @Test
    fun catchUpCountsFromTheLaterOfLastContactAndWhenTheReminderStarted() {
        // Reminder set on the 1st, never contacted: due 14 days later.
        assertEquals(
            LocalDate.of(2026, 11, 15),
            Reminders.catchUpDue(person("a", every = 14, from = LocalDate.of(2026, 11, 1)), zone)
        )
        // Contacted after the reminder was set: counts from the contact.
        assertEquals(
            LocalDate.of(2026, 12, 4),
            Reminders.catchUpDue(
                person("b", every = 14, from = LocalDate.of(2026, 11, 1), contacted = LocalDate.of(2026, 11, 20)),
                zone
            )
        )
        assertNull(Reminders.catchUpDue(person("c", contacted = today), zone))
    }

    @Test
    fun upcomingPutsOverdueAndTodayFirstAndSkipsWhatIsTooFarAway() {
        val contacts = listOf(
            person("in-ten", birthday = Birthday(12, 8)),
            person("overdue", every = 7, from = LocalDate.of(2026, 11, 1)),
            person("today", birthday = Birthday(11, 28, 1990)),
            person("far", birthday = Birthday(6, 1)),
            person("soon", every = 7, from = LocalDate.of(2026, 11, 24)),
            person("later", every = 30, from = today)
        )

        val items = Reminders.upcoming(contacts, today, zone)

        assertEquals(listOf("today", "overdue", "soon", "in-ten"), items.map { it.contact.id })
        val birthday = items.first() as Reminders.BirthdayItem
        assertEquals(36, birthday.turning)
        assertEquals(-20, items[1].daysAway)
    }

    @Test
    fun nextBirthdaysAreTheSoonestHoweverFarOffWithoutTemporaryContacts() {
        val contacts = listOf(
            person("june", birthday = Birthday(6, 1)),
            person("bea", birthday = Birthday(12, 8)),
            person("no-birthday", every = 7, from = today),
            person("amy", birthday = Birthday(12, 8)),
            person("temporary", birthday = Birthday(11, 29), expiresAt = millis(today.plusDays(3))),
            person("today", birthday = Birthday(11, 28, 1990)),
            person("january", birthday = Birthday(1, 15))
        )

        val next = Reminders.nextBirthdays(contacts, today, limit = 4)

        // Same day: by name. Past the 30-day Upcoming horizon still counts.
        assertEquals(listOf("today", "amy", "bea", "january"), next.map { it.contact.id })
        assertEquals(LocalDate.of(2027, 1, 15), next.last().date)
        assertEquals(0, Reminders.nextBirthdays(emptyList(), today, limit = 3).size)
        assertEquals(5, Reminders.nextBirthdays(contacts, today, limit = 10).size)
    }
}
