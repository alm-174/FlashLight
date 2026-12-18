package com.example.flashlight.ui.language.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.VerticalSpaceItemDecoration
import com.example.flashlight.core.ui.applySystemBarsPadding
import com.example.flashlight.core.ui.collectOn
import com.example.flashlight.core.ui.getStringForLocale
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.core.ui.startHandPulse
import com.example.flashlight.core.ui.stopHandPulse
import com.example.flashlight.databinding.ActivityLanguageBinding
import com.example.flashlight.ui.onboarding.activity.OnboardingActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import com.example.flashlight.ui.language.adapter.LanguageAdapter
import com.example.flashlight.ui.language.viewmodel.LanguageOption
import com.example.flashlight.ui.language.viewmodel.LanguageViewModel

@AndroidEntryPoint
class LanguageActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLanguageBinding
    private val viewModel: LanguageViewModel by viewModels()
    private lateinit var tvSave: TextView
    private var isNavigating = false

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    private val fromSettings by lazy { intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarsPadding()

        val placement = if (fromSettings) AdPlacement.NATIVE_ALL else AdPlacement.NATIVE_LANGUAGE
        NativeAdsUtils.bind(this, placement, binding.nativeContainer)

        setupTopBar()
        setupList()
        renderTexts(viewModel.selectedCode.value)
        observeInternet(networkMonitor)
    }

    private fun setupTopBar() {
        binding.topBar.btnBack.visibility = if (fromSettings) View.VISIBLE else View.INVISIBLE
        binding.topBar.btnBack.setOnClickListener { finish() }

        tvSave = TextView(this).apply {
            setTextAppearance(R.style.TextAppearance_App_Subhead)
            setTextColor(ContextCompat.getColor(context, R.color.primary))
            gravity = Gravity.CENTER
            val padX = resources.getDimensionPixelSize(R.dimen.space_16)
            setPadding(padX, 0, padX, 0)
            isVisible = false
            setOnClickListener { onSaveClicked() }
        }
        binding.topBar.endSlot.addView(
            tvSave,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun setupList() {
        val defaultLanguages = listOf(
            LanguageOption("vi", "Việt Nam", R.drawable.ic_flag_vi),
            LanguageOption("es", "Español", R.drawable.ic_flag_es),
            LanguageOption("hi", "हिन्दी", R.drawable.ic_flag_hi),
            LanguageOption("en", "English", R.drawable.ic_flag_en),
            LanguageOption("pt", "Português", R.drawable.ic_flag_pt),
            LanguageOption("ja", "日本語", R.drawable.ic_flag_ja),
            LanguageOption("de", "Deutsch", R.drawable.ic_flag_de),
            LanguageOption("ko", "한국어", R.drawable.ic_flag_ko),
            LanguageOption("fr", "Français", R.drawable.ic_flag_fr),
            LanguageOption("it", "Italiano", R.drawable.ic_flag_it),
            LanguageOption("in", "Indonesia", R.drawable.ic_flag_id)
        )

        val systemLocale = LocaleManagerCompat.getSystemLocales(this)[0]
        val deviceCode = codeFor(systemLocale, defaultLanguages)
        val languages = defaultLanguages.sortedByDescending { it.code == deviceCode }
        val handCode = deviceCode ?: "en"

        val appliedCode = if (fromSettings) {
            codeFor(AppCompatDelegate.getApplicationLocales()[0] ?: systemLocale, languages)
        } else {
            null
        }

        val adapter = LanguageAdapter(languages) { option ->
            viewModel.selectLanguage(option.code)
            if (!fromSettings && viewModel.markSelectReloaded()) {
                NativeAdsUtils.replace(
                    activity = this,
                    from = AdPlacement.NATIVE_LANGUAGE,
                    to = AdPlacement.NATIVE_LANGUAGE_SELECT,
                    container = binding.nativeContainer,
                )
            }

        }
        binding.rvLanguages.layoutManager = LinearLayoutManager(this)
        if (binding.rvLanguages.itemDecorationCount == 0) {
            val spacePx = resources.getDimensionPixelSize(R.dimen.list_item_gap)
            binding.rvLanguages.addItemDecoration(VerticalSpaceItemDecoration(spacePx))
        }
        binding.rvLanguages.adapter = adapter

        viewModel.selectedCode.collectOn(this) { code ->
            adapter.setSelectedCode(code ?: appliedCode)
            tvSave.isVisible = code != null
            renderTexts(code)
            updateHands(adapter, code, handCode)
        }
    }


    private fun updateHands(adapter: LanguageAdapter, code: String?, handCode: String) {
        when {
            fromSettings -> {
                adapter.handPosition = RecyclerView.NO_POSITION
                binding.ivHandSave.stopHandPulse()
            }
            code == null -> {
                adapter.handPosition = adapter.positionOf(handCode)
                binding.ivHandSave.stopHandPulse()
            }
            else -> {
                adapter.handPosition = RecyclerView.NO_POSITION
                binding.ivHandSave.startHandPulse()
            }
        }
    }


    private fun norm(code: String): String = when (val normalized = code.lowercase(Locale.ROOT)) {
        "id" -> "in"
        "he" -> "iw"
        "yi" -> "ji"
        else -> normalized
    }

    private fun codeFor(locale: Locale?, options: List<LanguageOption>): String? {
        locale ?: return null
        val lang = norm(locale.language)
        return options.firstOrNull { norm(it.code) == lang }?.code
    }

    private fun renderTexts(languageCode: String?) {
        val titleRes = if (fromSettings) R.string.language_choose_title else R.string.language_title
        val saveRes = R.string.common_save
        val backRes = R.string.common_back

        val (titleText, saveText, backText) = if (languageCode != null) {
            val locale = Locale.forLanguageTag(languageCode)
            Triple(
                getStringForLocale(titleRes, locale),
                getStringForLocale(saveRes, locale),
                getStringForLocale(backRes, locale)
            )
        } else {
            Triple(
                getString(titleRes),
                getString(saveRes),
                getString(backRes)
            )
        }

        binding.topBar.tvTitle.text = titleText
        tvSave.text = saveText
        binding.topBar.btnBack.contentDescription = backText
    }

    private fun onSaveClicked() {
        if (isNavigating) return
        val code = viewModel.selectedCode.value ?: return
        isNavigating = true
        binding.ivHandSave.stopHandPulse()
        if (fromSettings) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
            finish()
        } else {
            NativeAdsUtils.preload(this, AdPlacement.NATIVE_OBD1)
            NativeFullAds.preload(this, AdPlacement.NATIVE_OBD12_FULL)
            // Lưu bước xong TRƯỚC; rồi trong cùng 1 callback: đổi ngôn ngữ -> mở màn kế -> finish().
            // Activity đã finish() nên không bị tạo lại khi đổi locale (không load lại quảng cáo).
            viewModel.completeLanguageStep {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                startActivity(Intent(this, OnboardingActivity::class.java))
                finish()
            }
        }
    }

    override fun onDestroy() {
        binding.ivHandSave.stopHandPulse()
        binding.rvLanguages.adapter = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_FROM_SETTINGS = "extra_from_settings"

        fun newIntent(context: Context, fromSettings: Boolean = false): Intent =
            Intent(context, LanguageActivity::class.java)
                .putExtra(EXTRA_FROM_SETTINGS, fromSettings)
    }


}
