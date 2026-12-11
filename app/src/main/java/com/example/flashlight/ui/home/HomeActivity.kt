package com.example.flashlight.ui.home

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.DotGridDrawable
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivityHomeBinding
import com.example.flashlight.ui.alert.FlashAlertActivity
import com.example.flashlight.ui.camera.CameraActivity
import com.example.flashlight.ui.edge.EdgeLightingActivity
import com.example.flashlight.ui.flash.FlashActivity
import com.example.flashlight.ui.led.LedActivity
import com.example.flashlight.ui.led.LedPlayActivity
import com.example.flashlight.ui.screenlight.ScreenLightActivity
import com.example.flashlight.ui.settings.SettingsActivity
import com.example.flashlight.core.ads.AppOpenManager
import com.example.flashlight.core.ads.utils.InterAdsUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding

    @Inject lateinit var networkMonitor: NetworkMonitor



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (AdsInitializer.isReady) {
            AdsManager.loadNative(this, binding.nativeContainer, AdPlacement.NATIVE_CUSTOM)
            AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
            InterAdsUtils.preload(this, AdPlacement.INTER_HOME)
            AppOpenManager.preload()
            AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_AFTER_INTER)
        }

        applyInsets()
        setupViews()
        setupClicks()

        observeInternet(networkMonitor)



    }

    /** Cộng chiều cao thanh trạng thái / thanh điều hướng vào padding SẴN CÓ của nội dung. */
    private fun applyInsets() {
        val content = binding.contentHome
        val baseTop = content.paddingTop
        val baseBottom = content.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = baseTop + bars.top, bottom = baseBottom + bars.bottom)
            insets
        }
    }

    private fun setupViews() {
        binding.cardLed.clipToOutline = true
        binding.layoutMarquee.clipToOutline = true
        binding.btnScreenlightOpen.clipToOutline = true
        binding.btnEdgeOpen.clipToOutline = true
        binding.cardFlash.clipToOutline = true
        binding.cardAlert.clipToOutline = true
        binding.cardScreenlight.clipToOutline = true
        binding.cardEdge.clipToOutline = true

        binding.viewLedDots.background = DotGridDrawable(
            dotColor = getColor(R.color.home_led_dot),
            dotSize = resources.getDimension(R.dimen.home_led_dot_size),
            gapX = resources.getDimension(R.dimen.home_led_dot_gap_x),
            gapY = resources.getDimension(R.dimen.home_led_dot_gap_y)
        )

        // Chữ phát sáng: bóng không lệch (dx = dy = 0), cùng màu chữ
        binding.tvMarquee.setShadowLayer(
            resources.getDimension(R.dimen.home_marquee_glow), 0f, 0f,
            getColor(R.color.primary)
        )
        binding.tvMarquee.isSelected = true
    }


    private fun openWithInter(target: Class<out Activity>) {
        InterAdsUtils.show(this, AdPlacement.INTER_HOME, nativeFullAfter = true) {
            startActivity(Intent(this, target))
        }
    }

    private fun setupClicks() {
        binding.btnCamera.setOnClickListener {
            openWithInter(CameraActivity::class.java)
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }


        binding.cardLed.setOnClickListener { openWithInter(LedActivity::class.java) }

        binding.tvCustomText.setOnClickListener { openWithInter(LedActivity::class.java) }

        binding.btnPlayNow.setOnClickListener { openWithInter(LedPlayActivity::class.java) }

        binding.cardFlash.setOnClickListener { openWithInter(FlashActivity::class.java) }
        binding.btnExploreModes.setOnClickListener { openWithInter(FlashActivity::class.java) }

        binding.cardAlert.setOnClickListener { openWithInter(FlashAlertActivity::class.java) }
        binding.btnSetUpAlerts.setOnClickListener { openWithInter(FlashAlertActivity::class.java) }

        binding.cardScreenlight.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }
        binding.btnScreenlightOpen.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }
        binding.tvAdjust.setOnClickListener { openWithInter(ScreenLightActivity::class.java) }

        binding.cardEdge.setOnClickListener { openWithInter(EdgeLightingActivity::class.java) }
        binding.btnEdgeOpen.setOnClickListener { openWithInter(EdgeLightingActivity::class.java) }
    }

}