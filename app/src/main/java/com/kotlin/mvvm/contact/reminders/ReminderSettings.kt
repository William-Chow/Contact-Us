package com.kotlin.mvvm.contact.reminders

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The user's reminder choices, kept in the app's own preferences on the phone. */
data class ReminderPrefs(
    val hour: Int = 9,
    val minute: Int = 0,
    val birthdays: Boolean = true,
    val dayBefore: Boolean = false,
    val catchUps: Boolean = true,
    /** How long a contact saved from Chat without saving lasts before it is deleted. */
    val temporaryDays: Int = 30
)

class ReminderSettings private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<ReminderPrefs> = _state.asStateFlow()

    val current: ReminderPrefs get() = _state.value

    fun update(change: (ReminderPrefs) -> ReminderPrefs) {
        val next = change(_state.value)
        prefs.edit {
            putInt(KEY_HOUR, next.hour)
            putInt(KEY_MINUTE, next.minute)
            putBoolean(KEY_BIRTHDAYS, next.birthdays)
            putBoolean(KEY_DAY_BEFORE, next.dayBefore)
            putBoolean(KEY_CATCH_UPS, next.catchUps)
            putInt(KEY_TEMPORARY_DAYS, next.temporaryDays)
        }
        _state.value = next
    }

    /**
     * Reminders already shown, as "key|epochDay" entries, so a reminder is never repeated even if
     * the daily check runs twice in a day.
     */
    fun notifiedKeys(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().mapTo(HashSet()) { it.substringBefore('|') }

    /** Remembers [keys] as shown on [epochDay], forgetting entries older than [KEEP_DAYS]. */
    fun rememberNotified(keys: Collection<String>, epochDay: Long) {
        val kept = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().filter { entry ->
            val day = entry.substringAfter('|', "").toLongOrNull() ?: return@filter false
            epochDay - day <= KEEP_DAYS
        }
        prefs.edit { putStringSet(KEY_NOTIFIED, (kept + keys.map { "$it|$epochDay" }).toSet()) }
    }

    /** Whether the user has already been asked to allow notifications from inside the app. */
    var askedForNotifications: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit { putBoolean(KEY_ASKED_NOTIFICATIONS, value) }

    private fun read() = ReminderPrefs(
        hour = prefs.getInt(KEY_HOUR, 9),
        minute = prefs.getInt(KEY_MINUTE, 0),
        birthdays = prefs.getBoolean(KEY_BIRTHDAYS, true),
        dayBefore = prefs.getBoolean(KEY_DAY_BEFORE, false),
        catchUps = prefs.getBoolean(KEY_CATCH_UPS, true),
        temporaryDays = prefs.getInt(KEY_TEMPORARY_DAYS, 30)
    )

    companion object {
        // Longer than any key can stay relevant: birthdays repeat yearly but their keys carry the date.
        private const val KEEP_DAYS = 400L

        private const val KEY_HOUR = "hour"
        private const val KEY_MINUTE = "minute"
        private const val KEY_BIRTHDAYS = "birthdays"
        private const val KEY_DAY_BEFORE = "day_before"
        private const val KEY_CATCH_UPS = "catch_ups"
        private const val KEY_TEMPORARY_DAYS = "temporary_days"
        private const val KEY_NOTIFIED = "notified"
        private const val KEY_ASKED_NOTIFICATIONS = "asked_notifications"

        val TEMPORARY_DAY_CHOICES = listOf(7, 30, 90)

        @Volatile
        private var instance: ReminderSettings? = null

        fun get(context: Context): ReminderSettings =
            instance ?: synchronized(this) {
                instance ?: ReminderSettings(context).also { instance = it }
            }
    }
}
