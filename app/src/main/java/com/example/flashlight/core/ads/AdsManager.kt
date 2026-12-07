package com.example.flashlight.core.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.annotation.LayoutRes
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.flashlight.R
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdsManager {
    private const val TAG = "Ads"
    private const val AD_EXPIRE_MS = 60 * 60 * 1000L

    fun canRequest(context: Context): Boolean = AdConfig.adsEnabled

    private val mainHandler = Handler(Looper.getMainLooper())

    private val initStarted = AtomicBoolean(false)
    @Volatile private var initialized = false

    @Volatile var isFullscreenShowing = false
        private set

    private val interAds = mutableMapOf<AdPlacement, InterstitialAd>()

    private val interLoadedAt = mutableMapOf<AdPlacement, Long>()

    private val interLoading = mutableSetOf<AdPlacement>()

    private var lastInterClosedAt = 0L

    private fun isInterFresh(placement: AdPlacement): Boolean {
        val loadedAt = interLoadedAt[placement] ?: return false
        val age = SystemClock.elapsedRealtime() - loadedAt
        return interAds[placement] != null && age < AD_EXPIRE_MS
    }
    private val pendingReady = mutableListOf<() -> Unit>()


    fun initOnce(context: Context, onReady: () -> Unit = {}) {
        if (initialized) { onReady(); return }
        synchronized(pendingReady) { pendingReady += onReady }

        if (!initStarted.compareAndSet(false, true)) return   // đã có người gọi init rồi

        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(appContext) {
                mainHandler.post {
                    initialized = true
                    Log.d(TAG, "SDK khởi động xong")
                    val callbacks = synchronized(pendingReady) {
                        pendingReady.toList().also { pendingReady.clear() }
                    }
                    callbacks.forEach { it() }
                }
            }
        }
    }


    fun loadBanner(activity: ComponentActivity, container: FrameLayout, placement: AdPlacement) {
        if(!canRequest(activity)){
            container.visibility = View.GONE
            return
        }

        container.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            if (container.width <= 0 || container.childCount > 0) return@post

            val density = activity.resources.displayMetrics.density
            val widthDp = (container.width / density).toInt()

            val adView = AdView(activity)
            adView.adUnitId = placement.unitId
            adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(activity, widthDp))

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    container.visibility = View.VISIBLE
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    container.visibility = View.GONE
                }
            }

            //adView.onPaidEventListener = AdRevenueTracker.listener(placement) { adView.responseInfo }
            container.addView(adView)

            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) {
                    adView.resume()
                }
                override fun onPause(owner: LifecycleOwner) {
                    adView.pause()
                }
                override fun onDestroy(owner: LifecycleOwner) {
                    adView.destroy()
                    container.removeAllViews()
                }
            })

            adView.loadAd(AdRequest.Builder().build())
        }


    }


    fun preloadInter(context: Context, placement: AdPlacement) {
        if (!canRequest(context)) return
        if (placement in interLoading) return
        if (isInterFresh(placement)) return

        interLoading += placement

        InterstitialAd.load(
            context.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interLoading -= placement
                    //ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    interAds[placement] = ad
                    interLoadedAt[placement] = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interLoading -= placement
                    interAds.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }

    fun showInterThen(activity: Activity, placement: AdPlacement, next: () -> Unit) {
        if (isFullscreenShowing) return
        val resumed = (activity as? LifecycleOwner)
            ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
    }
}