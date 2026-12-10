package com.example.flashlight.core.ads

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.flashlight.R
import com.example.flashlight.ui.ads.NativeFullActivity
import com.example.flashlight.ui.splash.SplashActivity
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import java.lang.ref.WeakReference

object AppOpenManager : Application.ActivityLifecycleCallbacks, DefaultLifecycleObserver {

    private const val TAG = "Ads"
    private const val EXPIRE_MS = 4 * 60 * 60 * 1000L     // App Open hết hạn sau 4 giờ
    private val placement = AdPlacement.APP_OPEN_RESUME

    private lateinit var app: Application

    private var currentActivity: WeakReference<Activity>? = null

    private var cachedAd: AppOpenAd? = null
    private var loadedAt = 0L
    private var isLoading = false

    private var isColdStart = true
    private var skipNext = false
    var blockedByScreen = false

    private var coverView: WeakReference<View>? = null



    @SuppressLint("MissingInflatedId")
    private fun showCover(activity: Activity) {
        hideCover()

        val root = activity.window.decorView as? ViewGroup ?: return
        val cover = activity.layoutInflater.inflate(
            R.layout.view_app_open_cover,
            root,
            false
        )

        root.addView(cover)
        coverView = WeakReference(cover)

        cover.findViewById<ShimmerFrameLayout>(R.id.appOpenShimmer)
            .startShimmer()
    }

    private fun hideCover() {
        val cover = coverView?.get()
        coverView = null

        if (cover != null) {
            cover.findViewById<ShimmerFrameLayout>(R.id.appOpenShimmer)
                .stopShimmer()

            (cover.parent as? ViewGroup)?.removeView(cover)
        }
    }

    private val excludedActivities: Set<Class<out Activity>> = setOf(
        NativeFullActivity::class.java,
        SplashActivity::class.java,
    )

    fun init(application: Application) {
        app = application
        application.registerActivityLifecycleCallbacks(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    private fun isFresh(): Boolean =
        cachedAd != null && SystemClock.elapsedRealtime() - loadedAt < EXPIRE_MS


    fun preload() {
        if (!::app.isInitialized) return
        if (!AdsManager.canRequest(app, placement)) return
        if (isLoading || isFresh()) return
        isLoading = true

        AppOpenAd.load(
            app,
            placement.unitId,
            AdRequest.Builder().build(),
            object : AppOpenAd.AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    isLoading = false
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    cachedAd = ad
                    loadedAt = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    cachedAd = null
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }


    override fun onStart(owner: LifecycleOwner) {
        // (1) Lần mở app đầu tiên: không hiện (kịch bản dùng inter_splash cho lúc này)
        if (isColdStart) {
            isColdStart = false
            return
        }
        // (2) Vừa quay lại từ click quảng cáo / màn cài đặt: bỏ qua 1 lần
        if (skipNext) {
            skipNext = false
            Log.d(TAG, "skip ${placement.key}: quay lại từ click ads / màn hệ thống")
            return
        }
        // (3) Có Activity để hiện lên thì thử show
        val activity = currentActivity?.get() ?: return
        showIfAvailable(activity)
    }

    private fun showIfAvailable(activity: Activity) {
        val skipReason = when {
            !AdsManager.canRequest(activity, placement) -> "placement ${placement.key} đang tắt"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            activity::class.java in excludedActivities -> "màn ${activity::class.java.simpleName} bị loại trừ"
            blockedByScreen -> "màn hiện tại đang hiển thị Native Full"
            AdsManager.isFullscreenShowing -> "đang có quảng cáo toàn màn khác"
            !isFresh() -> "chưa load hoặc hết hạn"
            else -> null
        }

        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preload()
            return
        }

        val ad = cachedAd ?: return
        if (!AdsManager.tryLockFullscreen()) return
        cachedAd = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                hideCover()
                AdsManager.releaseFullscreenLock()
                preload()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                hideCover()
                AdsManager.releaseFullscreenLock()
                Log.w(TAG, "${placement.key} show lỗi: $error")
                preload()
            }
            override fun onAdClicked() {
                skipNext()
            }
        }

        showCover(activity)
        ad.show(activity)
    }

    fun skipNext() {
        skipNext = true
    }

    fun cancelSkip() {
        skipNext = false
    }



    override fun onActivityStarted(activity: Activity) {
        if (!AdsManager.isFullscreenShowing) {
            currentActivity = WeakReference(activity)
        }
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity?.get() === activity) currentActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

}