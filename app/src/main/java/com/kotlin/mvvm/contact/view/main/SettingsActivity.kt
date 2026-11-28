package com.kotlin.mvvm.contact.view.main

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kotlin.mvvm.contact.reminders.ReminderNotifier
import com.kotlin.mvvm.contact.reminders.ReminderScheduler
import com.kotlin.mvvm.contact.reminders.ReminderSettings
import com.kotlin.mvvm.contact.view.compose.ContactUsTheme
import com.kotlin.mvvm.contact.view.compose.SettingsScreen

/** Reminder time, which reminders to send, and how long temporary contacts last. */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = ReminderSettings.get(this)
        val notifier = ReminderNotifier(this)

        setContent {
            ContactUsTheme {
                val prefs by settings.state.collectAsState()
                var allowed by remember { mutableStateOf(notifier.canPost()) }
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = notifier.canPost() }
                val permission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { allowed = notifier.canPost() }

                SettingsScreen(
                    prefs = prefs,
                    notificationsAllowed = allowed,
                    onBackClick = { finish() },
                    onEnableNotifications = {
                        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED &&
                            (!settings.askedForNotifications ||
                                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                        if (canAsk) {
                            settings.askedForNotifications = true
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            try {
                                startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                )
                            } catch (e: ActivityNotFoundException) {
                                // No settings screen to send them to; the row stays as it is.
                            }
                        }
                    },
                    onTimeChange = { hour, minute ->
                        settings.update { it.copy(hour = hour, minute = minute) }
                        ReminderScheduler.schedule(this, rescheduled = true)
                    },
                    onChange = { change -> settings.update(change) }
                )
            }
        }
    }
}
