package com.example.flashlight.ui.screenlight.activity

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.setupInterBackToHome
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.ColorPaletteAdapter
import com.example.flashlight.core.ui.DefaultPalette
import com.example.flashlight.core.ui.dpToPx
import com.example.flashlight.core.ui.applyGlowThumb
import com.example.flashlight.core.ui.colorpicker.ColorPickerDialog
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.core.ui.setupPalette
import com.example.flashlight.databinding.ActivityScreenLightBinding
import com.google.android.material.slider.Slider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.screenlight.util.ScreenLightConfig
import com.example.flashlight.ui.screenlight.viewmodel.ScreenLightViewModel

@AndroidEntryPoint
class ScreenLightActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScreenLightBinding
    private val viewModel: ScreenLightViewModel by viewModels()

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    private val paletteAdapter = ColorPaletteAdapter(
        onAddClick = { openColorPicker() },
        onColorClick = { viewModel.selectColor(it) }
    )

    /** Nền bo góc 20 của khung xem trước; chỉ đổi màu, không tạo lại mỗi lần. */
    private val previewBackground = GradientDrawable()

    /** Đang kéo thanh trượt → không để dữ liệu cũ từ DataStore giật nút về chỗ cũ. */
    private var draggingBrightness = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityScreenLightBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootScreenLight.fitSystemBars()

        NativeAdsUtils.bind(this, AdPlacement.NATIVE_FEATURE, binding.nativeContainer)

        binding.header.tvTitle.setText(R.string.screenlight_title)
        setupInterBackToHome(binding.header.btnBack)

        previewBackground.cornerRadius = dpToPx(20f)
        binding.preview.background = previewBackground
        binding.btnPlay.setOnClickListener {
            InterAdsUtils.loadAndShow(this, this, AdPlacement.INTER_PLAY) {
                startActivity(Intent(this, ScreenLightPlayActivity::class.java))
            }
        }

        binding.rvColors.setupPalette(paletteAdapter)
        setupBrightnessSlider()

        // Nhận màu từ hộp chọn màu (kể cả sau khi Activity được tạo lại)
        supportFragmentManager.setFragmentResultListener(KEY_PICK_COLOR, this) { _, result ->
            viewModel.addColor(ColorPickerDialog.colorFrom(result))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.collect(::render)
            }
        }

        observeInternet(networkMonitor)
    }

    private fun setupBrightnessSlider() {
        val slider = binding.sliderBrightness
        slider.applyGlowThumb()
        // Khi kéo: chỉ cập nhật chữ "80%". Thả tay mới lưu → không ghi DataStore hàng chục lần/giây.
        slider.addOnChangeListener { _, value, _ ->
            binding.tvBrightness.text = getString(R.string.ft_percent, value.toInt())
        }
        slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(s: Slider) {
                draggingBrightness = true
            }

            override fun onStopTrackingTouch(s: Slider) {
                draggingBrightness = false
                viewModel.setBrightness(s.value.toInt())
            }
        })
    }

    private fun render(config: ScreenLightConfig) {
        previewBackground.setColor(config.color)
        if (!draggingBrightness) {
            binding.tvBrightness.text = getString(R.string.ft_percent, config.brightness)
            binding.sliderBrightness.value = config.brightness.toFloat().coerceIn(5f, 100f)
        }
        paletteAdapter.submit(DefaultPalette.colors + config.customColors, selected = config.color)
    }

    private fun openColorPicker() {
        ColorPickerDialog.show(supportFragmentManager, KEY_PICK_COLOR, viewModel.config.value.color)
    }

    private companion object {
        const val KEY_PICK_COLOR = "screenlight_pick_color"
    }
}
