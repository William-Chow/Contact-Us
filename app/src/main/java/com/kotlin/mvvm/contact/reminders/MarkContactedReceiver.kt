package com.kotlin.mvvm.contact.reminders

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.kotlin.mvvm.contact.data.ContactRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The "Done" button on a keep-in-touch notification: records the contact and clears the notification. */
class MarkContactedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val contactId = intent.getStringExtra(EXTRA_CONTACT_ID) ?: return
        NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0))
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ContactRepository(context).markContacted(contactId)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val EXTRA_CONTACT_ID = "contact_id"
        private const val EXTRA_NOTIFICATION_ID = "notification_id"

        fun pendingIntent(context: Context, contactId: String, notificationId: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                notificationId,
                Intent(context, MarkContactedReceiver::class.java)
                    .setAction("done:$contactId")
                    .putExtra(EXTRA_CONTACT_ID, contactId)
                    .putExtra(EXTRA_NOTIFICATION_ID, notificationId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
