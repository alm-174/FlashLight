package com.example.flashlight.ui.splash

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.data.settings.OnboardingStep
import com.example.flashlight.data.settings.SettingsRepository
import com.example.flashlight.databinding.ActivitySplashBinding
import com.example.flashlight.ui.ads.NativeFullActivity
import com.example.flashlight.ui.home.HomeActivity
import com.example.flashlight.ui.language.LanguageActivity
import com.example.flashlight.ui.nointernet.NoInternetActivity
import com.example.flashlight.ui.onboarding.OnboardingActivity
import com.example.flashlight.ui.permission.PermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var networkMonitor: NetworkMonitor

    private lateinit var binding: ActivitySplashBinding

    /** Thời điểm mở Splash, để đảm bảo hiện tối thiểu MIN_DURATION_MS */
    private val startedAt = SystemClock.elapsedRealtime()

    /** Đọc sẵn bước onboarding trong lúc quảng cáo chạy, để không phải chờ DataStore sau khi inter đóng */
    private var preloadedStep: OnboardingStep? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // (1) Mất mạng → màn No Internet, KHÔNG làm gì với quảng cáo
        if (!networkMonitor.isOnlineNow()) {
            startActivity(Intent(this, NoInternetActivity::class.java))
            finish()
            return
        }

        // (2) Tạo giao diện TRƯỚC khi đụng tới binding
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        lifecycleScope.launch { preloadedStep = settingsRepository.onboardingStep.first() }
        applyBottomInsetToBanner()
        fadeInBackground()

        // (3) Luồng quảng cáo DUY NHẤT → xong mới chuyển màn
        AdsManager.initOnce(this) {
            AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_SPLASH)
            AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_SPLASH)

            AdsManager.showInterOnSplash(
                activity = this,
                placement = AdPlacement.INTER_SPLASH,
                timeoutMs = AdConfig.splashTimeoutMs,
            ) { shown ->
                navigateNext(interShown = shown)
            }
        }
    }

    /** Đẩy banner lên trên thanh điều hướng (edge-to-edge) */
    private fun applyBottomInsetToBanner() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.bannerContainer) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = bars.bottom)
            insets
        }
    }

    private fun fadeInBackground() {
        binding.ivBackground.alpha = 0f
        binding.ivBackground.animate()
            .alpha(1f)
            .setDuration(BACKGROUND_FADE_MS)
            .start()
    }

    /** Chạy đúng 1 lần, sau khi quảng cáo Splash kết thúc (hiện xong / lỗi / timeout) */
    private fun navigateNext(interShown: Boolean) {
        lifecycleScope.launch {
            val step = preloadedStep ?: settingsRepository.onboardingStep.first()

            // Đảm bảo Splash hiện tối thiểu MIN_DURATION_MS
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            if (elapsed < MIN_DURATION_MS) delay(MIN_DURATION_MS - elapsed)

            // Chỉ chuyển màn khi Activity đang hiển thị (người dùng ra nền thì đợi họ quay lại)
            withStarted {
                val intents = mutableListOf(intentFor(step))
                if (interShown) {
                    NativeFullActivity.intentIfReady(this@SplashActivity, AdPlacement.NATIVE_FULL_SPLASH)
                        ?.let { intents.add(it) }
                }
                startActivities(intents.toTypedArray())
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
                finish()
            }
        }
    }

    private fun intentFor(step: OnboardingStep): Intent {
        val target = when (step) {
            OnboardingStep.LANGUAGE -> LanguageActivity::class.java
            OnboardingStep.INTRO -> OnboardingActivity::class.java
            OnboardingStep.PERMISSION -> PermissionActivity::class.java
            OnboardingStep.DONE -> HomeActivity::class.java
        }
        return Intent(this, target)
    }

    private companion object {
        const val MIN_DURATION_MS = 1500L      // hỏi người hướng dẫn thời gian chuẩn của công ty
        const val BACKGROUND_FADE_MS = 300L
    }
}