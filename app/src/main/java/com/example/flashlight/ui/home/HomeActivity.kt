package com.example.flashlight.ui.home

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
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding

    @Inject lateinit var networkMonitor: NetworkMonitor

    private var adView: AdView? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()
        setupViews()
        setupClicks()

        observeInternet(networkMonitor)

        setupBanner()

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

    private fun bannerWidthDp(): Int {
        val metrics = resources.displayMetrics
        return (metrics.widthPixels / metrics.density).toInt()   // pixel → dp
    }

    private fun setupBanner() {
        // Mục 2: tạo AdView
        val adView = AdView(this)
        adView.adUnitId = "ca-app-pub-3940256099942544/9214589741"
        // Mục 1: kích thước – biểu ngữ neo thích ứng CỠ LỚN, rộng bằng màn hình
        //adView.setAdSize(AdSize.getLargeAnchoredAdaptiveBannerAdSize(this, bannerWidthDp()))

        // SAU (thường, ~50–90dp) – đây là kích thước khi ĐÃ THU GỌN:
        adView.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, bannerWidthDp()))

        // Mục 6: gắn listener TRƯỚC khi tải
        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                binding.bannerContainer.isVisible = true
                Log.d("ADS", "Banner: tải xong")
            }
            override fun onAdFailedToLoad(adError: LoadAdError) {
                binding.bannerContainer.isVisible = false
                Log.d("ADS", "Banner: lỗi ${adError.code} – ${adError.message}")
            }
            override fun onAdImpression() { Log.d("ADS", "Banner: đã hiển thị") }
        }

        // Mục 2: bỏ vào khung chứa
        this.adView = adView
        binding.bannerContainer.removeAllViews()
        binding.bannerContainer.addView(adView)

//        adView.loadAd(AdRequest.Builder().build())

        // Mục 2: xin banner thu gọn, neo ở đáy
        val extras = Bundle().apply { putString("collapsible", "bottom") }
        val adRequest = AdRequest.Builder()
            .addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
            .build()
        adView.loadAd(adRequest)
    }

    private fun setupClicks() {
        binding.btnCamera.setOnClickListener {
            startActivity(Intent(this, CameraActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.btnPlayNow.setOnClickListener {
            startActivity(Intent(this, LedPlayActivity::class.java))
        }
        binding.tvCustomText.setOnClickListener {
            startActivity(Intent(this, LedActivity::class.java))
        }
        binding.btnExploreModes.setOnClickListener {
            startActivity(Intent(this, FlashActivity::class.java))
        }
        binding.btnSetUpAlerts.setOnClickListener {
            startActivity(Intent(this, FlashAlertActivity::class.java))
        }
        binding.btnScreenlightOpen.setOnClickListener {
            startActivity(Intent(this, ScreenLightActivity::class.java))
        }
        binding.tvAdjust.setOnClickListener {
            startActivity(Intent(this, ScreenLightActivity::class.java))
        }
        binding.btnEdgeOpen.setOnClickListener {
            startActivity(Intent(this, EdgeLightingActivity::class.java))
        }
    }

    override fun onPause() {
        adView?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        adView?.resume()
    }

    // Mục 5: giải phóng
    private fun destroyBanner() {
        (adView?.parent as? ViewGroup)?.removeView(adView)
        adView?.destroy()
        adView = null
    }

    override fun onDestroy() {
        destroyBanner()
        super.onDestroy()
    }
}