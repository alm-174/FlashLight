package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.ads.admob.AdmobManager
import com.ads.admob.admob.AdmobFactory
import com.ads.admob.data.ContentAd
import com.ads.admob.listener.RewardAdCallBack
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardItem

object RewardAdsUtils {
    private const val TAG = "Ads"
    private const val CACHE_LIFETIME_MS = 60 * 60 * 1_000L

    private class CachedAd(val content: ContentAd.AdmobAd.ApRewardAd, val loadedAt: Long) {
        fun isFresh(): Boolean = SystemClock.elapsedRealtime() - loadedAt < CACHE_LIFETIME_MS
    }

    private val cachedAds = mutableMapOf<AdPlacement, CachedAd>()
    private val loading = mutableSetOf<AdPlacement>()

    fun preload(context: Context, placement: AdPlacement) {
        if (!canRequest(context, placement) || cachedAds[placement]?.isFresh() == true ||
            !loading.add(placement)
        ) return

        cachedAds.remove(placement)
        val appContext = context.applicationContext
        val priorityId = placement.priorityId?.takeUnless { it == placement.unitId }

        fun request(unitId: String, fallbackId: String?) {
            AdmobFactory.INSTANCE.requestRewardAd(
                context = appContext,
                adId = unitId,
                adPlacement = placement.key,
                adCallback = Callback(
                    loaded = { data ->
                        loading.remove(placement)
                        if (data is ContentAd.AdmobAd.ApRewardAd && canRequest(appContext, placement)) {
                            cachedAds[placement] = CachedAd(data, SystemClock.elapsedRealtime())
                        }
                    },
                    failedToLoad = { error ->
                        Log.w(TAG, "${placement.key} load lỗi: $error")
                        if (fallbackId != null && canRequest(appContext, placement)) {
                            request(fallbackId, fallbackId = null)
                        } else {
                            loading.remove(placement)
                        }
                    },
                ),
            )
        }

        request(priorityId ?: placement.unitId, priorityId?.let { placement.unitId })
    }

    fun show(
        activity: Activity,
        placement: AdPlacement,
        onFinish: (rewarded: Boolean) -> Unit,
    ) {
        val done = onceWithValue(onFinish)
        if (activity.isFinishing || activity.isDestroyed || !canRequest(activity, placement) ||
            AdmobManager.isShowAdsFullScreen
        ) {
            done(false)
            return
        }

        val ad = cachedAds[placement]?.takeIf { it.isFresh() }?.content
        val appContext = activity.applicationContext
        if (ad == null) {
            cachedAds.remove(placement)
            done(false)
            preload(appContext, placement)
            return
        }

        if (!tryReserveFullscreenAd()) {
            done(false)
            return
        }

        cachedAds.remove(placement)
        var earned = false
        val finish = onceWithValue<Boolean> { rewarded ->
            releaseFullscreenAd()
            done(rewarded)
            preload(appContext, placement)
        }

        // Factory giữ listener doanh thu của thư viện và chuyển tiếp callback kiếm thưởng.
        try {
            AdmobFactory.INSTANCE.showRewardAd(
                activity = activity,
                rewardedAd = ad,
                adCallback = Callback(
                    earned = { earned = true },
                    closed = { finish(earned) },
                    failedToShow = { error ->
                        Log.w(TAG, "${placement.key} show lỗi: $error")
                        finish(false)
                    },
                ),
            )
        } catch (error: RuntimeException) {
            Log.w(TAG, "${placement.key} show lỗi", error)
            finish(false)
        }
    }

    private fun canRequest(context: Context, placement: AdPlacement): Boolean =
        AdsInitializer.isReady && AdConfig.canRequest(context, placement)

    private class Callback(
        private val loaded: (ContentAd) -> Unit = {},
        private val failedToLoad: (LoadAdError) -> Unit = {},
        private val earned: () -> Unit = {},
        private val closed: () -> Unit = {},
        private val failedToShow: (AdError) -> Unit = {},
    ) : RewardAdCallBack {
        override fun onAdLoaded(data: ContentAd) = loaded(data)
        override fun onAdFailedToLoad(loadAdError: LoadAdError) = failedToLoad(loadAdError)
        override fun onUserEarnedReward(rewardItem: RewardItem?) = earned()
        override fun onAdClose() = closed()
        override fun onAdFailedToShow(adError: AdError) = failedToShow(adError)
        override fun onAdClicked() = Unit
        override fun onAdImpression() = Unit
        override fun onRewardShow() = Unit
    }
}