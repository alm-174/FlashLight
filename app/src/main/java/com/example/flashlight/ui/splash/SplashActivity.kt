package com.example.flashlight.ui.splash

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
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
import com.example.flashlight.core.ads.ConsentManager
import com.example.flashlight.data.settings.OnboardingStep
import com.example.flashlight.data.settings.SettingsRepository
import com.example.flashlight.databinding.ActivitySplashBinding
import com.example.flashlight.ui.ads.NativeFullActivity
import com.example.flashlight.ui.home.HomeActivity
import com.example.flashlight.ui.language.LanguageActivity
import com.example.flashlight.ui.onboarding.OnboardingActivity
import com.example.flashlight.ui.permission.PermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    private val bannerResult = CompletableDeferred<Boolean>()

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

        // (2) Tạo giao diện TRƯỚC khi đụng tới binding
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        lifecycleScope.launch { preloadedStep = settingsRepository.onboardingStep.first() }
        applyBottomInsetToBanner()
        fadeInBackground()

        ConsentManager.gather(this) { canRequestAds ->
            if (!canRequestAds) {
                binding.bannerContainer.visibility = android.view.View.GONE
                bannerResult.complete(false)        // không có banner (Phần 2)
                navigateNext(interShown = false)    // vào app luôn, không quảng cáo
                return@gather
            }
            // (3) Luồng quảng cáo DUY NHẤT → xong mới chuyển màn
            AdsManager.initOnce(this) {
                AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_SPLASH) { loaded ->
                    bannerResult.complete(loaded)
                }
                AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_SPLASH)

                lifecycleScope.launch {
                    // (1) Chờ banner hiện xong (hoặc lỗi / quá BANNER_WAIT_MS)
                    val bannerShown = withTimeoutOrNull(BANNER_WAIT_MS) { bannerResult.await() } ?: false
                    Log.d("Ads", "Splash: banner shown = $bannerShown → bắt đầu inter")

                    // (2) Banner xong rồi mới tới inter
                    AdsManager.showInterOnSplash(
                        activity = this@SplashActivity,
                        placement = AdPlacement.INTER_SPLASH,
                        timeoutMs = AdConfig.splashTimeoutMs,
                    ) { shown ->
                        navigateNext(interShown = shown)     // (3) inter đóng → chuyển màn NGAY
                    }
                }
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

            val elapsed = SystemClock.elapsedRealtime() - startedAt
            if (elapsed < MIN_DURATION_MS) delay(MIN_DURATION_MS - elapsed)

            withStarted {
                val intents = buildList {
                    add(intentFor(step))
                    if (interShown) {
                        NativeFullActivity.intentIfReady(
                            this@SplashActivity, AdPlacement.NATIVE_FULL_SPLASH
                        )?.let { add(it) }
                    }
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

        const val BANNER_WAIT_MS = 10_000L
        const val BANNER_MIN_VISIBLE_MS = 1_000L
    }
}