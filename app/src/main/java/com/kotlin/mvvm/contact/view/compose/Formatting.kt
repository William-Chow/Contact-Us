package com.kotlin.mvvm.contact.view.compose

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.KeepInTouch
import com.kotlin.mvvm.contact.model.Reminders
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
@ReadOnlyComposable
private fun currentLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

/** "14 March 1990", or "14 March" without a year, in the phone's language and date order. */
@Composable
@ReadOnlyComposable
fun birthdayText(birthday: Birthday): String {
    val locale = currentLocale()
    val skeleton = if (birthday.year != null) "yMMMMd" else "MMMMd"
    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
    return DateTimeFormatter.ofPattern(pattern, locale).format(birthday.occurrenceIn(birthday.year ?: 2000))
}

/** "Mar 14" for a date in the coming weeks. */
@Composable
@ReadOnlyComposable
fun shortDateText(date: LocalDate): String {
    val locale = currentLocale()
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale).format(date)
}

/** Today / Tomorrow / In 5 days. */
@Composable
@ReadOnlyComposable
fun whenText(daysAway: Int): String = when (daysAway) {
    0 -> stringResource(R.string.today)
    1 -> stringResource(R.string.tomorrow)
    else -> pluralStringResource(R.plurals.in_days, daysAway, daysAway)
}

/** "Today · turns 30" or "Mar 14 · in 12 days". */
@Composable
@ReadOnlyComposable
fun birthdaySubtitle(item: Reminders.BirthdayItem): String {
    val whenPart = if (item.daysAway <= 1) whenText(item.daysAway)
    else stringResource(R.string.date_and_when, shortDateText(item.date), whenText(item.daysAway))
    return if (item.turning != null) stringResource(R.string.birthday_when_turning, whenPart, item.turning)
    else whenPart
}

/** "Due today", "3 days overdue" or "In 4 days". */
@Composable
@ReadOnlyComposable
fun catchUpSubtitle(daysAway: Int): String = when {
    daysAway < 0 -> pluralStringResource(R.plurals.catch_up_overdue, -daysAway, -daysAway)
    daysAway == 0 -> stringResource(R.string.catch_up_due_today)
    else -> pluralStringResource(R.plurals.catch_up_in_days, daysAway, daysAway)
}

/** "Every 2 weeks", or "Every 10 days" for an interval that isn't one of the presets. */
@Composable
@ReadOnlyComposable
fun keepInTouchText(days: Int): String =
    KeepInTouch.ofDays(days)?.let { stringResource(it.label) }
        ?: pluralStringResource(R.plurals.keep_in_touch_every_days, days, days)

/** "Today", "Yesterday", "12 days ago" or "Not yet". */
@Composable
@ReadOnlyComposable
fun lastContactedText(lastContactedAt: Long?, today: LocalDate, zone: java.time.ZoneId): String {
    if (lastContactedAt == null) return stringResource(R.string.last_contacted_never)
    val days = Reminders.daysBetween(Reminders.toDate(lastContactedAt, zone), today)
    return when {
        days <= 0 -> stringResource(R.string.today)
        days == 1 -> stringResource(R.string.yesterday)
        else -> pluralStringResource(R.plurals.days_ago, days, days)
    }
}

/** "Deleted in 12 days" for a temporary contact. */
@Composable
@ReadOnlyComposable
fun expiresText(expiresAt: Long, today: LocalDate, zone: java.time.ZoneId): String {
    val days = Reminders.daysBetween(today, Reminders.toDate(expiresAt, zone)).coerceAtLeast(0)
    return if (days == 0) stringResource(R.string.temporary_deleted_today)
    else pluralStringResource(R.plurals.temporary_deleted_in_days, days, days)
}
