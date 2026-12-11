package com.example.flashlight.ui.ads

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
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
    private lateinit var tvCountdown: TextView
    private lateinit var btnClose: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // (1) Lấy quảng cáo trong kho. Không có thì đóng luôn
        val placement = intent.getStringExtra(EXTRA_PLACEMENT)
            ?.let { name -> AdPlacement.entries.firstOrNull { it.name == name } }

        Log.d("Ads", "NativeFull show: ${placement?.key}")
        val ad = placement?.let { AdsManager.takeNative(this, it) }
        if (placement == null || ad == null) {
            finish()
            return
        }
        nativeAd = ad

        binding = ActivityNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.fitSystemBars()
        val adView = layoutInflater.inflate(R.layout.native_ad_full, binding.adSlot, false) as NativeAdView
        NativeAdBinder.bind(ad, adView)
        binding.adSlot.addView(adView)
        tvCountdown = adView.findViewById(R.id.tvCountdown)
        btnClose = adView.findViewById(R.id.btnClose)

        // (3) Nút X theo config
        val closeDelayMs = if (placement == AdPlacement.NATIVE_FULL_AFTER_INTER) {
            AdConfig.closeDelayAfterInterMs
        } else {
            AdConfig.closeDelayFullMs
        }
        setupClose(closeDelayMs)
        btnClose.setOnClickListener { finish() }
        onBackPressedDispatcher.addCallback(this) {
            if (canClose) finish()
        }

        // (4) Load sẵn cho lần sau
        AdsManager.preloadNative(this, placement)
    }

    private fun setupClose(delayMs: Long) {
        when {
            delayMs < 0 -> {
                tvCountdown.isVisible = false
                canClose = true
            }
            delayMs == 0L -> showCloseButton()
            else -> lifecycleScope.launch {
                var remainingMs = delayMs
                while (remainingMs > 0) {
                    tvCountdown.text = ((remainingMs + 999) / 1000).toString()
                    val tickMs = (remainingMs - 1) % 1000 + 1
                    delay(tickMs)
                    remainingMs -= tickMs
                }
                showCloseButton()
            }
        }
    }

    private fun showCloseButton() {
        tvCountdown.isVisible = false
        btnClose.isVisible = true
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
            if (!AdsManager.hasNative(activity, placement)) return
            activity.startActivity(
                Intent(activity, NativeFullActivity::class.java)
                    .putExtra(EXTRA_PLACEMENT, placement.name)
            )
        }

        /** Trả Intent nếu kho đã có quảng cáo, null nếu chưa (để gộp vào startActivities) */
        fun intentIfReady(context: Context, placement: AdPlacement): Intent? {
            if (!AdsManager.hasNative(context, placement)) return null
            return Intent(context, NativeFullActivity::class.java)
                .putExtra(EXTRA_PLACEMENT, placement.name)
        }
    }
}