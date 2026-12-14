package com.kotlin.mvvm.contact.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.model.ContactNames
import com.kotlin.mvvm.contact.reach.Channel
import com.kotlin.mvvm.contact.reach.ReachOut
import com.kotlin.mvvm.contact.reach.ReachOutActivity
import com.kotlin.mvvm.contact.view.main.PersonActivity

/** Posts the reminders [ReminderPlanner] picked, one notification per person. */
class ReminderNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun canPost(): Boolean =
        manager.areNotificationsEnabled() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        system.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_BIRTHDAYS,
                    context.getString(R.string.channel_birthdays),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = context.getString(R.string.channel_birthdays_description) },
                NotificationChannel(
                    CHANNEL_CATCH_UPS,
                    context.getString(R.string.channel_catch_ups),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = context.getString(R.string.channel_catch_ups_description) }
            )
        )
    }

    /** Posts [planned] and returns the ones that went out. Nothing is posted without permission. */
    @Suppress("MissingPermission") // canPost() checks it.
    fun post(planned: List<ReminderPlanner.Planned>): List<ReminderPlanner.Planned> {
        if (planned.isEmpty() || !canPost()) return emptyList()
        createChannels()
        planned.forEach { item -> manager.notify(notificationId(item), build(item)) }
        if (planned.size > 1) {
            manager.notify(
                SUMMARY_ID,
                NotificationCompat.Builder(context, CHANNEL_BIRTHDAYS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.app_name))
                    .setGroup(GROUP)
                    .setGroupSummary(true)
                    .setAutoCancel(true)
                    .build()
            )
        }
        return planned
    }

    private fun build(item: ReminderPlanner.Planned): android.app.Notification {
        val contact = item.contact
        val name = ContactNames.displayName(contact.firstName, contact.lastName)
        val id = notificationId(item)
        val (channel, title, text) = when (item) {
            is ReminderPlanner.BirthdayToday -> Triple(
                CHANNEL_BIRTHDAYS,
                if (item.turning != null) context.getString(R.string.notify_birthday_today_age, name, item.turning)
                else context.getString(R.string.notify_birthday_today, name),
                context.getString(R.string.notify_birthday_today_text)
            )
            is ReminderPlanner.BirthdayTomorrow -> Triple(
                CHANNEL_BIRTHDAYS,
                if (item.turning != null) context.getString(R.string.notify_birthday_tomorrow_age, name, item.turning)
                else context.getString(R.string.notify_birthday_tomorrow, name),
                context.getString(R.string.notify_birthday_tomorrow_text)
            )
            is ReminderPlanner.CatchUp -> Triple(
                CHANNEL_CATCH_UPS,
                context.getString(R.string.notify_catch_up, name),
                if (item.daysOverdue == 0) context.getString(R.string.notify_catch_up_text_due)
                else context.resources.getQuantityString(
                    R.plurals.notify_catch_up_text_overdue, item.daysOverdue, item.daysOverdue
                )
            )
        }

        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setGroup(GROUP)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        val isBirthdayToday = item is ReminderPlanner.BirthdayToday
        builder.setContentIntent(
            PendingIntent.getActivity(
                context,
                id,
                // On the day, tapping the reminder opens the person with a wish ready to send.
                ReminderTap.mark(PersonActivity.intent(context, contact.id, openWish = isBirthdayToday), item),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        if (isBirthdayToday) {
            // Sends the ready-made wish without opening the app: WhatsApp, SMS or the share sheet.
            builder.addAction(
                0,
                context.getString(R.string.wish_send),
                PendingIntent.getActivity(
                    context,
                    id,
                    ReminderTap.mark(ReachOutActivity.wishIntent(context, contact.id, id), item),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        // On the day the wish button already covers WhatsApp, so only Call is added next to it.
        val ways = if (isBirthdayToday) listOf(Channel.CALL to R.string.action_call)
        else listOf(Channel.WHATSAPP to R.string.action_whatsapp, Channel.CALL to R.string.action_call)
        ways
            .filter { (way, _) -> ReachOut.isAvailable(contact, way) }
            .forEach { (way, label) ->
                builder.addAction(
                    0,
                    context.getString(label),
                    PendingIntent.getActivity(
                        context,
                        id,
                        ReminderTap.mark(ReachOutActivity.intent(context, contact.id, way, id), item),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
        if (item is ReminderPlanner.CatchUp) {
            builder.addAction(
                0,
                context.getString(R.string.action_mark_contacted_short),
                MarkContactedReceiver.pendingIntent(context, contact.id, id)
            )
        }
        return builder.build()
    }

    companion object {
        const val CHANNEL_BIRTHDAYS = "birthdays"
        const val CHANNEL_CATCH_UPS = "catch_ups"
        private const val GROUP = "reminders"
        private const val SUMMARY_ID = 1

        /** Stable per person and kind, so tomorrow's reminder replaces today's instead of piling up. */
        fun notificationId(item: ReminderPlanner.Planned): Int {
            val kind = when (item) {
                is ReminderPlanner.BirthdayToday, is ReminderPlanner.BirthdayTomorrow -> "bday"
                is ReminderPlanner.CatchUp -> "catch"
            }
            return ("$kind:${item.contact.id}").hashCode().let { if (it == SUMMARY_ID || it == 0) 2 else it }
        }
    }
}
