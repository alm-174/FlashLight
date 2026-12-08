package com.example.flashlight.ui.led

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.ColorPaletteAdapter
import com.example.flashlight.core.ui.DefaultPalette
import com.example.flashlight.core.ui.applyGlowThumb
import com.example.flashlight.core.ui.colorpicker.ColorPickerDialog
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.core.ui.setupPalette
import com.example.flashlight.databinding.ActivityLedBinding
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.material.slider.Slider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LedActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLedBinding
    private val viewModel: LedViewModel by viewModels()

    private var adView: AdView? = null

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    private val paletteAdapter = ColorPaletteAdapter(
        onAddClick = { ColorPickerDialog.show(supportFragmentManager, KEY_PICK_COLOR, viewModel.config.value.color) },
        onColorClick = { viewModel.selectColor(it) }
    )
    private lateinit var backgroundAdapter: LedBackgroundAdapter

    /** Photo Picker của hệ thống: không cần xin quyền đọc bộ nhớ. */
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importBackground(uri)
    }

    private val directionButtons by lazy {
        mapOf(
            LedDirection.RIGHT to binding.btnDirRight,
            LedDirection.LEFT to binding.btnDirLeft,
            LedDirection.DOWN to binding.btnDirDown,
            LedDirection.UP to binding.btnDirUp
        )
    }
    private val effectChips by lazy {
        mapOf(
            LedEffect.GLOW to binding.chipGlow,
            LedEffect.BLINK to binding.chipBlink,
            LedEffect.NEON to binding.chipNeon,
            LedEffect.FADE to binding.chipFade
        )
    }

    private var lastBackground: String? = "<none>"
    private var draggingSlider = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityLedBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootLed.fitSystemBars()

        AdsManager.loadNative(this, binding.adContainer, AdPlacement.NATIVE_CUSTOM)
        AdsManager.preloadInter(this, AdPlacement.INTER_BACK)

        binding.header.tvTitle.setText(R.string.led_title)
        binding.header.btnBack.setOnClickListener { finish() }
        binding.preview.clipToOutline = true
        binding.btnFullscreen.setOnClickListener {
            startActivity(Intent(this, LedPlayActivity::class.java))
        }

        binding.rvColors.setupPalette(paletteAdapter)
        backgroundAdapter = LedBackgroundAdapter(
            scope = lifecycleScope,
            onAddClick = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSelect = { viewModel.toggleBackground(it) }
        )
        binding.rvBackgrounds.adapter = backgroundAdapter

        setupInputs()

        supportFragmentManager.setFragmentResultListener(KEY_PICK_COLOR, this) { _, result ->
            viewModel.addColor(ColorPickerDialog.colorFrom(result))
        }

        // Chữ trong ô nhập chỉ gán 1 lần lúc mở màn (gán lại mỗi lần lưu sẽ làm nhảy con trỏ khi đang gõ)
        // (Xoay máy: EditText tự khôi phục chữ đang gõ nên chỉ gán khi mở màn lần đầu)
        if (savedInstanceState == null) {
            lifecycleScope.launch { binding.etText.setText(viewModel.savedText()) }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.combine(viewModel.backgrounds) { c, b -> c to b }
                    .collect { (config, backgrounds) -> render(config, backgrounds) }
            }
        }

        setupInlineBanner();

        observeInternet(networkMonitor)
    }

    private fun setupInputs() {
        binding.etText.doAfterTextChanged { editable ->
            val text = editable?.toString().orEmpty()
            binding.previewMarquee.text = text.ifBlank { LedConfig.DEFAULT_TEXT }
            viewModel.onTextChanged(text)
        }

        binding.sliderFontSize.addOnChangeListener { _, value, _ ->
            binding.tvFontSize.text = getString(R.string.led_font_size_value, value.toInt())
        }
        binding.sliderSpeed.addOnChangeListener { _, value, _ ->
            binding.tvSpeed.text = getString(R.string.ft_seconds, value.toInt().toString())
            binding.previewMarquee.durationMs = value.toLong() * 1000
        }
        val saveOnRelease = object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                draggingSlider = true
            }

            override fun onStopTrackingTouch(slider: Slider) {
                draggingSlider = false
                when (slider) {
                    binding.sliderFontSize -> viewModel.setFontSize(slider.value.toInt())
                    binding.sliderSpeed -> viewModel.setSpeed(slider.value.toInt())
                }
            }
        }
        binding.sliderFontSize.applyGlowThumb()
        binding.sliderSpeed.applyGlowThumb()
        binding.sliderFontSize.addOnSliderTouchListener(saveOnRelease)
        binding.sliderSpeed.addOnSliderTouchListener(saveOnRelease)

        directionButtons.forEach { (dir, button) -> button.setOnClickListener { viewModel.setDirection(dir) } }
        effectChips.forEach { (effect, chip) -> chip.setOnClickListener { viewModel.setEffect(effect) } }
    }

    private fun render(config: LedConfig, backgrounds: List<String>) {
        // Xem trước: cỡ chữ thu nhỏ một nửa cho vừa khung 192dp
        binding.previewMarquee.apply {
            if (binding.etText.text.isNullOrBlank()) text = config.text
            textColor = config.color
            direction = config.direction
            effect = config.effect
            durationMs = config.speedSec * 1000L
            setTextSizeSp((config.fontSize / 2f).coerceIn(16f, 48f))
        }

        if (!draggingSlider) {
            binding.sliderFontSize.value = config.fontSize.toFloat().coerceIn(16f, 160f)
            binding.sliderSpeed.value = config.speedSec.toFloat().coerceIn(1f, 10f)
            binding.tvFontSize.text = getString(R.string.led_font_size_value, config.fontSize)
            binding.tvSpeed.text = getString(R.string.ft_seconds, config.speedSec.toString())
        }

        directionButtons.forEach { (dir, button) -> button.isSelected = dir == config.direction }
        effectChips.forEach { (effect, chip) -> chip.isSelected = effect == config.effect }

        val defaultColors = DefaultPalette.colors.take(DEFAULT_COLOR_COUNT)
        val maxCustom = MAX_TOTAL_COLORS - defaultColors.size
        paletteAdapter.submit(defaultColors + config.customColors.take(maxCustom), selected = config.color)
        backgroundAdapter.submit(backgrounds, config.background)
        renderPreviewBackground(config.background)
    }

    /** Chỉ đọc lại ảnh khi đường dẫn thật sự đổi (render được gọi mỗi lần đổi bất kỳ cài đặt nào). */
    private fun renderPreviewBackground(path: String?) {
        if (path == lastBackground) return
        lastBackground = path
        if (path == null) {
            binding.ivPreviewBackground.setImageDrawable(null)
            binding.ivPreviewBackground.visibility = View.GONE
            return
        }
        lifecycleScope.launch {
            val bmp = LedBackgrounds.decode(this@LedActivity, path, binding.preview.width.coerceAtLeast(400))
            binding.ivPreviewBackground.setImageBitmap(bmp)
            binding.ivPreviewBackground.visibility = View.VISIBLE
        }
    }

    private fun setupInlineBanner() {
        val parent = binding.adContainer.parent as View
        parent.doOnLayout {
            // Bề rộng = bề rộng khối cha trừ padding 2 bên (đúng bằng bề rộng adContainer)
            val widthPx = it.width - it.paddingStart - it.paddingEnd
            val widthDp = (widthPx / resources.displayMetrics.density).toInt()

            val adView = AdView(this)
            adView.adUnitId = "ca-app-pub-3940256099942544/9214589741"          // banner THỬ
            // Banner cùng dòng, cao tối đa 250dp (hỏi mentor số này)
            adView.setAdSize(AdSize.getInlineAdaptiveBannerAdSize(widthDp, 250))

            adView.adListener = object : AdListener() {
                override fun onAdLoaded() {
                    binding.adContainer.isVisible = true      // có quảng cáo mới hiện khung
                    Log.d("ADS", "Banner LED: tải xong, cao ${adView.adSize?.height}dp")
                }
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    binding.adContainer.isVisible = false
                    Log.d("ADS", "Banner LED: lỗi ${adError.code} – ${adError.message}")
                }
            }

            this.adView = adView
            binding.adContainer.removeAllViews()
            binding.adContainer.addView(adView)
            adView.loadAd(AdRequest.Builder().build())
        }
    }

    private companion object {
        const val KEY_PICK_COLOR = "led_pick_color"
        const val DEFAULT_COLOR_COUNT = 6
        const val MAX_TOTAL_COLORS = 9
    }
}
