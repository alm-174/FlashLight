package com.example.flashlight.ui.led.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.core.ads.utils.setupInterBackToHome
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.utils.BannerAdsUtils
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
import com.google.android.material.slider.Slider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.led.adapter.LedBackgroundAdapter
import com.example.flashlight.ui.led.util.LedBackgrounds
import com.example.flashlight.ui.led.util.LedConfig
import com.example.flashlight.ui.led.util.LedDirection
import com.example.flashlight.ui.led.util.LedEffect
import com.example.flashlight.ui.led.viewmodel.LedViewModel

@AndroidEntryPoint
class LedActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLedBinding
    private val viewModel: LedViewModel by viewModels()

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

        BannerAdsUtils.load(this, AdPlacement.BANNER_COLLAP_EDIT, binding.bannerContainer)

        binding.header.tvTitle.setText(R.string.led_title)
        setupInterBackToHome(binding.header.btnBack)
        binding.preview.clipToOutline = true
        binding.btnFullscreen.setOnClickListener {
            InterAdsUtils.loadAndShow(this, this, AdPlacement.INTER_PLAY) {
                startActivity(Intent(this, LedPlayActivity::class.java))
            }
        }

        binding.rvColors.setupPalette(paletteAdapter)
        backgroundAdapter = LedBackgroundAdapter(
            scope = lifecycleScope,
            onAddClick = {
                AppOpenResume.skipNext()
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
            lifecycleScope.launch { binding.etText.setText(viewModel.savedText().ifBlank { getString(R.string.led_text_default) }) }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.combine(viewModel.backgrounds) { c, b -> c to b }
                    .collect { (config, backgrounds) -> render(config, backgrounds) }
            }
        }

        observeInternet(networkMonitor)
    }

    private fun setupInputs() {
        binding.etText.doAfterTextChanged { editable ->
            val text = editable?.toString().orEmpty()
            binding.previewMarquee.text = text.ifBlank { getString(R.string.led_text_default) }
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
            if (binding.etText.text.isNullOrBlank()) {
                text = config.text.ifBlank { getString(R.string.led_text_default) }
            }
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

    private companion object {
        const val KEY_PICK_COLOR = "led_pick_color"
        const val DEFAULT_COLOR_COUNT = 6
        const val MAX_TOTAL_COLORS = 9
    }
}
