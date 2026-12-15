package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ads.admob.admob.AdmobFactory
import com.ads.admob.data.ContentAd
import com.ads.admob.listener.NativeAdCallback
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.formatNativeCallToAction
import com.example.flashlight.core.ui.applyBottomSystemBarsInset
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.NativeAdView

object NativeAdsUtils {
    private const val PRELOAD_EXPIRY_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private val preloads = mutableMapOf<AdPlacement, Request>()

    fun hasPreloaded(p: AdPlacement): Boolean = preloads[p]?.hasAd() == true

    internal fun takePreloaded(p: AdPlacement): ContentAd? {
        if (!hasPreloaded(p)) return null
        var ad: ContentAd? = null
        preloads.remove(p)?.consume { ad = it }
        return ad
    }

    internal fun render(
        activity: Activity,
        ad: ContentAd,
        layout: NativeLayout,
        container: FrameLayout,
    ): Boolean {
        if (layout == NativeLayout.FULL && !AdConfig.isFullAds) return false

        val host = FrameLayout(activity)
        AdmobFactory.INSTANCE.populateNativeAdView(
            activity, ad, layout.layout(), host, null, NativeCallback(),
        )
        val nativeView = host.getChildAt(0) as? NativeAdView ?: return false
        nativeView.formatNativeCallToAction()
        if (layout == NativeLayout.FULL) {
            nativeView.adChoicesView = nativeView.findViewById<AdChoicesView>(R.id.ad_choices)
            nativeView.mediaView?.setImageScaleType(ImageView.ScaleType.CENTER_CROP)
            nativeView.findViewById<ImageView>(R.id.ad_app_icon)?.clipToOutline = true
            // Native full tràn viền: thẻ thông tin ở đáy phải tự cộng chiều cao nav bar
            // (các màn chứa nó không padding, vì media cần tràn xuống tận đáy).
            nativeView.findViewById<View>(R.id.ad_bottom_card)?.applyBottomSystemBarsInset()
        }

        container.removeAllViews()
        container.addView(
            host,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                if (layout == NativeLayout.FULL) FrameLayout.LayoutParams.MATCH_PARENT
                else FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        container.isVisible = true
        return true
    }

    fun unbind(container: FrameLayout) {
        destroySlot(container)
    }
    private val slots = mutableMapOf<FrameLayout, Slot>()

    private class Slot(
        var placement: AdPlacement,
        val layout: NativeLayout,
        var shownAd: ContentAd? = null,
        var request: Request? = null,
        var removeObserver: (() -> Unit)? = null,
    )

    private class Request {
        private var result: ContentAd? = null
        private var completed = false
        private var discarded = false
        private var receiver: ((ContentAd?) -> Unit)? = null

        fun complete(ad: ContentAd?) {
            if (discarded || completed) {
                release(ad)
                return
            }

            completed = true
            val callback = receiver
            receiver = null
            if (callback == null) result = ad else callback(ad)
        }

        fun consume(callback: (ContentAd?) -> Unit) {
            if (completed) {
                val ad = result
                result = null
                callback(ad)
            } else {
                receiver = callback
            }
        }

        fun discard() {
            discarded = true
            receiver = null
            release(result)
            result = null
        }

        fun isDiscarded(): Boolean = discarded

        fun hasAd(): Boolean = !discarded && result != null

        fun failedToLoad(): Boolean = completed && result == null
    }

    fun preload(activity: Activity, p: AdPlacement) {
        if (p.layout == null || !canRequest(activity, p)) return
        val previous = preloads[p]
        if (previous != null && !previous.failedToLoad()) return
        previous?.discard()

        val request = Request()
        preloads[p] = request
        adFlow("preload bắt đầu ${p.key}")
        requestAd(activity.applicationContext, p, request)

        handler.postDelayed({
            if (preloads[p] === request) {
                preloads.remove(p)
                request.discard()
            }
        }, PRELOAD_EXPIRY_MS)
    }

    fun bind(
        activity: AppCompatActivity,
        p: AdPlacement,
        container: FrameLayout,
        layout: NativeLayout? = p.layout,
    ) {
        if (container in slots) return
        if (layout == null || !canRequest(activity, p)) {
            container.isVisible = false
            return
        }

        val slot = Slot(p, layout)
        slots[container] = slot

        val observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                destroySlot(container)
            }
        }
        activity.lifecycle.addObserver(observer)
        slot.removeObserver = { activity.lifecycle.removeObserver(observer) }

