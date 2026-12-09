package com.kotlin.mvvm.contact.view.base

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.kotlin.mvvm.contact.ads.ConsentManager
import com.kotlin.mvvm.contact.data.ContactDatabase
import com.kotlin.mvvm.contact.reminders.ReminderNotifier
import com.kotlin.mvvm.contact.reminders.ReminderScheduler
import com.kotlin.mvvm.contact.widget.NextBirthdaysWidget
import com.kotlin.mvvm.contact.widget.UpcomingWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class MyApplication : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        // Returning users whose consent is already on file get the Ads SDK started right away;
        // for everyone else this is a no-op until consent has been gathered.
        ConsentManager.initializeAdsIfAllowed(this)

        ReminderNotifier(this).createChannels()
        // Keeps an existing schedule; only the settings screen replaces it when the time changes.
        ReminderScheduler.schedule(this)

        registerActivityLifecycleCallbacks(AppStart)

        // Any change to the contacts (an edit, an import, a reminder marked done from a
        // notification) redraws the home screen widgets.
        scope.launch {
            ContactDatabase.get(this@MyApplication).contactDao().observeAll()
                .drop(1)
                .debounce(500)
                .collect {
                    UpcomingWidget.refresh(this@MyApplication)
                    NextBirthdaysWidget.refresh(this@MyApplication)
                }
        }
    }
}

/**
 * Whether any screen has opened since the process started. The process may already be running
 * for the daily reminder job, so "no screen yet" is what makes a launch a cold start for the user.
 */
object AppStart : Application.ActivityLifecycleCallbacks {

    @Volatile
    var anyActivityCreated = false
        private set

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        anyActivityCreated = true
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
