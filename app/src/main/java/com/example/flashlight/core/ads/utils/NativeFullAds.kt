package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.content.Context
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.google.android.gms.ads.nativead.NativeAdView

object NativeFullAds {

    fun preload(activity: Activity, placement: AdPlacement) {
        if (placement.layout == NativeLayout.FULL) {
            NativeAdsUtils.preload(activity, placement)
        }
    }

    fun isReady(context: Context, placement: AdPlacement): Boolean =
        placement.layout == NativeLayout.FULL &&
                AdConfig.canRequest(context, placement) &&
                NativeAdsUtils.hasPreloaded(placement)

    fun bind(
        activity: AppCompatActivity,
        placement: AdPlacement,
        container: FrameLayout,
    ): Boolean {
        if (!isReady(activity, placement)) return false

        NativeAdsUtils.bind(activity, placement, container, NativeLayout.FULL)
        return container.findViewById<NativeAdView>(R.id.native_ad_view) != null
    }

    fun unbind(container: FrameLayout) {
        NativeAdsUtils.unbind(container)
    }
}