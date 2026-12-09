package com.kotlin.mvvm.contact.ads

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.TimeUnit

/**
 * qa build only. Puts the ad pacing in a known state so day-2 behaviour can be tried on an
 * emulator without waiting: installed [EXTRA_DAYS] days ago (default 2), no full-screen or
 * app-open ad shown yet, premium card designs locked.
 *
 * adb shell am broadcast -n com.kotlin.mvvm.contact/.ads.AdTestReceiver --ei days 2
 */
class AdTestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val days = intent.getIntExtra(EXTRA_DAYS, 2)
        val prefs = AdPrefs.get(context)
        prefs.installedAt = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.toLong())
        prefs.lastFullScreenAt = 0L
        prefs.lastAppOpenAt = 0L
        prefs.setPremiumUntil(0L)
        Log.i(TAG, "installedAt = $days days ago, pacing reset, premium locked")
    }

    private companion object {
        const val EXTRA_DAYS = "days"
        const val TAG = "AdTestReceiver"
    }
}