        loadIntoSlot(activity, p, container, slot)
    }

    fun replace(
        activity: AppCompatActivity,
        from: AdPlacement,
        to: AdPlacement,
        container: FrameLayout,
    ) {
        if (from == to || !canRequest(activity, to)) return

        val slot = slots[container]
        if (slot == null) {
            bind(activity, to, container, layout = from.layout ?: to.layout)
            return
        }

        if (slot.placement != from) return
        loadIntoSlot(activity, to, container, slot)
    }

    fun destroy(p: AdPlacement) {
        preloads.remove(p)?.discard()

        val containers = slots.filterValues { it.placement == p }.keys.toList()
        containers.forEach(::destroySlot)
    }

    private fun loadIntoSlot(
        activity: AppCompatActivity,
        placement: AdPlacement,
        container: FrameLayout,
        slot: Slot,
    ) {
        slot.request?.discard()

        if (slot.shownAd == null) {
            container.removeAllViews()
            activity.layoutInflater.inflate(slot.layout.shimmer(), container, true)
            container.isVisible = true
        }

        val cachedRequest = preloads.remove(placement)
        val request = cachedRequest ?: Request()
        slot.request = request

        request.consume { ad ->
            if (slots[container] !== slot || slot.request !== request) {
                release(ad)
                return@consume
            }

            slot.request = null

            if (ad == null || activity.isFinishing || activity.isDestroyed ||
                !canRequest(activity, placement)
            ) {
                release(ad)
                hideIfEmpty(container, slot)
                return@consume
            }

            if (!render(activity, ad, slot.layout, container)) {
                release(ad)
                hideIfEmpty(container, slot)
                return@consume
            }

            val oldAd = slot.shownAd
            slot.shownAd = ad
            slot.placement = placement
            release(oldAd)
        }

        if (cachedRequest == null) {
            requestAd(activity.applicationContext, placement, request)
        }
    }

    private fun requestAd(context: Context, placement: AdPlacement, request: Request) {
        val priorityId = placement.priorityId

        fun load(adId: String, fallbackId: String?) {
            AdmobFactory.INSTANCE.requestNativeAd(
                context,
                adId,
                placement.key,
                false,
                NativeCallback(
                    loaded = {
                        adFlow("native load xong ${placement.key}")
                        request.complete(it)
                    },
                    failed = {
                        adFlow("native load lỗi ${placement.key}")
                        if (fallbackId != null && !request.isDiscarded() &&
                            canRequest(context, placement)
                        ) {
                            load(fallbackId, fallbackId = null)
                        } else {
                            request.complete(null)
                        }
                    },
                ),
            )
        }

        load(priorityId ?: placement.unitId, if (priorityId == null) null else placement.unitId)
    }

    private fun canRequest(context: Context, placement: AdPlacement): Boolean =
        AdsInitializer.isReady && AdConfig.canRequest(context, placement)

    private fun hideIfEmpty(container: FrameLayout, slot: Slot) {
        if (slot.shownAd != null) return
        container.removeAllViews()
        container.isVisible = false
    }

    private fun destroySlot(container: FrameLayout) {
        val slot = slots.remove(container) ?: return
        slot.removeObserver?.invoke()
        slot.request?.discard()
        container.removeAllViews()
        container.isVisible = false
        release(slot.shownAd)
    }

    internal fun release(ad: ContentAd?) {
        (ad as? ContentAd.AdmobAd.ApNativeAd)?.nativeAd?.destroy()
    }

    private class NativeCallback(
        private val loaded: (ContentAd) -> Unit = {},
        private val failed: () -> Unit = {},
    ) : NativeAdCallback {
        override fun onAdLoaded(data: ContentAd) = loaded(data)
        override fun onAdFailedToLoad(loadAdError: LoadAdError) = failed()
        override fun onAdClicked() = AppOpenResume.skipNext()
        override fun onAdImpression() = Unit
        override fun onAdFailedToShow(adError: AdError) = Unit
        override fun populateNativeAd() = Unit
    }
}