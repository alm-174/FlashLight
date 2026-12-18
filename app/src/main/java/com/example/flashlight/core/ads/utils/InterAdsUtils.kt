package com.example.flashlight.core.ads

import android.app.Activity
import android.util.Log
import androidx.lifecycle.LifecycleOwner
import com.ads.admob.admob.AdmobFactory
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.interstitial.InterstitialAdConfig
import com.ads.admob.helper.interstitial.InterstitialAdsHelper
import com.ads.admob.listener.InterstitialAdRequestCallBack
import com.ads.admob.listener.InterstitialAdShowCallBack
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError


object InterAdsUtils {

    private const val TAG = "Ads"

    fun load(
        activity: Activity,
        placement: AdPlacement,
        isLoadAndShow: Boolean = false,
        onAdLoaded: (() -> Unit)? = null,
        onAdLoadFail: (() -> Unit)? = null,
    ) {
        InterstitialAdsHelper.getInstance(placement.key).setInterstitialAdConfig(
            InterstitialAdConfig(
                idAdsPriority = placement.priorityId,
                idAds = placement.unitId,
                canShowAds = AdConfig.isPlacementEnabled(placement),
                canReloadAds = false,
                adPlacement = placement.key,
                reloadIfFirstFail = true,
            )
        )
        request(activity, placement, isLoadAndShow, onAdLoaded, onAdLoadFail)
    }

    fun show(
        activity: Activity,
        lifecycleOwner: LifecycleOwner,
        placement: AdPlacement,
        onShow: (() -> Unit)? = null,
        action: () -> Unit,
    ) {
        InterstitialAdsHelper.getInstance(placement.key)
            .forceShowInterstitial(activity, lifecycleOwner, object : InterstitialAdShowCallBack {
                override fun onNextAction() {
                }

                override fun onAdClose() {
                    action.invoke()
                }

                override fun onInterstitialShow() {
                    Log.d(TAG, "InterAds: onInterstitialShow ${placement.key}")
                    onShow?.invoke()
                }

                override fun onAdClicked() {
                }

                override fun onAdImpression() {
                }

                override fun onAdFailedToShow(adError: AdError) {
                    Log.d(TAG, "${placement.key} : onAdFailedToShow: ${adError.message}")
                    action.invoke()
                }
            })
    }

    fun loadAndShow(
        activity: Activity,
        lifecycleOwner: LifecycleOwner,
        placement: AdPlacement,
        onShow: (() -> Unit)? = null,
        action: () -> Unit,
    ) {
        if (!AdsInitializer.isReady || !AdConfig.isPlacementEnabled(placement)) {
            action.invoke()
            return
        }
        if (!AdmobFactory.INSTANCE.isShowAdsIntervalValid()) {
            Log.d(TAG, "${placement.key}: skip load, interstitial interval not reached")
            action.invoke()
            return
        }
        load(
            activity = activity,
            placement = placement,
            isLoadAndShow = true,
            onAdLoaded = {
                show(activity, lifecycleOwner, placement, onShow = onShow, action = action)
            },
            onAdLoadFail = { action.invoke() },
        )
    }

    private fun request(
        activity: Activity,
        placement: AdPlacement,
        isLoadAndShow: Boolean = false,
        onAdLoaded: (() -> Unit)? = null,
        onAdLoadFail: (() -> Unit)? = null,
    ) {
        InterstitialAdsHelper.getInstance(placement.key)
            .requestInterAds(activity, isLoadAndShow, object : InterstitialAdRequestCallBack {
                override fun onAdLoaded(data: ContentAd) {
                    Log.d(TAG, "${placement.key} : onAdLoaded")
                    onAdLoaded?.invoke()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.d(TAG, "${placement.key} : onAdFailedToLoad: ${loadAdError.message}")
                    onAdLoadFail?.invoke()
                }
            })
    }
}