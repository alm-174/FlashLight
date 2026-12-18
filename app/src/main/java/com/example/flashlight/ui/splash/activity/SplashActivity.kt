package com.example.flashlight.ui.splash.activity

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
import androidx.core.view.doOnLayout
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.data.PrivacyOptionsStore
import com.example.flashlight.data.settings.OnboardingStep
import com.example.flashlight.data.settings.SettingsRepository
import com.example.flashlight.databinding.ActivitySplashBinding
import com.example.flashlight.ui.ads.dialog.NativeFullDialog
import com.example.flashlight.ui.home.activity.HomeActivity
import com.example.flashlight.ui.language.activity.LanguageActivity
import com.example.flashlight.ui.onboarding.activity.OnboardingActivity
import com.example.flashlight.ui.permission.activity.PermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import android.view.View
import com.ads.admob.cmp.ConsentManager
import com.ads.admob.cmp.interfaces.OnConsentResponse
import com.example.flashlight.BuildConfig
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.RemoteConfigLoader
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.SplashAdsFlow
import com.google.android.ump.ConsentInformation
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull


@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var privacyOptionsStore: PrivacyOptionsStore

    private var progressJob: Job? = null


    private lateinit var binding: ActivitySplashBinding

    /** Thời điểm mở Splash, để đảm bảo hiện tối thiểu MIN_DURATION_MS */
    private val startedAt = SystemClock.elapsedRealtime()

    /** Đọc sẵn bước onboarding trong lúc quảng cáo chạy, để không phải chờ DataStore sau khi inter đóng */
    private var preloadedStep: OnboardingStep? = null
    private lateinit var nextIntent: Intent

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )


        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (supportFragmentManager.findFragmentByTag(NativeFullDialog.TAG) != null) {
            binding.root.visibility = View.INVISIBLE
            return
        }
        lifecycleScope.launch { preloadedStep = settingsRepository.onboardingStep.first() }
        applyBottomInsetToNative()
        fadeInBackground()

        startFakeProgress()

        lifecycleScope.launch {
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

    private fun applyBottomInsetToNative() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.nativeSplashSlot) { view, insets ->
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

        // Thư viện có thể gọi onResponse nhiều lần, chỉ xử lý lần đầu.
        var handled = false
        val response = object : OnConsentResponse {
            override fun onResponse(errorMessage: String?) {
                if (handled) return
                handled = true
                if (isFinishing || isDestroyed) return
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
                        prepareExit()
                        navigateNext(allowNativeFull = false)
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
            consentManager.initReleaseConsent(onConsentResponse = response)
        } else {
            consentManager.initReleaseConsent(onConsentResponse = response)
        }
    }

    private fun startSplashAds() {

        lifecycleScope.launch {
            val step = preloadedStep ?: settingsRepository.onboardingStep.first()
            if (step == OnboardingStep.LANGUAGE) {
                NativeAdsUtils.preload(
                    this@SplashActivity,
                    AdPlacement.NATIVE_LANGUAGE,
                )
            }
        }

        binding.nativeSplashSlot.doOnLayout {
            SplashAdsFlow.start(
                activity = this,
                nativeSlot = binding.nativeSplashSlot,
                availableNativeHeight = binding.tvProgress.top - binding.tvAppName.bottom,
                nativeContainer = binding.nativeSplashContainer,
                prepareExit = ::prepareExit,
                onInterShown = { binding.root.visibility = View.INVISIBLE },
                onDone = { interClosed -> navigateNext(allowNativeFull = interClosed) },
            )
        }
    }

    private suspend fun prepareExit() {
        val step = preloadedStep ?: settingsRepository.onboardingStep.first()
        nextIntent = intentFor(step)

        val elapsed = SystemClock.elapsedRealtime() - startedAt
        if (elapsed < MIN_DURATION_MS) delay(MIN_DURATION_MS - elapsed)

        withResumed { finishProgress() }
        delay(PROGRESS_COMPLETE_VISIBLE_MS)
        withResumed { Unit }
    }

    private fun navigateNext(allowNativeFull: Boolean) {
        if (isFinishing || isDestroyed) return

        if (allowNativeFull && NativeFullDialog.showIfReady(
                this, AdPlacement.NATIVE_FULL_SPLASH, destination = nextIntent, finishHost = true,
            )
        ) return

        startActivity(nextIntent)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        finish()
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

    private fun startFakeProgress() {
        progressJob = lifecycleScope.launch {
            var p = 0
            while (p < 90) {
                p += maxOf(1, (90 - p) / 10)          // càng gần 90 càng chậm
                updateSplashProgress(p)
                delay(150)
            }
        }
    }

    private fun finishProgress() {
        progressJob?.cancel()
        updateSplashProgress(100, animated = false)
        Log.d("Ads", "Splash progress = 100%")
    }

    private fun updateSplashProgress(p: Int, animated: Boolean = true) {
        binding.progressSplash.setProgressCompat(p, animated)
        binding.tvProgress.text = getString(R.string.percent_format, p)
    }

    private companion object {
        const val MIN_DURATION_MS = 1500L
        const val PROGRESS_COMPLETE_VISIBLE_MS = 200L
        const val BACKGROUND_FADE_MS = 300L

    }
}