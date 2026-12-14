package com.kotlin.mvvm.contact.ads

import android.content.Context
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.config.RemoteSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one native ad in the Upcoming list. Kept for the process, so switching tabs doesn't load
 * another, and replaced once it is older than AdMob wants a loaded ad to be.
 */
object NativeAds {

    private val _ad = MutableStateFlow<NativeAd?>(null)
    val ad: StateFlow<NativeAd?> = _ad.asStateFlow()

    private var loadedAt = 0L
    private var loading = false

    /** Loads an ad if there is none yet or the one held has gone stale. Main thread. */
    fun ensureLoaded(context: Context) {
        if (!ConsentManager.state.value.canRequestAds || loading || !RemoteSettings.current.nativeEnabled) return
        val now = System.currentTimeMillis()
        if (_ad.value != null && AdRules.isFresh(now, loadedAt)) return
        loading = true
        val loader = AdLoader.Builder(context.applicationContext, context.getString(R.string.admob_native_ad_unit_id))
            .forNativeAd { fresh ->
                val old = _ad.value
                _ad.value = fresh
                loadedAt = System.currentTimeMillis()
                loading = false
                old?.destroy()
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading = false
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    // Away from the call-to-action button, which sits bottom right.
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build()
            )
            .build()
        loader.loadAd(AdRequest.Builder().build())
    }
}
