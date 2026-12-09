package com.kotlin.mvvm.contact.view.compose

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.kotlin.mvvm.contact.R
import kotlin.math.roundToInt

/**
 * The native ad in the Upcoming list, in its own outlined card with an "Ad" badge, so it can't be
 * taken for one of the user's people. Only the ad's own text, icon and button respond to taps;
 * the card's empty space doesn't (AdMob's native policy, and fewer accidental clicks).
 */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val palette = NativeAdPalette(
        surface = colors.surface.toArgb(),
        outline = colors.outlineVariant.toArgb(),
        onSurface = colors.onSurface.toArgb(),
        onSurfaceVariant = colors.onSurfaceVariant.toArgb(),
        badge = colors.tertiary.toArgb(),
        onBadge = colors.surface.toArgb(),
        button = colors.primaryContainer.toArgb(),
        onButton = colors.onPrimaryContainer.toArgb()
    )
    val badgeText = stringResource(R.string.ad_badge)
    // A new view when the theme flips between light and dark; otherwise the same one is rebound.
    key(palette) {
        AndroidView(
            modifier = modifier
                .padding(start = 12.dp, end = 12.dp, top = 20.dp)
                .fillMaxWidth(),
            factory = { context -> UpcomingNativeAd(context, palette, badgeText).view },
            update = { view -> (view.tag as UpcomingNativeAd).bind(ad) }
        )
    }
}

private data class NativeAdPalette(
    val surface: Int,
    val outline: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val badge: Int,
    val onBadge: Int,
    val button: Int,
    val onButton: Int
)

/** Builds the ad's views inside a [NativeAdView] (a final class) and binds ads to them. */
private class UpcomingNativeAd(
    context: Context,
    palette: NativeAdPalette,
    badgeText: String
) {
    val view = NativeAdView(context)

    private val density = context.resources.displayMetrics.density
    private fun px(dp: Int) = (dp * density).roundToInt()

    private val headline = TextView(context).apply {
        setTextColor(palette.onSurface)
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val body = TextView(context).apply {
        setTextColor(palette.onSurfaceVariant)
        textSize = 13f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val icon = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        background = GradientDrawable().apply { cornerRadius = px(8).toFloat() }
    }
    private val callToAction = TextView(context).apply {
        setTextColor(palette.onButton)
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        gravity = Gravity.CENTER
        minHeight = px(40)
        setPadding(px(16), px(8), px(16), px(8))
        background = GradientDrawable().apply {
            setColor(palette.button)
            cornerRadius = px(20).toFloat()
        }
    }
    private var bound: NativeAd? = null

    init {
        view.tag = this
        view.background = GradientDrawable().apply {
            setColor(palette.surface)
            cornerRadius = px(12).toFloat()
            setStroke(px(1), palette.outline)
        }
        val badge = TextView(context).apply {
            text = badgeText
            setTextColor(palette.onBadge)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(px(6), px(1), px(6), px(1))
            background = GradientDrawable().apply {
                setColor(palette.badge)
                cornerRadius = px(4).toFloat()
            }
        }
        val top = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // Room on the right for the AdChoices icon the SDK places in that corner.
            setPadding(0, 0, px(22), 0)
            addView(badge)
            addView(headline, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = px(8)
            })
        }
        val bottom = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(icon, LinearLayout.LayoutParams(px(40), px(40)).apply { marginEnd = px(10) })
            addView(body, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(callToAction, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = px(10) })
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(14), px(10), px(12), px(12))
            addView(top)
            addView(bottom, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = px(8) })
        }
        view.addView(
            column,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )

        view.headlineView = headline
        view.bodyView = body
        view.iconView = icon
        view.callToActionView = callToAction
    }

    fun bind(ad: NativeAd) {
        if (bound === ad) return
        bound = ad
        headline.text = ad.headline
        body.text = ad.body
        body.visibility = if (ad.body.isNullOrBlank()) View.INVISIBLE else View.VISIBLE
        val drawable = ad.icon?.drawable
        icon.setImageDrawable(drawable)
        icon.visibility = if (drawable == null) View.GONE else View.VISIBLE
        callToAction.text = ad.callToAction
        callToAction.visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
        view.setNativeAd(ad)
    }
}
