package com.example.flashlight.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.databinding.DialogNativeFullBinding
import com.example.flashlight.ui.ads.applyCloseStatusBarInset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NativeFullPageFragment : Fragment(R.layout.dialog_native_full) {

    private var _binding: DialogNativeFullBinding? = null
    private val binding get() = _binding!!

    private var canClose = false
    private var countdownJob: Job? = null
    private var skipJob: Job? = null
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

        adBound = NativeFullAds.bind(host, placement, binding.adContainer)
        if (adBound) {
            tvCountdown = binding.tvCountdown
            btnClose = binding.btnClose
            btnClose?.setOnClickListener { host.goNextFromFull(placement) }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!adBound) {
            view?.post {
                if (isResumed) host.goNextFromFull(placement)
            }
            return
        }
        skipJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(AdConfig.obdAutoSkipMs)
            host.goNextFromFull(placement)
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
        NativeFullAds.unbind(binding.adContainer)
        tvCountdown = null
        btnClose = null
        canClose = false
        adBound = false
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