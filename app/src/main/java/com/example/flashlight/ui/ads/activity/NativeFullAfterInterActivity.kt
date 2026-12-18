package com.example.flashlight.ui.ads.activity

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.ads.admob.data.ContentAd
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.core.ads.utils.NativeLayout
import com.example.flashlight.databinding.DialogNativeFullBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.flashlight.ui.ads.dialog.applyCloseStatusBarInset


class NativeFullAfterInterActivity : AppCompatActivity() {

    private var canClose = false
    private var closed = false
    private var destination: Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        AppOpenResume.blockedByScreen = true

        val binding = DialogNativeFullBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.applyCloseStatusBarInset()

        destination = IntentCompat.getParcelableExtra(intent, EXTRA_DESTINATION, Intent::class.java)
        onBackPressedDispatcher.addCallback(this) { if (canClose) close() }

        val placement = AdPlacement.NATIVE_FULL_AFTER_INTER
        val ad = NativeFullHolder.ad
        // Holder rỗng (process bị kill rồi khôi phục) hoặc không render được → đi thẳng màn tiếp theo.
        if (ad == null || !AdConfig.canRequest(this, placement) ||
            !NativeAdsUtils.render(this, ad, NativeLayout.FULL, binding.adContainer)
        ) {
            close()
            return
        }

        val delayMs = AdConfig.closeDelayAfterInterMs
        if (delayMs < 0L) {
            canClose = true
            return
        }

        val closeAt = NativeFullHolder.closeAtMs ?: (SystemClock.elapsedRealtime() + delayMs).also {
            NativeFullHolder.closeAtMs = it
        }
        lifecycleScope.launch {
            var remainingMs = closeAt - SystemClock.elapsedRealtime()
            while (remainingMs > 0L) {
                binding.tvCountdown.isVisible = true
                binding.tvCountdown.text = ((remainingMs + 999) / 1_000).toString()
                delay((remainingMs - 1) % 1_000 + 1)
                remainingMs = closeAt - SystemClock.elapsedRealtime()
            }
            binding.tvCountdown.isVisible = false
            binding.btnClose.isVisible = true
            canClose = true
        }
        binding.btnClose.setOnClickListener { if (canClose) close() }
    }

    private fun close() {
        if (closed) return
        closed = true
        destination?.let { startActivity(it) }
        finish()
        disableTransition()
    }

    override fun onDestroy() {
        // Xoay màn hình: giữ native trong holder cho instance mới.
        if (!isChangingConfigurations) {
            NativeFullHolder.clear()
            AppOpenResume.blockedByScreen = false
        }
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_DESTINATION = "destination"


        fun launchIfReady(
            host: Activity,
            destination: Intent?,
            finishHost: Boolean,
        ): Boolean {
            val placement = AdPlacement.NATIVE_FULL_AFTER_INTER
            if (host.isFinishing || host.isDestroyed || !NativeFullAds.isReady(host, placement)) return false
            val ad = NativeFullAds.take(host, placement) ?: return false

            NativeFullHolder.put(ad)
            AppOpenResume.blockedByScreen = true
            host.startActivity(
                Intent(host, NativeFullAfterInterActivity::class.java)
                    .putExtra(EXTRA_DESTINATION, destination),
            )
            if (finishHost) host.finish()
            host.disableTransition()
            return true
        }
    }
}

@Suppress("DEPRECATION")
private fun Activity.disableTransition() {
    if (Build.VERSION.SDK_INT >= 34) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
        overridePendingTransition(0, 0)
    }
}


private object NativeFullHolder {
    var ad: ContentAd? = null
        private set

    var closeAtMs: Long? = null

    fun put(newAd: ContentAd) {
        clear()
        ad = newAd
    }

    fun clear() {
        NativeAdsUtils.release(ad)
        ad = null
        closeAtMs = null
    }
}
