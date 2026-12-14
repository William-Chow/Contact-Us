package com.kotlin.mvvm.contact.view.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.kotlin.mvvm.contact.R
import com.kotlin.mvvm.contact.ads.ConsentManager
import com.kotlin.mvvm.contact.config.RemoteSettings

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val adUnitId = stringResource(R.string.admob_banner_ad_unit_id)
    val consent by ConsentManager.state.collectAsState()
    val remote by RemoteSettings.values.collectAsState()

    // Nothing may be requested until UMP says consent allows it. Observed rather than read once,
    // so a banner composed before consent settled (e.g. the splash was skipped) appears once it has.
    if (!consent.canRequestAds) return
    // Remote Config can take the banner away without a release; the strip goes with it.
    if (!remote.bannerEnabled) return

    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            this.adUnitId = adUnitId
            loadAd(AdRequest.Builder().build())
        }
    }

    // Release the native AdView when the composable leaves composition.
    DisposableEffect(Unit) {
        onDispose { adView.destroy() }
    }

    // Both callers dock the banner at the bottom: under scrolling rows and the FAB, and on Home
    // directly on top of the navigation bar. Flush against those, taps meant for the app landed on
    // the ad (the banner ran a 5% CTR, the old app-open ad 34%; about 1% is normal), and AdMob
    // treats accidental clicks as invalid traffic. The divider marks where the ad starts, and the
    // padding keeps a strip that belongs to neither on both sides. Since the AdMob suspension of
    // 2026-12-13 (invalid traffic) the strip is at least 16dp on both sides and tinted, so the
    // ad never reads as part of the list above or the navigation bar below.
    Column(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 16.dp),
            factory = { adView }
        )
    }
}
