package com.example.flashlight.ui.edge.activity

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.widget.CompoundButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.startOutsideApp
import com.example.flashlight.core.ads.utils.BannerAdsUtils
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.core.ads.utils.setupInterBackToHome
import com.example.flashlight.core.ui.ColorPaletteAdapter
import com.example.flashlight.core.ui.DefaultPalette
import com.example.flashlight.core.ui.applyGlowThumb
import com.example.flashlight.core.ui.colorpicker.ColorPickerDialog
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.core.ui.setupPalette
import com.example.flashlight.databinding.ActivityEdgeLightingBinding
import com.example.flashlight.databinding.ViewNotchOptionBinding
import com.google.android.material.slider.Slider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.edge.adapter.EdgeCategoryAdapter
import com.example.flashlight.ui.edge.adapter.EdgeIconAdapter
import com.example.flashlight.ui.edge.dialog.DisplayModeDialog
import com.example.flashlight.ui.edge.dialog.EditColorsDialog
import com.example.flashlight.ui.edge.model.EdgeIconCategory
import com.example.flashlight.ui.edge.service.EdgeOverlayService
import com.example.flashlight.ui.edge.util.EdgeConfig
import com.example.flashlight.ui.edge.util.EdgeIconRes
import com.example.flashlight.ui.edge.util.EdgePreviewState
import com.example.flashlight.ui.edge.util.NotchStyle
import com.example.flashlight.ui.edge.util.RunStyle
import com.example.flashlight.ui.edge.viewmodel.EdgeLightingViewModel

