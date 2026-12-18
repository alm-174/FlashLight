package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.util.Log
import androidx.annotation.MainThread
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.ads.admob.AdmobManager
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.reward.RewardAdConfig
import com.ads.admob.helper.reward.RewardAdHelper
import com.ads.admob.listener.RewardAdRequestCallBack
import com.ads.admob.listener.RewardAdShowCallBack
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError

object RewardAdsUtils {
    private const val TAG = "Ads"

    fun load(
        activity: Activity,
        placement: AdPlacement,
        isLoadAndShow: Boolean = false,
        onAdLoaded: (() -> Unit)? = null,
        onAdLoadFail: (() -> Unit)? = null,
    ) {
        val helper = RewardAdHelper.getInstance(placement.key)
        helper.setRewardAdConfig(
            RewardAdConfig(
                idAds = placement.unitId,
                idAdsPriority = placement.priorityId?.takeUnless { it == placement.unitId },
                canShowAds = AdConfig.isPlacementEnabled(placement),
                canReloadAds = false,
                adPlacement = placement.key,
                reloadIfFirstFail = false,
            )
        )
        request(activity, placement, isLoadAndShow, onAdLoaded, onAdLoadFail)
    }

    fun show(
        activity: Activity,
        lifecycleOwner: LifecycleOwner,
        placement: AdPlacement,
        action: () -> Unit,
    ) {
        val complete = once(action)
        RewardAdHelper.getInstance(placement.key).forceShowRewardAd(
            activity,
            lifecycleOwner,
            object : RewardAdShowCallBack {
                override fun onAdClose() = complete()

                override fun onAdFailedToShow(adError: AdError) {
                    Log.w(TAG, "${placement.key}: show failed: ${adError.message}")
                    complete()
                }
            },
        )
    }

    fun loadAndShow(
        activity: Activity,
        lifecycleOwner: LifecycleOwner,
        placement: AdPlacement,
        action: () -> Unit,
    ) {
        fun alive(): Boolean =
            !activity.isFinishing && !activity.isDestroyed &&
                    lifecycleOwner.lifecycle.currentState != Lifecycle.State.DESTROYED

        fun resumed(): Boolean =
            alive() && lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)

        if (!resumed()) return

        val go = once {
            if (alive()) action()
        }

        if (!AdsInitializer.isReady || !AdConfig.canRequest(activity, placement)) {
            go()
            return
        }

        if (!tryReserveFullscreenAd()) {
            go()
            return
        }

        val release = once { releaseFullscreenAd() }
        val observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                release()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val finish = once {
            lifecycleOwner.lifecycle.removeObserver(observer)
            release()
            go()
        }

        try {
            load(
                activity = activity,
                placement = placement,
                isLoadAndShow = true,
                onAdLoaded = {
                    if (resumed() && AdConfig.canRequest(activity, placement)) {
                        show(activity, lifecycleOwner, placement, action = finish)
                    } else {
                        finish()
                    }
                },
                onAdLoadFail = finish,
            )
        } catch (error: RuntimeException) {
            Log.w(TAG, "${placement.key}: request failed", error)
            finish()
        }
    }

    private fun request(
        activity: Activity,
        placement: AdPlacement,
        isLoadAndShow: Boolean,
        onAdLoaded: (() -> Unit)?,
        onAdLoadFail: (() -> Unit)?,
    ) {
        RewardAdHelper.getInstance(placement.key).requestRewardAds(
            activity,
            isLoadAndShow,
            object : RewardAdRequestCallBack {
                override fun onAdLoaded(data: ContentAd) {
                    Log.d(TAG, "${placement.key}: onAdLoaded")
                    onAdLoaded?.invoke()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w(TAG, "${placement.key}: load failed: ${loadAdError.message}")
                    onAdLoadFail?.invoke()
                }
            },
        )
    }
}

@MainThread
private fun tryReserveFullscreenAd(): Boolean = synchronized(AdmobManager) {
    if (AdmobManager.isShowAdsFullScreen) return@synchronized false
    AdmobManager.adsShowFullScreen()
    true
}

@MainThread
private fun releaseFullscreenAd() {
    synchronized(AdmobManager) { AdmobManager.adsFullScreenDismiss() }
}