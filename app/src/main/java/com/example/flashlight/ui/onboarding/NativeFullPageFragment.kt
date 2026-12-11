package com.example.flashlight.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.NativeAdBinder
import com.example.flashlight.databinding.ActivityNativeFullBinding
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NativeFullPageFragment : Fragment(R.layout.activity_native_full) {

    private var _binding: ActivityNativeFullBinding? = null
    private val binding get() = _binding!!

    private var canClose = false
    private var countdownJob: Job? = null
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
        _binding = ActivityNativeFullBinding.bind(view)

        // (1) Tránh status bar / navigation bar (Onboarding bật edge-to-edge)
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(view)

        // (2) Mượn quảng cáo từ Activity và hiển thị
        val ad = host.fullAdFor(placement)
        if (ad != null) {
            val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
            NativeAdBinder.bind(ad, adView)
            binding.adSlot.addView(adView)
            tvCountdown = adView.findViewById(R.id.tvCountdown)
            btnClose = adView.findViewById(R.id.btnClose)
            btnClose?.setOnClickListener { host.goNext() }
        } else {
            canClose = true     // không có ad (hiếm) → cho qua luôn
        }
    }

    // (3) Chỉ trang ĐANG HIỂN THỊ mới ở trạng thái RESUMED (ViewPager2 tự làm vậy)
    override fun onResume() {
        super.onResume()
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

    override fun onPause() {
        countdownJob?.cancel()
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
        binding.adSlot.removeAllViews()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_PLACEMENT = "placement"

        fun newInstance(placement: AdPlacement) = NativeFullPageFragment().apply {
            arguments = bundleOf(ARG_PLACEMENT to placement.name)
        }
    }
}