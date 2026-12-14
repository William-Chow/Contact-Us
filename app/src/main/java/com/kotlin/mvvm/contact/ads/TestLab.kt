package com.kotlin.mvvm.contact.ads

import android.content.Context
import android.provider.Settings

/**
 * Google's robot test devices: Firebase Test Lab, and the Play Console pre-launch report, which runs
 * on Test Lab. A robot taps everything on the screen, ads included, and taps on live ads count as
 * invalid traffic against the AdMob account (suspended 2026-12-13 for exactly that kind of
 * traffic). On these devices the Ads SDK is never started and no ad is requested: see
 * [ConsentManager], which every ad format goes through.
 *
 * Test Lab marks its devices with the `firebase.test.lab` system setting; this is the check Firebase
 * documents. On an emulator it can be faked with
 * `adb shell settings put system firebase.test.lab true` (undo: `settings delete system firebase.test.lab`).
 * Same as Dash101-Ads' TestLab.kt.
 */
object TestLab {

    fun isRunning(context: Context): Boolean =
        runCatching {
            Settings.System.getString(context.contentResolver, "firebase.test.lab") == "true"
        }.getOrDefault(false)
}
