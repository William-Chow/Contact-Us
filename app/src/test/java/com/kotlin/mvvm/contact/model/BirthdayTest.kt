package com.kotlin.mvvm.contact.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BirthdayTest {

    private val today = LocalDate.of(2026, 11, 28)

    @Test
    fun readsTheFormsPhoneContactAppsWrite() {
        assertEquals(Birthday(3, 14, 1990), Birthday.parse("1990-03-14", today))
        assertEquals(Birthday(3, 14, 1990), Birthday.parse("1990-03-14T00:00:00.000Z", today))
        assertEquals(Birthday(3, 14, 1990), Birthday.parse("19900314", today))
        assertEquals(Birthday(3, 14, 1990), Birthday.parse("14.03.1990", today))
        assertEquals(Birthday(3, 14), Birthday.parse("--03-14", today))
        assertEquals(Birthday(3, 14), Birthday.parse("--0314", today))
    }

    @Test
    fun placeholderYearsMeanTheYearIsUnknown() {
        // Apple and Exchange write 1604; some apps write 0000.
        assertEquals(Birthday(3, 14), Birthday.parse("1604-03-14", today))
        assertEquals(Birthday(2, 29), Birthday.parse("0000-02-29", today))
        // A year in the future can't be a birth year.
        assertEquals(Birthday(3, 14), Birthday.parse("2099-03-14", today))
    }

    @Test
    fun refusesWhatItCannotReadSafely() {
        assertNull(Birthday.parse(null, today))
        assertNull(Birthday.parse("", today))
        assertNull(Birthday.parse("03/04/1990", today)) // March or April?
        assertNull(Birthday.parse("1990-02-30", today))
        assertNull(Birthday.parse("2001-02-29", today)) // not a leap year
        assertNull(Birthday.parse("tomorrow", today))
    }

    @Test
    fun storageRoundTrips() {
        listOf(Birthday(1, 2, 1980), Birthday(12, 31), Birthday(2, 29)).forEach {
            assertEquals(it, Birthday.parse(it.toStorage(), today))
        }
        assertEquals("--02-29", Birthday(2, 29).toStorage())
    }

    @Test
    fun nextOccurrenceCountsTodayAndRollsOverTheYear() {
        assertEquals(today, Birthday(11, 28).nextOccurrence(today))
        assertEquals(LocalDate.of(2026, 12, 1), Birthday(12, 1).nextOccurrence(today))
        assertEquals(LocalDate.of(2027, 11, 27), Birthday(11, 27).nextOccurrence(today))
    }

    @Test
    fun leapDayBirthdaysFallOnThe28thInOtherYears() {
        assertEquals(LocalDate.of(2027, 2, 28), Birthday(2, 29).nextOccurrence(today))
        assertEquals(LocalDate.of(2028, 2, 29), Birthday(2, 29).nextOccurrence(LocalDate.of(2028, 1, 1)))
    }

    @Test
    fun ageIsOnlyKnownWithTheYear() {
        assertEquals(37, Birthday(3, 14, 1990).ageAt(LocalDate.of(2027, 3, 14)))
        assertNull(Birthday(3, 14).ageAt(LocalDate.of(2027, 3, 14)))
    }
}
