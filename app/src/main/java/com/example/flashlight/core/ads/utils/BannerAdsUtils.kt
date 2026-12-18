package com.example.flashlight.core.ads.utils

import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ads.admob.BannerCollapsibleGravity
import com.ads.admob.BannerInlineStyle
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.banner.BannerAdConfig
import com.ads.admob.helper.banner.BannerAdHelper
import com.ads.admob.helper.banner.params.BannerAdParam
import com.ads.admob.listener.BannerAdCallBack
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AppOpenResume
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

object BannerAdsUtils {
    fun load(
        activity: ComponentActivity,
        placement: AdPlacement,
        container: FrameLayout,
    ) {
        container.isVisible = false
        if (!AdsInitializer.isReady || !AdConfig.canRequest(activity, placement)) return

        val content = container.findViewById<FrameLayout>(R.id.bannerContent) ?: return
        val config = BannerAdConfig(
            idAds = placement.unitId,
            canShowAds = true,
            canReloadAds = false,
            bannerInlineStyle = BannerInlineStyle.LARGE_STYLE,
            useInlineAdaptive = false,
            adPlacement = placement.key,
        ).apply {
            collapsibleGravity = BannerCollapsibleGravity.BOTTOM
        }

        val helper = BannerAdHelper(activity, activity, config)
        if (!helper.canRequestAds()) return

        var banner: AdView? = null
        helper.setBannerContentView(content)
        helper.registerAdListener(object : BannerAdCallBack {
            override fun onAdLoaded(data: ContentAd) {
                val loaded = (data as? ContentAd.AdmobAd.ApBannerAd)?.adView ?: return
                if (activity.isFinishing || activity.isDestroyed) {
                    loaded.destroy()
                    return
                }
                banner = loaded
            }

            override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                container.isVisible = false
            }

            override fun onAdFailedToShow(adError: AdError) {
                container.isVisible = false
            }

            override fun onAdClicked() = AppOpenResume.skipNext()
            override fun onAdImpression() = Unit
        })

        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                helper.cancel()
                banner?.destroy()
                banner = null
            }
        })

        container.isVisible = true
        helper.requestAds(BannerAdParam.Request)
    }
}