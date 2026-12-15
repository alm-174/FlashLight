package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.content.Intent
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.ads.admob.AdmobManager
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.interstitial.InterstitialAdConfig
import com.ads.admob.helper.interstitial.InterstitialAdsHelper
import com.ads.admob.listener.InterstitialAdRequestCallBack
import com.ads.admob.listener.InterstitialAdShowCallBack
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.ui.ads.NativeFullDialog
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.launch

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
        nativeFullDestination: Intent? = null,
        nativeFullOnBack: Boolean = false,
        next: () -> Unit,
    ) {
        val go = once(next)

        if (activity.isFinishing || activity.isDestroyed ||
            !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            Log.d("Ads", "skip ${placement.key}: activity không còn RESUMED")
            return
        }

        if (AdmobManager.isShowAdsFullScreen) {
            Log.d("Ads", "skip ${placement.key}: đang có quảng cáo toàn màn")
            return
        }

        if (!AdsInitializer.isReady || !AdConfig.canRequest(activity, placement)) {
            Log.d("Ads", "skip ${placement.key}: SDK hoặc config/consent")
            go()
            return
        }

        if (!tryReserveFullscreenAd()) return

        val showNativeFull = nativeFullDestination != null || nativeFullOnBack
        if (showNativeFull) {
            NativeFullAds.preload(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)
        }

        val unlock = once { releaseFullscreenAd() }
        val observer = object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    unlock()
            }
        }
        activity.lifecycle.addObserver(observer)

        // Lớp che đen: chỉ khi native full đã load sẵn, để không lộ màn hiện tại giữa inter và native full.
        val coverShown = showNativeFull && activity is AppCompatActivity &&
            NativeFullAds.isReady(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)
        if (coverShown) ScreenCover.show(activity)

        var interClosed = false
        val finishShow = once {
            adFlow("finishShow ${placement.key} interClosed=$interClosed")
            activity.lifecycle.removeObserver(observer)
            unlock()

            val alive = !activity.isFinishing && !activity.isDestroyed
            if (alive && interClosed) preload(activity, placement)

            // Mở native full NGAY ở callback đóng inter (không đợi RESUMED).
            // showIfReady tự bỏ qua nếu FragmentManager đã lưu state / native chưa load.
            val openedFull = alive && interClosed && showNativeFull &&
                activity is AppCompatActivity && NativeFullDialog.showIfReady(
                    activity = activity,
                    placement = AdPlacement.NATIVE_FULL_AFTER_INTER,
                    destination = nativeFullDestination,
                    finishHost = nativeFullOnBack,
                )
            adFlow("openedFull=$openedFull")
            if (openedFull) return@once

            // Mọi nhánh không mở dialog: gỡ lớp che rồi đi tiếp, không để kẹt màn đen.
            if (coverShown) ScreenCover.hide(activity)
            if (!alive) return@once
            activity.lifecycleScope.launch {
                activity.lifecycle.withResumed {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        adFlow("go() trực tiếp")
                        go()
                    }
                }
            }
        }

        adFlow("forceShowInterstitial ${placement.key}, nativeFullReady=${NativeFullAds.isReady(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)}")
        helperFor(placement).forceShowInterstitial(
            activity = activity,
            lifecycleOwner = activity,
            interstitialAdShowCallBack = object : InterstitialAdShowCallBack {
                override fun onNextAction() {
                    adFlow("inter.onNextAction")
                    finishShow()
                }

                override fun onAdClose() {
                    adFlow("inter.onAdClose")
                    interClosed = true
                    finishShow()
                }

                override fun onAdFailedToShow(adError: AdError) {
                    adFlow("inter.onAdFailedToShow $adError")
                    Log.w("Ads", "${placement.key} show lỗi hoặc bị bỏ qua: $adError")
                    finishShow()
                }

                override fun onAdClicked() {
                    AppOpenResume.skipNext()
                }

                override fun onInterstitialShow() = adFlow("inter.onInterstitialShow")
                override fun onAdImpression() = Unit
            },
        )
    }
}