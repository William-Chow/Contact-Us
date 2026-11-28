package com.kotlin.mvvm.contact.model

import java.time.DateTimeException
import java.time.LocalDate
import java.time.MonthDay
import java.time.Year
import java.util.Locale

/**
 * A birthday, with or without the year: many phone contacts only store the day, and people often
 * know a friend's birthday but not their age.
 */
data class Birthday(val month: Int, val day: Int, val year: Int? = null) {

    init {
        // MonthDay accepts 29 February; a known year must also have it.
        MonthDay.of(month, day)
        if (year != null) LocalDate.of(year, month, day)
    }

    /** This birthday in [year]. 29 February falls on the 28th in other years. */
    fun occurrenceIn(year: Int): LocalDate =
        if (month == 2 && day == 29 && !Year.isLeap(year.toLong())) LocalDate.of(year, 2, 28)
        else LocalDate.of(year, month, day)

    /** The next birthday on or after [today]; today itself counts. */
    fun nextOccurrence(today: LocalDate): LocalDate {
        val thisYear = occurrenceIn(today.year)
        return if (thisYear.isBefore(today)) occurrenceIn(today.year + 1) else thisYear
    }

    /** The age turned on the birthday that falls on [occurrence], or null without a year. */
    fun ageAt(occurrence: LocalDate): Int? =
        year?.let { occurrence.year - it }?.takeIf { it > 0 }

    /**
     * Stored and backed up as text: 1990-03-14, or --03-14 without a year. The yearless form is the
     * vCard one that Android's own contacts use too.
     */
    fun toStorage(): String =
        if (year != null) String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day)
        else String.format(Locale.ROOT, "--%02d-%02d", month, day)

    companion object {

        // Years phone contact apps write when the year is unknown (Apple and Exchange use 1604).
        private const val OLDEST_REAL_YEAR = 1900

        private val ISO = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})(?:[T ].*)?$""")
        private val NO_YEAR = Regex("""^--(\d{1,2})-?(\d{1,2})$""")
        private val COMPACT = Regex("""^(\d{4})(\d{2})(\d{2})$""")
        private val DOTTED = Regex("""^(\d{1,2})\.(\d{1,2})\.(\d{4})$""")

        /**
         * Reads what [toStorage] writes, plus the forms phone contact apps store birthdays in.
         * Anything else, including dates that don't exist, gives null rather than a guess:
         * 03/04/1990 could be either March or April, so slashed dates are not read at all.
         */
        fun parse(text: String?, today: LocalDate = LocalDate.now()): Birthday? {
            val value = text?.trim().orEmpty()
            if (value.isEmpty()) return null
            val (year, month, day) = ISO.matchEntire(value)?.destructured?.let { (y, m, d) -> Triple(y, m, d) }
                ?: COMPACT.matchEntire(value)?.destructured?.let { (y, m, d) -> Triple(y, m, d) }
                ?: DOTTED.matchEntire(value)?.destructured?.let { (d, m, y) -> Triple(y, m, d) }
                ?: NO_YEAR.matchEntire(value)?.destructured?.let { (m, d) -> Triple("", m, d) }
                ?: return null
            // A placeholder year is dropped before the date is checked, so a yearless 29 February
            // written as 0000-02-29 still counts.
            val knownYear = year.toIntOrNull()?.takeIf { it >= OLDEST_REAL_YEAR && it <= today.year }
            return of(month.toInt(), day.toInt(), knownYear)
        }

        /** Null instead of an exception when the date doesn't exist. */
        fun of(month: Int, day: Int, year: Int?): Birthday? =
            try {
                Birthday(month, day, year)
            } catch (e: DateTimeException) {
                null
            }
    }
}
