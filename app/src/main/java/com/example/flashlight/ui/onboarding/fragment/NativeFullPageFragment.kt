package com.example.flashlight.ui.onboarding.fragment

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.ads.admob.data.ContentAd
import com.ads.admob.helper.adnative.NativeAdConfig
import com.ads.admob.helper.adnative.NativeAdHelper
import com.ads.admob.helper.adnative.params.AdNativeState
import com.ads.admob.helper.adnative.params.NativeAdParam
import com.ads.admob.listener.NativeAdCallback
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.core.ads.utils.NativeLayout
import com.example.flashlight.core.ads.utils.formatNativeCallToAction
import com.example.flashlight.core.ads.utils.layout
import com.example.flashlight.core.ads.utils.shimmer
import com.example.flashlight.databinding.DialogNativeFullBinding
import com.example.flashlight.ui.ads.dialog.applyCloseStatusBarInset
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.example.flashlight.ui.onboarding.activity.OnboardingActivity

class NativeFullPageFragment : Fragment(R.layout.dialog_native_full) {

    private var _binding: DialogNativeFullBinding? = null
    private val binding get() = _binding!!

    private var canClose = false
    private var countdownJob: Job? = null
    private var skipJob: Job? = null
    private var onDemandHelper: NativeAdHelper? = null
    private var onDemandLoadJob: Job? = null
    private val isBackward: Boolean get() = requireArguments().containsKey(ARG_BACKWARD_DESTINATION)
    private val loadOnShow: Boolean get() = isBackward || requireArguments().getBoolean(ARG_FRESH_FORWARD)
    private val direction: String get() = if (isBackward) "backward" else "forward"
    private var adBound = false
    private var tvCountdown: android.widget.TextView? = null
    private var btnClose: android.widget.ImageView? = null

    private val placement: AdPlacement by lazy {
        val name = requireArguments().getString(ARG_PLACEMENT)
        AdPlacement.entries.first { it.name == name }
    }

    private val host: OnboardingActivity
        get() = requireActivity() as OnboardingActivity

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = DialogNativeFullBinding.bind(view)
        binding.applyCloseStatusBarInset()

