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
import androidx.core.view.children
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.flashlight.R
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.ui.ads.NativeFullActivity
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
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
    private const val LOADING_BEFORE_INTER_MS = 800L
    private const val HIDE_LOADING_AFTER_NEXT_MS = 300L

    fun canRequest(context: Context, placement: AdPlacement): Boolean =
        AdConfig.adsEnabled &&
                AdConfig.isPlacementEnabled(placement) &&
                ConsentManager.canRequestAds(context)

    private val mainHandler = Handler(Looper.getMainLooper())

    private val initStarted = AtomicBoolean(false)

    private val nativeCache = mutableMapOf<AdPlacement, NativeAd>()
    private val nativeLoading = mutableSetOf<AdPlacement>()
    @Volatile private var initialized = false

    //tránh bật 2 lần
    @Volatile var isFullscreenShowing = false
        private set

    /** Khóa nếu đang rảnh. Trả về true = khóa thành công, được phép show */
    fun tryLockFullscreen(): Boolean {
        if (isFullscreenShowing) return false
        isFullscreenShowing = true
        return true
    }

    /** Mở khóa sau khi quảng cáo toàn màn đóng / lỗi */
    fun releaseFullscreenLock() {
        isFullscreenShowing = false
    }

    private val interAds = mutableMapOf<AdPlacement, InterstitialAd>()

    private val interLoadedAt = mutableMapOf<AdPlacement, Long>()

    private val interLoading = mutableSetOf<AdPlacement>()

    private var lastInterClosedAt = 0L

    private val rewardAds = mutableMapOf<AdPlacement, RewardedAd>()
    private val rewardLoadTime = mutableMapOf<AdPlacement, Long>()
    private val rewardLoading = mutableSetOf<AdPlacement>()

    private val NATIVE_AFTER_INTER = setOf(AdPlacement.INTER_HOME, AdPlacement.INTER_BACK)

    private fun isInterFresh(placement: AdPlacement): Boolean {
        val loadedAt = interLoadedAt[placement] ?: return false
        val age = SystemClock.elapsedRealtime() - loadedAt
        return interAds[placement] != null && age < AD_EXPIRE_MS
    }
    private val pendingReady = mutableListOf<() -> Unit>()


    fun initOnce(context: Context, onReady: () -> Unit = {}) {
        if (!ConsentManager.canRequestAds(context)) return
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


    fun loadBanner(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        onResult: (loaded: Boolean) -> Unit = {},
    ) {
        if (!canRequest(activity, placement)) {
            container.removeAllViews()
            container.visibility = View.GONE
            onResult(false)
            return
        }

        //đặt đoạn code vào cuối hàng đợi thread
        container.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            if (container.width <= 0 || container.tag != null) return@post
            container.tag = placement.key

            val density = activity.resources.displayMetrics.density
            val widthDp = (container.width / density).toInt()

            val adView = AdView(activity)
            adView.adUnitId = placement.unitId
            adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp))

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    // Gỡ mọi view KHÁC AdView (tức khung loading) → banner lộ ra
                    container.children
                        .filter { it !== adView }
                        .toList()
                        .forEach { container.removeView(it) }
                    container.visibility = View.VISIBLE
                    onResult(true)
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    container.removeAllViews()
                    container.visibility = View.GONE
                    onResult(false)
                }
                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }
            }

            adView.onPaidEventListener = AdRevenueTracker.listener(placement) { adView.responseInfo }
            container.addView(adView, 0)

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
        if (!canRequest(context, placement)) return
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
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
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

        //kiểm tra lifecycle RESUMED
        val resumed = (activity as? LifecycleOwner)
            ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true

        val now = SystemClock.elapsedRealtime()
        val networkMonitor = NetworkMonitor(activity.applicationContext)
        val skipReason = when {
            !canRequest(activity, placement) -> "placement ${placement.key} đang tắt"
            !networkMonitor.isOnlineNow() -> "không có kết nối mạng"
            activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
            !resumed -> "activity chưa RESUMED"
            !isInterFresh(placement) -> "chưa load hoặc hết hạn"
            lastInterClosedAt != 0L && now - lastInterClosedAt < AdConfig.interIntervalMs ->
                "chưa đủ interval ${AdConfig.interIntervalMs}ms"
            else -> null
        }

        if (skipReason != null) {
            Log.d(TAG, "skip ${placement.key}: $skipReason")
            preloadInter(activity, placement)
            next()
            return
        }

        val ad = interAds.remove(placement) ?: run {
            next()
            return
        }

        isFullscreenShowing = true
        val loading = AdLoadingOverlay.show(activity)

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                lastInterClosedAt = SystemClock.elapsedRealtime()

                next()
                if (placement in NATIVE_AFTER_INTER) {
                    NativeFullActivity.startIfReady(activity, AdPlacement.NATIVE_FULL_AFTER_INTER)
                }
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)

                mainHandler.postDelayed(
                    { AdLoadingOverlay.hide(loading) },
                    HIDE_LOADING_AFTER_NEXT_MS,
                )
                preloadInter(activity.applicationContext, placement)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullscreenShowing = false
                Log.w(TAG, "${placement.key} show lỗi: $error")
                AdLoadingOverlay.hide(loading)
                next()
                preloadInter(activity.applicationContext, placement)
            }

            override fun onAdClicked() {
                Log.d(TAG, "${placement.key} clicked")
                AppOpenManager.skipNext()
            }
        }

        mainHandler.postDelayed({
            val stillResumed = (activity as? LifecycleOwner)
                ?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
            val activityAvailable = !activity.isFinishing && !activity.isDestroyed && stillResumed

            if (!activityAvailable || !canRequest(activity, placement) || !networkMonitor.isOnlineNow()) {
                isFullscreenShowing = false
                AdLoadingOverlay.hide(loading)
                ad.fullScreenContentCallback = null
                interAds.putIfAbsent(placement, ad)
                if (activityAvailable) next()
                return@postDelayed
            }

            ad.show(activity)
        }, LOADING_BEFORE_INTER_MS)
    }

    fun isRewardedReady(placement: AdPlacement): Boolean {
        val loadedAt = rewardLoadTime[placement] ?: return false
        return rewardAds[placement] != null && SystemClock.elapsedRealtime() - loadedAt < AD_EXPIRE_MS
    }

    private fun discardExpiredReward(placement: AdPlacement) {
        if (!isRewardedReady(placement)) {
            rewardAds.remove(placement)
            rewardLoadTime.remove(placement)
        }
    }

    fun preloadRewarded(context: Context, placement: AdPlacement) {
        if (!canRequest(context, placement)) return
        if (placement in rewardLoading || isRewardedReady(placement)) return
        discardExpiredReward(placement)
        rewardLoading += placement

        RewardedAd.load(
            context.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardLoading -= placement
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    rewardAds[placement] = ad
                    rewardLoadTime[placement] = SystemClock.elapsedRealtime()
                    Log.d(TAG, "${placement.key} loaded")
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardLoading -= placement
                    rewardAds.remove(placement)
                    rewardLoadTime.remove(placement)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
            }
        )
    }

    fun showRewarded(
        activity: Activity,
        placement: AdPlacement,
        onRewarded: () -> Unit,
        onUnavailable: () -> Unit,
        onClosed: () -> Unit = {},
    ) {
        if (isFullscreenShowing) return

        discardExpiredReward(placement)
        val ad = rewardAds[placement]
        if (ad == null || !canRequest(activity, placement) || activity.isFinishing || activity.isDestroyed) {
            onUnavailable()
            preloadRewarded(activity, placement)
            return
        }

        rewardAds.remove(placement)
        rewardLoadTime.remove(placement)
        isFullscreenShowing = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isFullscreenShowing = false
                onClosed()
                preloadRewarded(activity.applicationContext, placement)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                isFullscreenShowing = false
                Log.w(TAG, "${placement.key} show lỗi: $error")
                onUnavailable()
                preloadRewarded(activity.applicationContext, placement)
            }
            override fun onAdClicked() {
                AppOpenManager.skipNext()
            }
        }

        ad.show(activity) { reward ->
            Log.d(TAG, "${placement.key} thưởng: ${reward.amount} ${reward.type}")
            onRewarded()
        }
    }

    fun loadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
        onResult: (loaded: Boolean) -> Unit = {},
    ) {
        if (container.getTag(R.id.ad_gen) != null) return
        startNativeRequest(activity, container, placement, layoutRes, loadingRes, fallback, onResult)
    }

    private fun startNativeRequest(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int,
        @LayoutRes loadingRes: Int,
        fallback: AdPlacement?,
        onResult: (Boolean) -> Unit,
    ) {
        val previousGeneration = container.getTag(R.id.ad_gen) as? Int
        val generation = (previousGeneration ?: 0) + 1
        container.setTag(R.id.ad_gen, generation)

        if (previousGeneration == null) {
            activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    container.setTag(R.id.ad_gen, null)
                    destroyNativeIn(container)
                }
            })
        }

        fun isCurrent() = container.getTag(R.id.ad_gen) == generation
        fun onFailed() {
            destroyNativeIn(container)
            onResult(false)
        }

        val primary = if (fallback != null && !AdConfig.isPlacementEnabled(placement)) {
            fallback
        } else {
            placement
        }
        if (!canRequest(activity, primary)) {
            container.removeAllViews()
            container.visibility = View.GONE
            onFailed()
            return
        }

        // Giữ ad đang hiển thị đến khi có kết quả thay thế.
        if (container.getTag(R.id.ad_current) == null && container.childCount == 0) {
            activity.layoutInflater.inflate(loadingRes, container, true)
        }
        container.visibility = View.VISIBLE

        requestNative(
            activity, container, primary, layoutRes,
            fallback = fallback?.takeUnless { it == primary },
            onFailed = ::onFailed,
            isCurrent = ::isCurrent,
        ) { ad ->
            destroyNativeIn(container)
            container.setTag(R.id.ad_current, ad)
            onResult(true)
        }
    }

    private fun destroyNativeIn(container: FrameLayout) {
        val ad = container.getTag(R.id.ad_current) as? NativeAd
        container.setTag(R.id.ad_current, null)
        ad?.destroy()
    }

    private fun requestNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int,
        fallback: AdPlacement?,
        onFailed: () -> Unit = {},
        isCurrent: () -> Boolean = { true },
        onLoaded: (NativeAd) -> Unit,
    ) {
        val options = NativeAdOptions.Builder()
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
            .build()

        AdLoader.Builder(activity, placement.unitId)
            .forNativeAd { ad ->
                if (!isCurrent() || activity.isFinishing || activity.isDestroyed) {
                    ad.destroy()
                    return@forNativeAd
                }
                if (!canRequest(activity, placement)) {
                    ad.destroy()
                    container.removeAllViews()
                    container.visibility = View.GONE
                    onFailed()
                    return@forNativeAd
                }
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                onLoaded(ad)

                val adView = activity.layoutInflater.inflate(layoutRes, container, false) as NativeAdView
                NativeAdBinder.bind(ad, adView)

                container.removeAllViews()
                container.addView(adView)
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (!isCurrent() || activity.isFinishing || activity.isDestroyed) return
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    if (fallback != null && canRequest(activity, fallback)) {
                        requestNative(activity, container, fallback, layoutRes, null, onFailed, isCurrent, onLoaded)
                    } else {
                        container.removeAllViews()
                        container.visibility = View.GONE
                        onFailed()
                    }
                }
                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }
            })
            .withNativeAdOptions(options)
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    fun loadNativeCollapse(
        activity: ComponentActivity,
        wrapper: View,
        slot: FrameLayout,
        closeButton: View,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_collapse,
        @LayoutRes loadingRes: Int = R.layout.native_loading_collapse,
    ) {
        if (!canRequest(activity, placement)) {
            slot.removeAllViews()
            wrapper.visibility = View.GONE
            return
        }
        var current: NativeAd? = null

        fun load(showPlaceholder: Boolean) {
            slot.removeAllViews()
            activity.layoutInflater.inflate(loadingRes, slot, true)
            slot.visibility = View.VISIBLE
            closeButton.visibility = View.GONE
            wrapper.visibility = if (showPlaceholder) View.VISIBLE else View.GONE

            requestNative(activity, slot, placement, layoutRes, null, onFailed = {
                wrapper.visibility = View.GONE
            }) { ad ->
                current?.destroy()
                current = ad
                wrapper.visibility = View.VISIBLE
                closeButton.visibility = View.VISIBLE
            }
        }

        val reloadTask = Runnable {
            if (!activity.isFinishing && !activity.isDestroyed && canRequest(activity, placement)) {
                load(showPlaceholder = false)
            }
        }

        closeButton.setOnClickListener {
            current?.destroy()
            current = null
            slot.removeAllViews()
            wrapper.visibility = View.GONE
            wrapper.removeCallbacks(reloadTask)
            wrapper.postDelayed(reloadTask, AdConfig.collapseReloadSec * 1000)
        }

        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                wrapper.removeCallbacks(reloadTask)
                current?.destroy()
                current = null
            }
        })

        load(showPlaceholder = true)
    }

    fun preloadNative(context: Context, placement: AdPlacement) {
        if (!canRequest(context, placement)) return
        if (placement in nativeLoading || nativeCache[placement] != null) return
        nativeLoading += placement

        val options = NativeAdOptions.Builder()
            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
            .build()

        AdLoader.Builder(context.applicationContext, placement.unitId)
            .forNativeAd { ad ->
                nativeLoading -= placement
                ad.setOnPaidEventListener(AdRevenueTracker.listener(placement) { ad.responseInfo })
                nativeCache[placement]?.destroy()
                nativeCache[placement] = ad
                Log.d(TAG, "${placement.key} loaded")
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    nativeLoading -= placement
                    Log.w(TAG, "${placement.key} lỗi: $error")
                }
                override fun onAdClicked() {
                    AppOpenManager.skipNext()
                }
            })
            .withNativeAdOptions(options)
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    fun hasNative(context: Context, placement: AdPlacement): Boolean =
        canRequest(context, placement) && nativeCache[placement] != null

    /** Lấy ra và XÓA khỏi kho: mỗi native chỉ hiển thị 1 lần */
    fun takeNative(context: Context, placement: AdPlacement): NativeAd? {
        val ad = nativeCache.remove(placement) ?: return null
        if (canRequest(context, placement)) return ad
        ad.destroy()
        return null
    }

    fun showInterOnSplash(
        activity: ComponentActivity,
        placement: AdPlacement,
        timeoutMs: Long,
        next: (shown: Boolean) -> Unit,
    ) {
        if (!canRequest(activity, placement)) { next(false); return }

        var done = false
        fun finish(shown: Boolean) {
            if (done) return
            done = true
            next(shown)
        }

        val timeout = Runnable {
            Log.d(TAG, "skip ${placement.key}: timeout ${timeoutMs}ms")
            finish(false)
        }
        mainHandler.postDelayed(timeout, timeoutMs)

        InterstitialAd.load(
            activity.applicationContext,
            placement.unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    mainHandler.removeCallbacks(timeout)
                    if (done) return    // đã hết giờ → KHÔNG show bất ngờ
                    if (!canRequest(activity, placement)) {
                        finish(false)
                        return
                    }

                    val resumed = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    if (!resumed || activity.isFinishing || !tryLockFullscreen()) {
                        finish(false)
                        return
                    }
                    ad.onPaidEventListener = AdRevenueTracker.listener(placement) { ad.responseInfo }
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            releaseFullscreenLock()
                            lastInterClosedAt = SystemClock.elapsedRealtime()
                            finish(true)
                        }
                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            releaseFullscreenLock()
                            Log.w(TAG, "${placement.key} show lỗi: $error")
                            finish(false)
                        }
                        override fun onAdClicked() {
                            AppOpenManager.skipNext()
                        }
                    }
                    ad.show(activity)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    mainHandler.removeCallbacks(timeout)
                    Log.w(TAG, "${placement.key} lỗi: $error")
                    finish(false)
                }
            }
        )
    }

    fun reloadNative(
        activity: ComponentActivity,
        container: FrameLayout,
        placement: AdPlacement,
        @LayoutRes layoutRes: Int = R.layout.native_ad_medium,
        @LayoutRes loadingRes: Int = R.layout.native_loading_medium,
        fallback: AdPlacement? = null,
    ) {
        startNativeRequest(activity, container, placement, layoutRes, loadingRes, fallback) {}
    }

}