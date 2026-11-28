package com.kotlin.mvvm.contact.reminders

import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Contact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ReminderPlannerTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 28)

    private fun millis(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private val birthdayToday = Contact("bday", "Ada", "", birthday = Birthday(11, 28, 1990))
    private val birthdayTomorrow = Contact("eve", "Alan", "", birthday = Birthday(11, 29))
    private val dueToday = Contact(
        "due", "Grace", "", keepInTouchDays = 7, keepInTouchFrom = millis(today.minusDays(7))
    )

    private fun plan(
        contacts: List<Contact>,
        prefs: ReminderPrefs = ReminderPrefs(),
        notified: Set<String> = emptySet(),
        on: LocalDate = today
    ) = ReminderPlanner.plan(contacts, on, zone, prefs, notified)

    @Test
    fun announcesBirthdaysOnTheDayAndTheEveOnlyWhenAsked() {
        assertEquals(
            listOf(ReminderPlanner.BirthdayToday(birthdayToday, today, 36)),
            plan(listOf(birthdayToday, birthdayTomorrow))
        )
        assertEquals(
            listOf("bday", "eve"),
            plan(listOf(birthdayToday, birthdayTomorrow), ReminderPrefs(dayBefore = true)).map { it.contact.id }
        )
        assertTrue(plan(listOf(birthdayToday), ReminderPrefs(birthdays = false)).isEmpty())
    }

    @Test
    fun neverRepeatsAnAnnouncementButNextYearsBirthdayIsNew() {
        val first = plan(listOf(birthdayToday))
        assertTrue(plan(listOf(birthdayToday), notified = first.map { it.key }.toSet()).isEmpty())

        val nextYear = plan(listOf(birthdayToday), notified = first.map { it.key }.toSet(), on = today.plusYears(1))
        assertEquals(1, nextYear.size)
    }

    @Test
    fun catchUpsRepeatWeeklyUntilTheyAreDone() {
        val dueDay = plan(listOf(dueToday))
        assertEquals(listOf(ReminderPlanner.CatchUp(dueToday, today, 0)), dueDay)
        val shown = dueDay.map { it.key }.toSet()

        // Not again during the first week...
        (1..6).forEach { assertTrue(plan(listOf(dueToday), notified = shown, on = today.plusDays(it.toLong())).isEmpty()) }
        // ...then once a week while they still haven't been in touch.
        assertEquals(1, plan(listOf(dueToday), notified = shown, on = today.plusDays(7)).size)

        // A day the check didn't run is caught up on the next run.
        assertEquals(1, plan(listOf(dueToday), on = today.plusDays(2)).size)

        // Being in touch moves the next one out.
        val contacted = dueToday.copy(lastContactedAt = millis(today))
        assertTrue(plan(listOf(contacted), on = today.plusDays(3)).isEmpty())
        assertTrue(plan(listOf(dueToday), ReminderPrefs(catchUps = false)).isEmpty())
    }
}
