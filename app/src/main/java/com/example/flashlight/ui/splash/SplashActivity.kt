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
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.data.PrivacyOptionsStore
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
import javax.inject.Inject
import android.view.View
import com.ads.admob.cmp.ConsentManager
import com.ads.admob.cmp.interfaces.OnConsentResponse
import com.example.flashlight.BuildConfig
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.RemoteConfigLoader
import com.example.flashlight.core.data.AdsModeStore
import com.google.android.ump.ConsentInformation
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.withTimeoutOrNull


@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var privacyOptionsStore: PrivacyOptionsStore

    @Inject lateinit var adsModeStore: AdsModeStore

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

        lifecycleScope.launch {
            if (BuildConfig.DEBUG) {
                AdConfig.debugOverride = adsModeStore.current()
            }

            withTimeoutOrNull(2_000L) {
                RemoteConfigLoader.awaitInitialFetch()
            }

            val mode = if (AdConfig.isFullAds) "FULL" else "NORMAL"
            Log.d(
                "Ads",
                "ADS MODE = $mode (override=${AdConfig.debugOverride}), " +
                    "inter_home=${AdConfig.isPlacementEnabled(AdPlacement.INTER_HOME)}, " +
                    "intervalMs=${AdConfig.interIntervalMs}",
            )

            requestAdsConsent()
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

    private fun requestAdsConsent(){
        val consentManager = ConsentManager.getInstance(this)
        val consentInfo = UserMessagingPlatform.getConsentInformation(this)

        val response = object : OnConsentResponse {
            override fun onResponse(errorMessage: String?) {
                lifecycleScope.launch {
                    errorMessage?.let { Log.w("Ads", "UMP: $it") }

                    when (consentInfo.privacyOptionsRequirementStatus) {
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED ->
                            privacyOptionsStore.update { true }

                        ConsentInformation.PrivacyOptionsRequirementStatus.NOT_REQUIRED ->
                            privacyOptionsStore.update { false }

                        else -> Unit
                    }

                    if (!consentInfo.canRequestAds()) {
                        binding.bannerContainer.visibility = View.GONE
                        bannerResult.complete(false)
                        navigateNext(interShown = false)
                        return@launch
                    }

                    AdsInitializer.init(application) {
                        lifecycleScope.launch {
                            startSplashAds()
                        }
                    }
                }
            }

            override fun onPolicyRequired(isRequired: Boolean) {
                lifecycleScope.launch {
                    privacyOptionsStore.update { isRequired }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            consentManager.initReleaseConsent(response)//initDebugConsent(onConsentResponse = response)
        } else {
            consentManager.initReleaseConsent(response)
        }
    }

    private fun startSplashAds() {
        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_SPLASH) { loaded ->
            bannerResult.complete(loaded)
        }
        AdsManager.preloadNative(this, AdPlacement.NATIVE_FULL_SPLASH)

        lifecycleScope.launch {
            val bannerShown = withTimeoutOrNull(BANNER_WAIT_MS) {
                bannerResult.await()
            } ?: false

            Log.d("Ads", "Splash: banner shown = $bannerShown → bắt đầu inter")

            AdsManager.showInterOnSplash(
                activity = this@SplashActivity,
                placement = AdPlacement.INTER_SPLASH,
                timeoutMs = AdConfig.splashTimeoutMs,
            ) { shown ->
                navigateNext(interShown = shown)
            }
        }

    }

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