        if (!loadOnShow) {
            adBound = NativeFullAds.bind(host, placement, binding.adContainer)
        }
        if (adBound || loadOnShow) {
            tvCountdown = binding.tvCountdown
            btnClose = binding.btnClose
            btnClose?.setOnClickListener { closePage("closed") }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isBackward && host.isForwardFullOnBackwardSwipe(placement)) {
            binding.adContainer.isVisible = false
            return
        }
        if (loadOnShow) {
            binding.adContainer.isVisible = true
            when {
                adBound -> startTimers()
                onDemandLoadJob == null -> loadAndShowNative()
                onDemandLoadJob?.isCompleted == true -> closePage("failed")
            }
            return
        }
        binding.adContainer.isVisible = adBound
        if (!adBound) {
            view?.post {
                if (isResumed) host.goNextFromFull(placement)
            }
            return
        }
        startTimers()
    }

    private fun startTimers() {
        skipJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(AdConfig.obdAutoSkipMs)
            closePage("closed (auto skip)")
        }

        val delayMs = AdConfig.closeDelayFullMs
        when {
            delayMs < 0 -> {
                tvCountdown?.isVisible = false
                btnClose?.isVisible = false
                host.setSwipeEnabled(true)
            }
            canClose || delayMs == 0L -> showClose()
            else -> {
                host.setSwipeEnabled(false)
                countdownJob = viewLifecycleOwner.lifecycleScope.launch {
                    var remainingMs = delayMs
                    while (remainingMs > 0) {
                        tvCountdown?.isVisible = true
                        tvCountdown?.text = ((remainingMs + 999) / 1000).toString()
                        val tickMs = (remainingMs - 1) % 1000 + 1
                        delay(tickMs)
                        remainingMs -= tickMs
                    }
                    showClose()
                }
            }
        }
    }

    private fun loadAndShowNative() {
        val activity = host
        if (!AdConfig.isFullAds || !AdConfig.canRequest(activity, placement)) {
            closePage("failed")
            return
        }

        val container = binding.adContainer
        val content = FrameLayout(activity)
        container.addView(content, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        val shimmer = layoutInflater.inflate(NativeLayout.FULL.shimmer(), container, false) as ShimmerFrameLayout
        container.addView(shimmer)

        val config = NativeAdConfig(
            idAds = placement.unitId,
            idAdsPriority = placement.priorityId,
            canShowAds = AdConfig.isPlacementEnabled(placement),
            canReloadAds = false,
            layoutId = NativeLayout.FULL.layout(),
            adPlacement = placement.key,
        )
        val helper = NativeAdHelper(activity, viewLifecycleOwner, config).apply {
            setNativeContentView(content)
            setShimmerLayoutView(shimmer)
            registerAdListener(object : OnDemandNativeCallback() {
                override fun onAdClicked() = AppOpenResume.skipNext()

                override fun onAdFailedToShow(adError: AdError) = closePage("failed")
            })
        }
        onDemandHelper = helper
        shimmer.isVisible = true
        Log.d("Ads", "obd $direction full: pair=$pairName start load")
        helper.requestAds(NativeAdParam.Request)

        onDemandLoadJob = viewLifecycleOwner.lifecycleScope.launch {
            var failedToLoad = false
            val nativeView = withTimeoutOrNull(OBD_FULL_LOAD_TIMEOUT_MS) {
                val state = helper.getAdNativeState().first {
                    it is AdNativeState.Loaded || it == AdNativeState.Fail || it == AdNativeState.Cancel
                }
                if (state !is AdNativeState.Loaded) {
                    failedToLoad = true
                    return@withTimeoutOrNull null
                }

                // Loaded báo dữ liệu đã về. Chờ helper gắn NativeAdView rồi mới chạy timer.
                var view = content.getChildAt(0) as? NativeAdView
                while (view?.isLaidOut != true) {
                    delay(16L)
                    view = content.getChildAt(0) as? NativeAdView
                }
                view
            }
            if (nativeView == null) {
                closePage(if (failedToLoad) "failed" else "timeout")
                return@launch
            }

            if (isBackward && !activity.markBackwardFullShown(placement)) return@launch
            nativeView.formatNativeCallToAction()
            NativeAdsUtils.styleFullNativeView(nativeView)
            adBound = true
            Log.d("Ads", "obd $direction full: pair=$pairName shown")
            if (isResumed) startTimers()
        }
    }

    private val pairName: String
        get() = placement.key.removePrefix("native_obd").removeSuffix("_full")

    private fun closePage(reason: String) {
        if (isBackward) {
            host.finishBackwardFull(placement, reason)
        } else {
            if (loadOnShow) Log.d("Ads", "obd forward full: pair=$pairName $reason")
            host.goNextFromFull(placement)
        }
    }

    override fun onPause() {
        countdownJob?.cancel()
        skipJob?.cancel()
        host.setSwipeEnabled(true)
        super.onPause()
    }

    private fun showClose() {
        canClose = true
        tvCountdown?.isVisible = false
        btnClose?.isVisible = true
        host.setSwipeEnabled(true)
    }

    override fun onDestroyView() {
        onDemandLoadJob?.cancel()
        onDemandLoadJob = null
        if (loadOnShow) {
            onDemandHelper?.apply {
                destroy()
                // SDK có thể trả ad sau khi view đã bị hủy.
                registerAdListener(ReleaseLateNativeAd)
            }
            onDemandHelper = null
            binding.adContainer.removeAllViews()
        } else {
            NativeFullAds.unbind(binding.adContainer)
        }
        tvCountdown = null
        btnClose = null
        canClose = false
        adBound = false
        _binding = null
        super.onDestroyView()
    }

    private open class OnDemandNativeCallback : NativeAdCallback {
        override fun onAdLoaded(data: ContentAd) = Unit
        override fun onAdFailedToLoad(loadAdError: LoadAdError) = Unit
        override fun onAdFailedToShow(adError: AdError) = Unit
        override fun onAdClicked() = Unit
        override fun onAdImpression() = Unit
        override fun populateNativeAd() = Unit
    }

    private object ReleaseLateNativeAd : OnDemandNativeCallback() {
        override fun onAdLoaded(data: ContentAd) = NativeAdsUtils.release(data)
    }

    companion object {
        private const val ARG_PLACEMENT = "placement"
        private const val ARG_BACKWARD_DESTINATION = "backward_destination"
        private const val ARG_FRESH_FORWARD = "fresh_forward"
        private const val OBD_FULL_LOAD_TIMEOUT_MS = 4_000L

        fun newInstance(
            placement: AdPlacement,
            backwardDestination: Int? = null,
            loadFreshOnShow: Boolean = false,
        ) =
            NativeFullPageFragment().apply {
                arguments = bundleOf(ARG_PLACEMENT to placement.name).apply {
                    if (backwardDestination != null) putInt(ARG_BACKWARD_DESTINATION, backwardDestination)
                    putBoolean(ARG_FRESH_FORWARD, loadFreshOnShow)
                }
            }
    }
}