@AndroidEntryPoint
class EdgeLightingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEdgeLightingBinding
    private val viewModel: EdgeLightingViewModel by viewModels()

    @Inject
    lateinit var previewState: EdgePreviewState

    private var pendingOverlayStart = false

    private val paletteAdapter = ColorPaletteAdapter(
        addIcon = R.drawable.ic_add,
        addIconTint = R.color.white,
        onAddClick = { openAddColor() },
        onColorClick = { }   // Edge dùng TẤT CẢ màu làm dải màu → bấm 1 màu không làm gì
    )

    private val categoryAdapter = EdgeCategoryAdapter { viewModel.selectCategory(it) }
    private val iconAdapter = EdgeIconAdapter(::selectBorderIcon)

    private var draggingSlider = false
    private var currentCategory: EdgeIconCategory? = null

    private val enableListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        lifecycleScope.launch {
            viewModel.setEnabled(checked).join()
            // Chỉ cần có ít nhất 1 chế độ được chọn là bật Service (Service tự kiểm tra nơi hiển thị).
            if (checked) {
                if (viewModel.config.value.displayModes.isNotEmpty()) startOverlayIfAllowed()
            } else {
                EdgeOverlayService.stop(this@EdgeLightingActivity)
            }
        }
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

        BannerAdsUtils.load(this, AdPlacement.BANNER_COLLAP_EDIT, binding.bannerContainer)

        binding.header.tvTitle.setText(R.string.edge_title)
        setupInterBackToHome(binding.header.btnBack)

        pendingOverlayStart = savedInstanceState?.getBoolean(KEY_PENDING_OVERLAY, false) ?: false

        binding.rvColors.setupPalette(paletteAdapter)
        binding.btnEditColors.setOnClickListener { EditColorsDialog.show(supportFragmentManager) }

        supportFragmentManager.setFragmentResultListener(KEY_ADD_COLOR, this) { _, result ->
            viewModel.addColor(ColorPickerDialog.colorFrom(result))
        }

        supportFragmentManager.setFragmentResultListener(
            DisplayModeDialog.REQUEST_KEY,
            this,
        ) { _, result ->
            val modes = DisplayModeDialog.modesFrom(result)
            if (modes.isNotEmpty()) {
                startActivity(
                    Intent(this, EdgeSetWallpaperActivity::class.java)
                        .putStringArrayListExtra(
                            EdgeSetWallpaperActivity.EXTRA_MODES,
                            ArrayList(modes.map { it.name }),
                        ),
                )
            }
        }

        binding.rvCategories.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvCategories.adapter = categoryAdapter
        binding.rvIcons.layoutManager = GridLayoutManager(this, ICON_SPAN_COUNT)
        binding.rvIcons.itemAnimator = null
        binding.rvIcons.adapter = iconAdapter
        binding.rvIcons.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_DOWN &&
                    (rv.canScrollVertically(-1) || rv.canScrollVertically(1))
                ) {
                    // Ngăn NestedScrollView cướp cử chỉ vuốt dọc khi lưới icon vẫn còn dòng để cuộn.
                    rv.parent.requestDisallowInterceptTouchEvent(true)
                }
                return false
            }
        })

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
            InterAdsUtils.loadAndShow(this, this, AdPlacement.INTER_APPLY) {
                showDisplayModeDialog()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.combine(viewModel.category) { c, cat -> c to cat }
                    .collect { (config, category) -> render(config, category) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Báo cho Service tạm ẩn lớp overlay trong lúc người dùng đang xem trước ngay tại màn này.
        previewState.onPreviewStarted()
    }

    override fun onStop() {
        previewState.onPreviewStopped()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PENDING_OVERLAY, pendingOverlayStart)
    }

    override fun onResume() {
        super.onResume()
        if (pendingOverlayStart && Settings.canDrawOverlays(this)) {
            EdgeOverlayService.start(this)
        }
        pendingOverlayStart = false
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
        updateIconsGridHeight(category.icons.size)
        val categoryChanged = currentCategory != category
        currentCategory = category
        val selectedId = EdgeIconRes.idOf(this, config.icon)
        iconAdapter.submitList(category.icons.map { it to (it == selectedId) }) {
            if (categoryChanged) binding.rvIcons.scrollToPosition(0)
        }

        runButtons.forEach { (view, style) -> view.isSelected = style == config.runStyle }
        notchOptions.forEach { (style, option) ->
            val selected = style == config.notch
            option.first.box.isSelected = selected
            val iconColor = ContextCompat.getColor(
                this,
                if (selected) R.color.black else R.color.text_secondary
            )
            ImageViewCompat.setImageTintList(
                option.first.ivNotch,
                ColorStateList.valueOf(iconColor)
            )
        }

        if (!draggingSlider) {
            binding.sliderTopRadius.value = config.topRadius.toFloat().coerceIn(0f, 80f)
            binding.sliderBottomRadius.value = config.bottomRadius.toFloat().coerceIn(0f, 80f)
            binding.sliderWidth.value = config.width.toFloat().coerceIn(2f, 20f)
            binding.sliderColorSpeed.value = config.colorSpeed.toFloat().coerceIn(1f, 10f)
        }
    }

    private fun startOverlayIfAllowed() {
        if (Settings.canDrawOverlays(this)) {
            EdgeOverlayService.start(this)
        } else {
            Toast.makeText(this, R.string.edge_overlay_permission, Toast.LENGTH_LONG).show()
            pendingOverlayStart = true
            startOutsideApp(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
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

    // Giới hạn lưới icon tối đa 6 dòng; các dòng còn lại cuộn dọc ngay bên trong rvIcons.
    private fun updateIconsGridHeight(itemCount: Int) {
        val rows = ((itemCount + ICON_SPAN_COUNT - 1) / ICON_SPAN_COUNT).coerceAtMost(MAX_ICON_ROWS)
        val rowHeightPx = resources.getDimensionPixelSize(R.dimen.edge_icon_row_height)
        val targetHeight = rows * rowHeightPx
        val lp = binding.rvIcons.layoutParams
        if (lp.height != targetHeight) {
            lp.height = targetHeight
            binding.rvIcons.layoutParams = lp
        }
    }

    private fun showDisplayModeDialog() {
        val manager = supportFragmentManager
        if (manager.isStateSaved || manager.findFragmentByTag(DisplayModeDialog.TAG) != null) return
        DisplayModeDialog.newInstance(viewModel.config.value.displayModes)
            .showNow(manager, DisplayModeDialog.TAG)
    }

    private fun selectBorderIcon(iconRes: Int) {
        // Đổi id drawable sang tên resource để lưu DataStore ổn định giữa các lần build.
        viewModel.toggleIcon(EdgeIconRes.nameOf(this, iconRes))
    }

    companion object {
        const val KEY_ADD_COLOR = "edge_add_color"
        private const val KEY_PENDING_OVERLAY = "pending_overlay_start"
        private const val ICON_SPAN_COUNT = 6
        private const val MAX_ICON_ROWS = 6
    }
}