package com.example.flashlight.ui.edge

import android.os.Bundle
import android.widget.CompoundButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.flashlight.R
import com.example.flashlight.core.ui.ColorPaletteAdapter
import com.example.flashlight.core.ui.DefaultPalette
import com.example.flashlight.core.ui.applyGlowThumb
import com.example.flashlight.core.ui.colorpicker.ColorPickerDialog
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.core.ui.setupPalette
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityEdgeLightingBinding
import com.example.flashlight.databinding.ViewNotchOptionBinding
import com.google.android.material.slider.Slider
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@AndroidEntryPoint
class EdgeLightingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEdgeLightingBinding
    private val viewModel: EdgeLightingViewModel by viewModels()

    private val paletteAdapter = ColorPaletteAdapter(
        addIcon = R.drawable.ic_add,
        onAddClick = { openAddColor() },
        onColorClick = { }   // Edge dùng TẤT CẢ màu làm dải màu → bấm 1 màu không làm gì
    )

    private val categoryAdapter = EdgeCategoryAdapter { viewModel.selectCategory(it) }
    private val iconAdapter = EdgeIconAdapter { id ->
        // Đổi id drawable sang tên resource để lưu DataStore ổn định giữa các lần build.
        viewModel.toggleIcon(EdgeIconRes.nameOf(this, id))
    }


    private var draggingSlider = false

    private val enableListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        viewModel.setEnabled(checked)
    }


    private val runButtons: Map<TextView, RunStyle> by lazy {
        mapOf(
            binding.runNone to RunStyle.NONE,
            binding.runRotation to RunStyle.ROTATION,
            binding.runRun to RunStyle.RUN,
            binding.runRRun to RunStyle.R_RUN,
            binding.runCrawler to RunStyle.CRAWLER,
            binding.runRCrawler to RunStyle.R_CRAWLER,
            binding.runSnake to RunStyle.SNAKE,
            binding.runRSnake to RunStyle.R_SNAKE
        )
    }

    // Mỗi tai thỏ cần: ô bấm (box) để chọn + icon/chữ hiển thị cố định ngay từ đầu.
    private val notchOptions: Map<NotchStyle, Triple<ViewNotchOptionBinding, Int, Int>> by lazy {
        mapOf(
            NotchStyle.FULL to Triple(binding.notchFull, R.drawable.ic_notch_full, R.string.edge_notch_full),
            NotchStyle.WATER to Triple(binding.notchWater, R.drawable.ic_notch_water, R.string.edge_notch_water),
            NotchStyle.HOLE to Triple(binding.notchHole, R.drawable.ic_notch_hole, R.string.edge_notch_hole),
            NotchStyle.PILL to Triple(binding.notchPill, R.drawable.ic_notch_pill, R.string.edge_notch_pill)
        )
    }

    // 1 listener dùng chung cho cả 4 Slider: chỉ LƯU khi thả tay, tránh ghi DataStore hàng chục lần/giây.
    private val sliderTouchListener = object : Slider.OnSliderTouchListener {
        override fun onStartTrackingTouch(slider: Slider) {
            draggingSlider = true
        }

        override fun onStopTrackingTouch(slider: Slider) {
            draggingSlider = false
            when (slider) {
                binding.sliderTopRadius -> viewModel.setTopRadius(slider.value.toInt())
                binding.sliderBottomRadius -> viewModel.setBottomRadius(slider.value.toInt())
                binding.sliderWidth -> viewModel.setWidth(slider.value.toInt())
                binding.sliderColorSpeed -> viewModel.setColorSpeed(slider.value.toInt())
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityEdgeLightingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootEdge.fitSystemBars()

        binding.header.tvTitle.setText(R.string.edge_title)
        binding.header.btnBack.setOnClickListener { finish() }

        binding.rvColors.setupPalette(paletteAdapter)
        binding.btnEditColors.setOnClickListener { EditColorsDialog.show(supportFragmentManager) }

        supportFragmentManager.setFragmentResultListener(KEY_ADD_COLOR, this) { _, result ->
            viewModel.addColor(ColorPickerDialog.colorFrom(result))
        }

        binding.rvCategories.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategories.adapter = categoryAdapter
        binding.rvIcons.layoutManager = GridLayoutManager(this, 6)
        binding.rvIcons.isNestedScrollingEnabled = false
        binding.rvIcons.itemAnimator = null
        binding.rvIcons.adapter = iconAdapter

        runButtons.forEach { (view, style) -> view.setOnClickListener { viewModel.setRunStyle(style) } }
        notchOptions.forEach { (style, option) ->
            val (optionBinding, iconRes, stringRes) = option
            optionBinding.ivNotch.setImageResource(iconRes)
            optionBinding.tvNotch.setText(stringRes)
            optionBinding.box.setOnClickListener { viewModel.setNotch(style) }
        }

        setupSliders()
        binding.switchEnable.setOnCheckedChangeListener(enableListener)

        binding.btnApply.setOnClickListener {
            // Service/overlay làm ở giai đoạn 4, tạm báo cho biết nút đã bấm được.
            Toast.makeText(this, "Giai đoạn 4", Toast.LENGTH_SHORT).show()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.combine(viewModel.category) { c, cat -> c to cat }
                    .collect { (config, category) -> render(config, category) }
            }
        }
    }

    private fun setupSliders() {
        listOf(binding.sliderTopRadius, binding.sliderBottomRadius, binding.sliderWidth, binding.sliderColorSpeed)
            .forEach { slider ->
                slider.applyGlowThumb()
                slider.addOnChangeListener { _, _, fromUser -> if (fromUser) previewFromSliders() }
                slider.addOnSliderTouchListener(sliderTouchListener)
            }
    }

    // Chỉ cập nhật hình xem trước trong lúc kéo, KHÔNG lưu DataStore (lưu ở onStopTrackingTouch).
    private fun previewFromSliders() {
        val current = viewModel.config.value
        binding.edgePreview.setConfig(
            current.copy(
                topRadius = binding.sliderTopRadius.value.toInt(),
                bottomRadius = binding.sliderBottomRadius.value.toInt(),
                width = binding.sliderWidth.value.toInt(),
                colorSpeed = binding.sliderColorSpeed.value.toInt()
            )
        )
    }

    private fun render(config: EdgeConfig, category: EdgeIconCategory) {
        binding.switchEnable.setOnCheckedChangeListener(null)
        binding.switchEnable.isChecked = config.enabled
        binding.switchEnable.setOnCheckedChangeListener(enableListener)

        binding.edgePreview.isVisible = config.enabled
        binding.edgePreview.setConfig(config)
        paletteAdapter.submit(config.colors, selected = null)

        categoryAdapter.submit(category)
        val selectedId = EdgeIconRes.idOf(this, config.icon)
        iconAdapter.submitList(category.icons.map { it to (it == selectedId) })

        runButtons.forEach { (view, style) -> view.isSelected = style == config.runStyle }
        notchOptions.forEach { (style, option) -> option.first.box.isSelected = style == config.notch }

        if (!draggingSlider) {
            binding.sliderTopRadius.value = config.topRadius.toFloat().coerceIn(0f, 80f)
            binding.sliderBottomRadius.value = config.bottomRadius.toFloat().coerceIn(0f, 80f)
            binding.sliderWidth.value = config.width.toFloat().coerceIn(2f, 20f)
            binding.sliderColorSpeed.value = config.colorSpeed.toFloat().coerceIn(1f, 10f)
        }
    }

    private fun openAddColor() {
        ColorPickerDialog.show(
            supportFragmentManager,
            KEY_ADD_COLOR,
            DefaultPalette.colors.first(),
            title = R.string.edge_add_color_title,
            subtitle = R.string.edge_add_color_desc
        )
    }

    companion object {
        const val KEY_ADD_COLOR = "edge_add_color"
    }
}
