package com.example.flashlight.core.ads.utils

import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.adnative.NativeAdConfig
import com.ads.admob.helper.adnative.NativeAdHelper
import com.ads.admob.helper.adnative.params.AdNativeState
import com.ads.admob.helper.adnative.params.NativeAdParam
import com.ads.admob.helper.interstitial.InterstitialAdSplashConfig
import com.ads.admob.helper.interstitial.InterstitialAdSplashHelper
import com.ads.admob.helper.interstitial.params.InterstitialAdParam
import com.ads.admob.listener.InterstitialAdCallback
import com.ads.admob.listener.NativeAdCallback
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.formatNativeCallToAction
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object SplashAdsFlow {
    private const val NATIVE_FRAME_TIMEOUT_MS = 10_000L
    private const val NATIVE_VISIBLE_MS = 2_000L
    private const val INTER_READY_CHECK_MS = 50L

    fun start(
        activity: ComponentActivity,
        nativeSlot: FrameLayout,
        availableNativeHeight: Int,
        nativeContainer: FrameLayout,
        prepareExit: suspend () -> Unit,
        onInterShown: () -> Unit,
        onDone: (interClosed: Boolean) -> Unit,
    ) {
        val inter = AdPlacement.INTER_SPLASH
        val native = AdPlacement.NATIVE_SPLASH
        val nativeSize = native.layout ?: NativeLayout.MEDIUM_148
        val nativeLayout = nativeSize.layout()
        val showInter = AdConfig.canRequest(activity, inter)
        val shimmer = if (AdConfig.canRequest(activity, native)) {
            activity.layoutInflater.inflate(
                nativeSize.shimmer(),
                nativeContainer,
                false,
            ) as ShimmerFrameLayout
        } else {
            null
        }

        if (AdConfig.canRequest(activity, AdPlacement.NATIVE_FULL_SPLASH)) {
            NativeFullAds.preload(activity, AdPlacement.NATIVE_FULL_SPLASH)
        }

        val interHelper = InterstitialAdSplashHelper(
            activity,
            activity,
            InterstitialAdSplashConfig(
                idAds = inter.unitId,
                idAdsPriority = inter.priorityId,
                timeOut = AdConfig.splashTimeoutMs,
                timeDelay = 0L,
                canShowAds = showInter,
                canReloadAds = false,
                adPlacement = inter.key,
            ),
        )

        val nativeHelper = if (
            shimmer != null && nativeFits(activity, nativeSlot, shimmer, availableNativeHeight, nativeLayout)
        ) {
            nativeContainer.addView(shimmer)
            nativeContainer.isVisible = true

            NativeAdHelper(
                activity,
                activity,
                NativeAdConfig(
                    idAds = native.unitId,
                    idAdsPriority = native.priorityId,
                    canShowAds = true,
                    canReloadAds = false,
                    layoutId = nativeLayout,
                    adPlacement = native.key,
                ),
            ).apply {
                setNativeContentView(nativeContainer)
                setShimmerLayoutView(shimmer)
            }
        } else {
            null
        }

        val stopNative = once {
            nativeHelper?.let(::destroySplashNative)
            nativeContainer.isVisible = false
            nativeContainer.removeAllViews()
        }
        var interClosed = false
        val done = once {
            stopNative()
            interHelper.cancel()
            if (!activity.isFinishing && !activity.isDestroyed) onDone(interClosed)
        }

        var exitPrepared = false
        var interFinished = !showInter

        fun finishInter() {
            interFinished = true
            if (exitPrepared) done()
        }

        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                interHelper.unregisterAllAdListener()
                interHelper.cancel()
                stopNative()
            }
        })

        interHelper.registerAdListener(object : InterstitialAdCallback {
            override fun onNextAction() = finishInter()
            override fun onAdClose() {
                interClosed = true
                finishInter()
            }
            override fun onAdFailedToLoad(loadAdError: LoadAdError) = finishInter()
            override fun onAdFailedToShow(adError: AdError) = finishInter()
            override fun onAdClicked() = AppOpenResume.skipNext()
            override fun onAdLoaded(data: ContentAd) = Unit

            override fun onAdImpression() = Unit

            override fun onInterstitialShow() {
                onInterShown()
                Log.d("Ads", "${inter.key} shown")
            }
        })

        interHelper.holdShow = true

        if (showInter) {
            interHelper.requestAds(InterstitialAdParam.Request)
        } else {
            Log.d("Ads", "skip ${inter.key}: config hoặc consent")
        }

        nativeHelper?.requestAds(NativeAdParam.Request)

        activity.lifecycleScope.launch {
            if (nativeHelper != null) {
                waitForNativeDisplay(activity, nativeHelper, nativeContainer)
                stopNative()
            }
            // The Splash helper caches loaded ads without forwarding onAdLoaded.
            while (!interFinished && interHelper.interstitialAdValue == null) {
                delay(INTER_READY_CHECK_MS)
            }
            prepareExit()
            exitPrepared = true
            if (interFinished) done() else interHelper.releaseHoldShow()
        }
    }

    private fun destroySplashNative(helper: NativeAdHelper) {
        val mightStillBeLoading = helper.isActiveState() && helper.nativeAd == null
        helper.destroy()

        if (mightStillBeLoading) {
            // The SDK request can complete after the helper clears its listeners.
            helper.registerAdListener(object : NativeAdCallback {
                override fun onAdLoaded(data: ContentAd) {
                    (data as? ContentAd.AdmobAd.ApNativeAd)?.nativeAd?.destroy()
                    helper.unregisterAdListener(this)
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    helper.unregisterAdListener(this)
                }

                override fun populateNativeAd() = Unit
                override fun onAdClicked() = Unit
                override fun onAdImpression() = Unit
                override fun onAdFailedToShow(adError: AdError) = Unit
            })
        }
    }

    private suspend fun waitForNativeDisplay(
        activity: ComponentActivity,
        nativeHelper: NativeAdHelper,
        container: FrameLayout,
    ) = coroutineScope {
        val firstFrame = CompletableDeferred<Boolean>()
        val displayFinished = CompletableDeferred<Unit>()
        val visibilityJob = launch {
            activity.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val state = nativeHelper.getAdNativeState().first {
                    it is AdNativeState.Loaded || it == AdNativeState.Fail || it == AdNativeState.Cancel
                }
                if (state is AdNativeState.Loaded) {
                    awaitNativeFrame(container)
                    if (firstFrame.complete(true)) {
                        Log.d("Ads", "native_splash: view visible, holding inter for ${NATIVE_VISIBLE_MS}ms")
                    }
                    delay(NATIVE_VISIBLE_MS)
                } else {
                    firstFrame.complete(false)
                }
                displayFinished.complete(Unit)
            }
        }

        try {
            val rendered = withTimeoutOrNull(NATIVE_FRAME_TIMEOUT_MS) { firstFrame.await() }
            if (rendered == true) {
                displayFinished.await()
            } else if (rendered == null) {
                Log.d("Ads", "skip native_splash: no rendered ad after ${NATIVE_FRAME_TIMEOUT_MS}ms")
            }
        } finally {
            visibilityJob.cancel()
        }
    }

    private suspend fun awaitNativeFrame(container: FrameLayout) {
        val frame = CompletableDeferred<Unit>()
        val observer = container.viewTreeObserver
        val listener = ViewTreeObserver.OnPreDrawListener {
            val nativeView = container.children.filterIsInstance<NativeAdView>().firstOrNull()
            if (nativeView != null && nativeView.isShown && nativeView.width > 0 && nativeView.height > 0) {
                nativeView.formatNativeCallToAction()
                container.post { frame.complete(Unit) }
            }
            true
        }
        observer.addOnPreDrawListener(listener)
        try {
            frame.await()
        } finally {
            if (observer.isAlive) observer.removeOnPreDrawListener(listener)
        }
    }

    private fun nativeFits(
        activity: ComponentActivity,
        slot: FrameLayout,
        shimmer: View,
        availableHeight: Int,
        nativeLayout: Int,
    ): Boolean {
        val width = slot.width
        if (width <= 0 || availableHeight <= 0) return false
        val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val adLayout = activity.layoutInflater.inflate(
            nativeLayout,
            slot,
            false,
        )
        shimmer.measure(widthSpec, heightSpec)
        adLayout.measure(widthSpec, heightSpec)
        return maxOf(shimmer.measuredHeight, adLayout.measuredHeight) <= availableHeight
    }
}