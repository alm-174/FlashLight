package com.example.flashlight.ui.ads

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.NativeAdBinder
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.ActivityNativeFullBinding
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class NativeFullActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNativeFullBinding
    private var nativeAd: NativeAd? = null
    private var canClose = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // (1) Lấy quảng cáo trong kho. Không có thì đóng luôn
        val placement = intent.getStringExtra(EXTRA_PLACEMENT)
            ?.let { name -> AdPlacement.entries.firstOrNull { it.name == name } }
        val ad = placement?.let { AdsManager.takeNative(it) }
        if (placement == null || ad == null) {
            finish()
            return
        }
        nativeAd = ad

        // (2) Dựng giao diện
        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
        NativeAdBinder.bind(ad, adView)
        binding.adSlot.addView(adView)

        // (3) Nút X theo config
        setupClose(AdConfig.nativeFullCloseDelaySec)
        binding.btnClose.setOnClickListener { finish() }
        onBackPressedDispatcher.addCallback(this) {
            if (canClose) finish()
        }

        // (4) Load sẵn cho lần sau
        AdsManager.preloadNative(this, placement)
    }

    private fun setupClose(delaySec: Long) {
        when {
            delaySec < 0 -> {                    // -1: không có nút X, chỉ Back
                binding.tvCountdown.isVisible = false
                canClose = true
            }
            delaySec == 0L -> showCloseButton()   // 0: hiện X ngay
            else -> lifecycleScope.launch {       // N: đếm ngược N giây
                for (second in delaySec downTo 1) {
                    binding.tvCountdown.text = second.toString()
                    delay(1000)
                }
                showCloseButton()
            }
        }
    }

    private fun showCloseButton() {
        binding.tvCountdown.isVisible = false
        binding.btnClose.isVisible = true
        canClose = true
    }

    override fun onDestroy() {
        nativeAd?.destroy()
        nativeAd = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PLACEMENT = "extra_placement"

        /** Mở nếu kho đã có quảng cáo. Không có thì không làm gì */
        fun startIfReady(activity: Activity, placement: AdPlacement) {
            if (!AdsManager.hasNative(placement)) return
            activity.startActivity(
                Intent(activity, NativeFullActivity::class.java)
                    .putExtra(EXTRA_PLACEMENT, placement.name)
            )
        }
    }
}