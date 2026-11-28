package com.kotlin.mvvm.contact.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.widget.UpcomingWidget
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Runs once a day at the user's reminder time: deletes temporary contacts whose time is up, posts
 * today's birthday and keep-in-touch reminders, and refreshes the home screen widget.
 */
class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val repository = ContactRepository(context)
        repository.deleteExpired()

        val settings = ReminderSettings.get(context)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val planned = ReminderPlanner.plan(
            contacts = repository.getAll(),
            today = today,
            zone = zone,
            prefs = settings.current,
            alreadyNotified = settings.notifiedKeys()
        )
        val posted = ReminderNotifier(context).post(planned)
        settings.rememberNotified(posted.map { it.key }, today.toEpochDay())

        UpcomingWidget.refresh(context)
        return Result.success()
    }
}

object ReminderScheduler {

    private const val WORK_NAME = "daily-reminders"

    /**
     * Schedules the daily check for the reminder time. [rescheduled] is true after the user
     * changes the time, which replaces the existing schedule; otherwise an existing one is kept.
     */
    fun schedule(context: Context, rescheduled: Boolean = false) {
        val prefs = ReminderSettings.get(context).current
        val now = ZonedDateTime.now()
        var next = now.withHour(prefs.hour).withMinute(prefs.minute).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            if (rescheduled) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
