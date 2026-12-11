package com.example.flashlight.ui.settings

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.ads.admob.cmp.ConsentManager
import com.example.flashlight.BuildConfig
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdsMode
import com.example.flashlight.core.ads.startOutsideApp
import com.example.flashlight.core.data.AdsModeStore
import com.example.flashlight.core.data.PrivacyOptionsStore
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivitySettingsBinding
import com.example.flashlight.databinding.ViewSettingsRowBinding
import com.example.flashlight.ui.language.LanguageActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    @Inject lateinit var privacyOptionsStore: PrivacyOptionsStore
    @Inject lateinit var adsModeStore: AdsModeStore

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()
        setupRows()
        setupClicks()
        setupDebugAdsMode()

        binding.rowPrivacy.root.isVisible = false

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                privacyOptionsStore.flow.collect { required ->
                    binding.rowPrivacy.root.isVisible = required
                }
            }
        }

        observeInternet(networkMonitor)
    }

    override fun onResume() {
        super.onResume()
        // Quay lại từ màn Language thì cập nhật tên ngôn ngữ
        binding.rowLanguage.tvValue.text = currentLanguageName()
    }

    private fun applyInsets() {
        val root = binding.rootSettings
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }
    }

    private fun setupRows() {
        binding.rowLanguage.bind(R.drawable.ic_language, R.string.settings_language)
        binding.rowLanguage.tvValue.isVisible = true
        binding.rowShare.bind(R.drawable.ic_share, R.string.settings_share)
        binding.rowRate.bind(R.drawable.ic_rate, R.string.settings_rate)
        binding.rowPrivacy.bind(R.drawable.ic_privacy, R.string.settings_privacy_options)
        binding.rowPolicy.bind(R.drawable.ic_policy, R.string.settings_policy)
    }

    /** Gán icon + tên cho một hàng. Hàm mở rộng nên gọi được thẳng trên binding của hàng. */
    private fun ViewSettingsRowBinding.bind(@DrawableRes icon: Int, @StringRes title: Int) {
        ivIcon.setImageResource(icon)
        tvTitle.setText(title)
    }

    private fun setupClicks() {
        binding.btnBack.setOnClickListener { finish() }
        binding.rowLanguage.root.setOnClickListener {
            startActivity(LanguageActivity.newIntent(this, fromSettings = true))
        }
        binding.rowShare.root.setOnClickListener {
            //shareApp()
        }
        binding.rowRate.root.setOnClickListener {
            // Không mở chồng 2 hộp nếu người dùng bấm nhanh 2 lần
            if (supportFragmentManager.findFragmentByTag(RateUsDialog.TAG) == null) {
                RateUsDialog().show(supportFragmentManager, RateUsDialog.TAG)
            }
        }
        binding.rowPrivacy.root.setOnClickListener {
            ConsentManager.getInstance(this).launchPrivacyForm { error ->
                error?.let { Log.w("Ads", "Privacy options: ${it.message}") }
            }
        }
    }

    private fun setupDebugAdsMode() {
        val row = binding.rowDebugAdsMode
        row.root.isVisible = BuildConfig.DEBUG
        if (!BuildConfig.DEBUG) return

        row.bind(R.drawable.ic_settings, R.string.settings_debug_ads_mode)
        row.tvValue.isVisible = true
        lifecycleScope.launch {
            row.tvValue.text = adsModeStore.current().name
        }
        row.root.setOnClickListener { showAdsModeDialog() }
    }

    private fun showAdsModeDialog() {
        val modes = AdsMode.entries
        val choices = (modes.map { it.name } + "SERVER_PAID").toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_debug_ads_mode)
            .setItems(choices) { _, index ->
                lifecycleScope.launch {
                    val mode = modes.getOrNull(index)
                    adsModeStore.update { mode ?: AdsMode.AUTO }

                    if (mode == null) {
                        FirebaseAnalytics.getInstance(this@SettingsActivity)
                            .setUserProperty("test_user", "paid")
                        FirebaseRemoteConfig.getInstance().fetchAndActivate()
                            .addOnCompleteListener(this@SettingsActivity) { task ->
                                if (!task.isSuccessful) {
                                    Log.w("Ads", "SERVER_PAID fetch failed", task.exception)
                                }
                                restartForAdsMode()
                            }
                    } else {
                        restartForAdsMode()
                    }
                }
            }
            .show()
    }

    private fun restartForAdsMode() {
        if (!BuildConfig.DEBUG) return
        val launcher = packageManager.getLaunchIntentForPackage(packageName)?.component ?: return
        startActivity(Intent.makeRestartActivityTask(launcher))
        Runtime.getRuntime().exit(0)
    }

    private fun currentLanguageName(): String {
        val locale = AppCompatDelegate.getApplicationLocales()[0] ?: Locale.getDefault()
        // Tên ngôn ngữ viết bằng chính ngôn ngữ đó: "Deutsch", "Tiếng Việt"...
        return locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
    }

    private fun shareApp() {
        val link = getString(R.string.play_store_web_url, packageName)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, getString(R.string.share_message, getString(R.string.splash_title), link))
        }
        startOutsideApp(Intent.createChooser(send, null))
    }

    private fun openUrl(url: String) {
        startOutsideApp(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}