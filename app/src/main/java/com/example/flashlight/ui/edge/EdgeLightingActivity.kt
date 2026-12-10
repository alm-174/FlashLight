package com.example.flashlight.ui.edge

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.CompoundButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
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
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.startOutsideApp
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

@AndroidEntryPoint
class EdgeLightingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEdgeLightingBinding
    private val viewModel: EdgeLightingViewModel by viewModels()

    @Inject
    lateinit var previewState: EdgePreviewState

    @Inject
    lateinit var placeDetector: EdgePlaceDetector

    private var pendingOverlayStart = false
    private var pendingUsageAccess = false

    private val paletteAdapter = ColorPaletteAdapter(
        addIcon = R.drawable.ic_add,
        addIconTint = R.color.white,
        onAddClick = { openAddColor() },
        onColorClick = { }   // Edge dùng TẤT CẢ màu làm dải màu → bấm 1 màu không làm gì
    )

    private val categoryAdapter = EdgeCategoryAdapter { viewModel.selectCategory(it) }
    private val iconAdapter = EdgeIconAdapter { iconId, position -> onBorderIconClick(iconId, position) }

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

    private data class RunOption(val name: String, val view: TextView, val badge: View)

    // Run style khóa từ mục thứ 3 (None, Rotation miễn phí); mỗi mục khóa có 1 badge riêng trong XML.
    private val lockedRunOptions by lazy {
        listOf(
            RunOption("run", binding.runRun, binding.badgeRunRun.root),
            RunOption("r_run", binding.runRRun, binding.badgeRunRRun.root),
            RunOption("crawler", binding.runCrawler, binding.badgeRunCrawler.root),
            RunOption("r_crawler", binding.runRCrawler, binding.badgeRunRCrawler.root),
            RunOption("snake", binding.runSnake, binding.badgeRunSnake.root),
            RunOption("r_snake", binding.runRSnake, binding.badgeRunRSnake.root),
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


        // gọi rewward ads
        val rewardOn = AdsManager.canRequest(this, AdPlacement.REWARD_FUNCTION)
        iconAdapter.rewardOn = rewardOn
        binding.tvAdBadge.isVisible = rewardOn
        if (rewardOn) AdsManager.preloadRewarded(this, AdPlacement.REWARD_FUNCTION)
        binding.rootEdge.fitSystemBars()

        AdsManager.loadNativeCollapse(
            activity = this,
            wrapper = binding.collapseWrapper,
            slot = binding.collapseSlot,
            closeButton = binding.btnCloseCollapse,
            placement = AdPlacement.NATIVE_COLLAPSE,
        )

        binding.header.tvTitle.setText(R.string.edge_title)
        binding.header.btnBack.setOnClickListener { finish() }

        pendingOverlayStart = savedInstanceState?.getBoolean(KEY_PENDING_OVERLAY, false) ?: false
        pendingUsageAccess = savedInstanceState?.getBoolean(KEY_PENDING_USAGE, false) ?: false

        binding.rvColors.setupPalette(paletteAdapter)
        binding.btnEditColors.setOnClickListener { EditColorsDialog.show(supportFragmentManager) }

        supportFragmentManager.setFragmentResultListener(KEY_ADD_COLOR, this) { _, result ->
            viewModel.addColor(ColorPickerDialog.colorFrom(result))
        }

        supportFragmentManager.setFragmentResultListener(DisplayModeDialog.REQUEST_KEY, this) { _, result ->
            val modes = DisplayModeDialog.modesFrom(result)
            lifecycleScope.launch {
                viewModel.applyDisplayModes(modes).join()
                if (modes.isNotEmpty()) {
                    startOverlayIfAllowed()
                    // Chỉ cần phân biệt màn hình chính với app khác khi bật đúng 1 trong 2 chế độ HOME / OVERLAY.
                    val needsUsageAccess = (DisplayMode.HOME in modes) xor (DisplayMode.OVERLAY in modes)
                    if (needsUsageAccess && !placeDetector.hasUsageAccess()) {
                        askUsageAccess()
                    }
                } else {
                    EdgeOverlayService.stop(this@EdgeLightingActivity)
                }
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
        lockedRunOptions.forEach { option ->
            option.view.setOnClickListener {
                val key = EdgeUnlock.runKey(option.name)
                if (!rewardOn || key in viewModel.unlockedKeys.value) {
                    selectRunStyle(option.view)
                } else {
                    unlockWithReward(key) { selectRunStyle(option.view) }
                }
            }
        }
        notchOptions.forEach { (style, option) ->
            val (optionBinding, iconRes, stringRes) = option
            optionBinding.ivNotch.setImageResource(iconRes)
            optionBinding.tvNotch.setText(stringRes)
            optionBinding.box.setOnClickListener { viewModel.setNotch(style) }
        }

        setupSliders()
        binding.switchEnable.setOnCheckedChangeListener(enableListener)

        binding.btnApply.setOnClickListener {
            if (!rewardOn) {
                showDisplayModeDialog()
                return@setOnClickListener
            }
            var earned = false

            AdsManager.showRewarded(
                activity = this,
                placement = AdPlacement.REWARD_FUNCTION,
                onRewarded = { earned = true },            // 1) chỉ ghi nhận
                onClosed = {                               // 2) ad đóng xong mới mở UI
                    if (earned) showDisplayModeDialog()
                },
                onUnavailable = {
                    Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
                },
            )
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.combine(viewModel.category) { c, cat -> c to cat }
                    .collect { (config, category) -> render(config, category) }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.unlockedKeys.collect { unlocked ->
                    iconAdapter.unlockedKeys = unlocked
                    updateRunStyleBadges(unlocked)
                }
            }
        }

    }

    override fun onStart() {
        super.onStart()
        // Báo cho Service tạm ẩn lớp overlay trong lúc người dùng đang xem trước ngay tại màn này.
        previewState.set(true)
    }

    override fun onStop() {
        previewState.set(false)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PENDING_OVERLAY, pendingOverlayStart)
        outState.putBoolean(KEY_PENDING_USAGE, pendingUsageAccess)
    }

    override fun onResume() {
        super.onResume()
        if (pendingOverlayStart && Settings.canDrawOverlays(this)) {
            EdgeOverlayService.start(this)
        }
        pendingOverlayStart = false

        if (pendingUsageAccess) {
            pendingUsageAccess = false
            // Nếu người dùng không cấp Usage access, Service vẫn chạy bình thường (nhưng foreground null → xem là APPS, không tách được HOME và APPS).
            if (placeDetector.hasUsageAccess() &&
                viewModel.config.value.enabled &&
                viewModel.config.value.displayModes.isNotEmpty() &&
                Settings.canDrawOverlays(this)
            ) {
                EdgeOverlayService.start(this)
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

    private fun askUsageAccess() {
        AlertDialog.Builder(this)
            .setTitle(R.string.edge_usage_access_title)
            .setMessage(getString(R.string.edge_usage_access_message, getString(R.string.app_name)))
            .setPositiveButton(R.string.edge_usage_access_open) { _, _ ->
                pendingUsageAccess = true
                startOutsideApp(placeDetector.usageAccessIntent())
            }
            // Nếu người dùng chọn Cancel không cấp quyền, viền vẫn chạy (nhưng foreground trả null → HOME và APPS cùng bị coi là APPS).
            .setNegativeButton(R.string.ft_cancel, null)
            .show()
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
        if (supportFragmentManager.findFragmentByTag(DisplayModeDialog.TAG) != null) return
        DisplayModeDialog.newInstance(viewModel.config.value.displayModes)
            .show(supportFragmentManager, DisplayModeDialog.TAG)
    }

    private fun onBorderIconClick(iconRes: Int, position: Int) {
        val key = EdgeUnlock.borderKey(this, iconRes)
        if (!iconAdapter.rewardOn || !EdgeUnlock.isLocked(position, key, viewModel.unlockedKeys.value)) {
            selectBorderIcon(iconRes)
            return
        }
        unlockWithReward(key) { selectBorderIcon(iconRes) }
    }

    private fun selectBorderIcon(iconRes: Int) {
        // Đổi id drawable sang tên resource để lưu DataStore ổn định giữa các lần build.
        viewModel.toggleIcon(EdgeIconRes.nameOf(this, iconRes))
    }

    private fun selectRunStyle(view: TextView) {
        runButtons[view]?.let { viewModel.setRunStyle(it) }
    }

    private fun updateRunStyleBadges(unlocked: Set<String>) {
        lockedRunOptions.forEach { option ->
            option.badge.isVisible = iconAdapter.rewardOn && EdgeUnlock.runKey(option.name) !in unlocked
        }
    }

    private fun unlockWithReward(key: String, afterUnlocked: () -> Unit) {
        var earned = false
        AdsManager.showRewarded(
            activity = this,
            placement = AdPlacement.REWARD_FUNCTION,
            onRewarded = {
                earned = true
                viewModel.unlock(key)          // (1) LƯU ngay khi SDK xác nhận
            },
            onClosed = {
                if (earned) afterUnlocked()    // (2) cập nhật GIAO DIỆN khi quảng cáo đã đóng
            },
            onUnavailable = {
                Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
            },
        )
    }

    companion object {
        const val KEY_ADD_COLOR = "edge_add_color"
        private const val KEY_PENDING_OVERLAY = "pending_overlay_start"
        private const val KEY_PENDING_USAGE = "pending_usage_access"
        private const val ICON_SPAN_COUNT = 6
        private const val MAX_ICON_ROWS = 6
    }
}