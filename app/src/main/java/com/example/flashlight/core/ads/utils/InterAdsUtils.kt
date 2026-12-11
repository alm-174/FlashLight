package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.interstitial.InterstitialAdConfig
import com.ads.admob.helper.interstitial.InterstitialAdsHelper
import com.ads.admob.listener.InterstitialAdRequestCallBack
import com.ads.admob.listener.InterstitialAdShowCallBack
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.AppOpenManager
import com.example.flashlight.ui.ads.NativeFullActivity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError

object InterAdsUtils {
    private fun helperFor(placement: AdPlacement): InterstitialAdsHelper =
        InterstitialAdsHelper.getInstance(placement.key).apply {
            setInterstitialAdConfig(
                InterstitialAdConfig(
                    idAds = placement.unitId,
                    idAdsPriority = placement.priorityId,
                    canShowAds = AdConfig.isPlacementEnabled(placement),
                    canReloadAds = false,
                    adPlacement = placement.key,
                )
            )
        }

    fun preload(activity: Activity, placement: AdPlacement) {
        if (activity.isFinishing || activity.isDestroyed ||
            !AdsInitializer.isReady || !AdConfig.canRequest(activity, placement)
        ) {
            Log.d("Ads", "skip preload ${placement.key}: activity, SDK hoặc config/consent")
            return
        }

        helperFor(placement).requestInterAds(
            activity = activity,
            isLoadAndShow = false,
            interstitialAdRequestCallBack = object : InterstitialAdRequestCallBack {
                override fun onAdLoaded(data: ContentAd) {
                    Log.d("Ads", "${placement.key} loaded")
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w("Ads", "${placement.key} load lỗi: $loadAdError")
                }
            },
        )
    }

    fun show(
        activity: ComponentActivity,
        placement: AdPlacement,
        nativeFullAfter: Boolean = false,
        next: () -> Unit,
    ) {
        val go = once(next)

        if (activity.isFinishing || activity.isDestroyed ||
            !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            Log.d("Ads", "skip ${placement.key}: activity không còn RESUMED")
            return
        }

        if (AdsManager.isFullscreenShowing) {
            Log.d("Ads", "skip ${placement.key}: đang có quảng cáo toàn màn")
            return
        }

        if (!AdsInitializer.isReady || !AdConfig.canRequest(activity, placement)) {
            Log.d("Ads", "skip ${placement.key}: SDK hoặc config/consent")
            go()
            return
        }

        if (!AdsManager.tryLockFullscreen()) return

        val unlock = once { AdsManager.releaseFullscreenLock() }
        val observer = object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    unlock()
            }
        }
        activity.lifecycle.addObserver(observer)

        var interClosed = false
        val finishShow = once {
            activity.lifecycle.removeObserver(observer)
            unlock()

            if (!activity.isFinishing && !activity.isDestroyed) {
                if (interClosed) preload(activity, placement)
                go()
                if (interClosed && nativeFullAfter) {
                    NativeFullActivity.startIfReady(
                        activity,
                        AdPlacement.NATIVE_FULL_AFTER_INTER,
                    )
                }
            }
        }

        helperFor(placement).forceShowInterstitial(
            activity = activity,
            lifecycleOwner = activity,
            interstitialAdShowCallBack = object : InterstitialAdShowCallBack {
                override fun onNextAction() = finishShow()

                override fun onAdClose() {
                    interClosed = true
                    finishShow()
                }

                override fun onAdFailedToShow(adError: AdError) {
                    Log.w("Ads", "${placement.key} show lỗi hoặc bị bỏ qua: $adError")
                    finishShow()
                }

                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }

                override fun onInterstitialShow() = Unit
                override fun onAdImpression() = Unit
            },
        )
    }
}