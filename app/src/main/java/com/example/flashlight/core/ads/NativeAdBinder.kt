package com.example.flashlight.core.ads

import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import com.example.flashlight.R
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

object NativeAdBinder {
    fun bind(ad: NativeAd, adView: NativeAdView) {
        val headline = adView.findViewById<TextView>(R.id.ad_headline)
        val body = adView.findViewById<TextView?>(R.id.ad_body)
        val media = adView.findViewById<MediaView?>(R.id.ad_media)
        val icon = adView.findViewById<ImageView?>(R.id.ad_icon)
        val cta = adView.findViewById<Button?>(R.id.ad_call_to_action)

        adView.headlineView = headline
        adView.bodyView = body
        adView.mediaView = media
        adView.iconView = icon
        adView.callToActionView = cta

        headline.text = ad.headline
        body?.apply {
            text = ad.body
            visibility = if (ad.body == null) View.GONE else View.VISIBLE
        }
        media?.mediaContent = ad.mediaContent
        icon?.apply {
            setImageDrawable(ad.icon?.drawable)
            visibility = if (ad.icon == null) View.GONE else View.VISIBLE
        }
        cta?.apply {
            text = ad.callToAction
            visibility = if (ad.callToAction == null) View.GONE else View.VISIBLE
        }

        adView.formatNativeCallToAction()
        adView.setNativeAd(ad)
    }
}

internal fun NativeAdView.formatNativeCallToAction() {
    val button = callToActionView as? TextView ?: return
    button.setAllCaps(false)
    val label = button.text.toString()
    if (label == "INSTALL") {
        button.text = label.lowercase().replaceFirstChar(Char::uppercaseChar)
    }
}