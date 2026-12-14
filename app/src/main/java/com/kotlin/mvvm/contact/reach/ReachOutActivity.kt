package com.kotlin.mvvm.contact.reach

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.data.ContactRepository
import com.kotlin.mvvm.contact.model.Contact
import com.kotlin.mvvm.contact.model.Wishes
import com.kotlin.mvvm.contact.reminders.ReminderTap
import kotlinx.coroutines.launch

/**
 * The Call, WhatsApp and Send wishes buttons on notifications and the widget. Android 12+ only lets a
 * notification action open an activity directly, so this invisible one records the contact, hands
 * over to the dialler or WhatsApp and closes.
 */
class ReachOutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val contactId = intent.getStringExtra(EXTRA_CONTACT_ID)
        val isWish = intent.getBooleanExtra(EXTRA_WISH, false)
        val channel = intent.getStringExtra(EXTRA_CHANNEL)?.let { name ->
            Channel.entries.firstOrNull { it.name == name }
        }
        intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0).takeIf { it != 0 }?.let {
            NotificationManagerCompat.from(this).cancel(it)
        }
        if (contactId == null || (channel == null && !isWish)) {
            finish()
            return
        }
        if (savedInstanceState == null) {
            ReminderTap.logIfFromReminder(this, intent, if (isWish) "wish" else channel!!.name.lowercase())
        }
        val repository = ContactRepository(this)
        lifecycleScope.launch {
            val contact = repository.getContact(contactId)
            val target = contact?.let {
                if (isWish) wishFor(it) else ReachOut.intent(this@ReachOutActivity, it, channel!!)
            }
            if (target == null) {
                // The person has a number, but WhatsApp needs it with a country code.
                if (contact != null && channel == Channel.WHATSAPP && ReachOut.isAvailable(contact, channel)) {
                    Toast.makeText(this@ReachOutActivity, R.string.whatsapp_needs_country_code, Toast.LENGTH_LONG).show()
                }
            } else {
                try {
                    startActivity(target)
                    // Written before finishing, so it isn't cancelled with this activity.
                    repository.markContacted(contactId)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(this@ReachOutActivity, R.string.no_app_for_action, Toast.LENGTH_SHORT).show()
                }
            }
            finish()
        }
    }

    /** The ready-made wish the dialog would offer first, sent the best way available. */
    private fun wishFor(contact: Contact): Intent {
        val message = getString(Wishes.templates[Wishes.firstIndex(contact)], Wishes.greetingName(contact))
        return ReachOut.bestWish(this, contact, message, getString(R.string.wish_share_title))
    }

    companion object {
        private const val EXTRA_CONTACT_ID = "contact_id"
        private const val EXTRA_CHANNEL = "channel"
        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_WISH = "wish"

        /** The birthday notification's Send wishes button. */
        fun wishIntent(context: Context, contactId: String, notificationId: Int): Intent =
            Intent(context, ReachOutActivity::class.java)
                .putExtra(EXTRA_CONTACT_ID, contactId)
                .putExtra(EXTRA_WISH, true)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                .setAction("wish:$contactId")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun intent(context: Context, contactId: String, channel: Channel, notificationId: Int = 0): Intent =
            Intent(context, ReachOutActivity::class.java)
                .putExtra(EXTRA_CONTACT_ID, contactId)
                .putExtra(EXTRA_CHANNEL, channel.name)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                // Each contact and channel gets its own PendingIntent instead of overwriting another.
                .setAction("reach:$contactId:${channel.name}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
