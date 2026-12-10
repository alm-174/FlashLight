package com.example.flashlight.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.viewpager2.widget.ViewPager2
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ads.AppOpenManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.applyBottomSystemBarsPadding
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivityOnboardingBinding
import com.example.flashlight.ui.permission.PermissionActivity
import com.google.android.gms.ads.nativead.NativeAd
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    private val viewModel: OnboardingViewModel by viewModels()
    private var isNavigating = false

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    // 4 trang nội dung (giữ nguyên như cũ)
    private val contentPages = listOf(
        OnboardingPage(R.drawable.img_onboarding_1, R.string.onboarding_1_title, R.string.onboarding_1_desc),
        OnboardingPage(R.drawable.img_onboarding_2, R.string.onboarding_2_title, R.string.onboarding_2_desc),
        OnboardingPage(R.drawable.img_onboarding_3, R.string.onboarding_3_title, R.string.onboarding_3_desc),
        OnboardingPage(R.drawable.img_onboarding_4, R.string.onboarding_4_title, R.string.onboarding_4_desc)
    )

    // ===== Quảng cáo =====
    private val fullAds = mutableMapOf<AdPlacement, NativeAd>()   // native full Activity đang giữ
    private lateinit var pages: List<ObdPage>                       // tất cả trang (nội dung + quảng cáo)
    private enum class SlotState { NONE, LOADING, LOADED, FAILED }

    private val bottomSlotStates = mutableMapOf<AdPlacement, SlotState>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.adContainer.applyBottomSystemBarsPadding()

        pages = buildPages()

        updateForPage(0)
        setupViewPager()
        setupButtons()
        setupBackNavigation()

        observeInternet(networkMonitor)
    }

    // ---------- Dựng danh sách trang ----------

    private fun buildPages(): List<ObdPage> = buildList {
        add(ObdPage.Content(0, contentPages[0]))
        takeFullAd(AdPlacement.NATIVE_OBD12_FULL)?.let { add(ObdPage.AdFull(it)) }
        add(ObdPage.Content(1, contentPages[1]))
        add(ObdPage.Content(2, contentPages[2]))
        takeFullAd(AdPlacement.NATIVE_OBD34_FULL)?.let { add(ObdPage.AdFull(it)) }
        add(ObdPage.Content(3, contentPages[3]))
    }

    /** Lấy native full khỏi kho AdsManager và giữ lại. Không có thì trả về null (bỏ trang) */
    private fun takeFullAd(placement: AdPlacement): AdPlacement? {
        val ad = AdsManager.takeNative(this, placement) ?: return null
        fullAds[placement] = ad
        return placement
    }

    /** Fragment trang quảng cáo mượn ad ở đây */
    fun fullAdFor(placement: AdPlacement): NativeAd? = fullAds[placement]

    fun setSwipeEnabled(enabled: Boolean) {
        binding.viewPager.isUserInputEnabled = enabled
    }

    // ---------- ViewPager ----------

    private fun setupViewPager() {
        val adapter = OnboardingPagerAdapter(this, pages)
        binding.viewPager.adapter = adapter
        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {

            override fun onPageSelected(position: Int) {
                AppOpenManager.blockedByScreen = adapter.isNativeFullPage(position)
                updateForPage(position)
            }

            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                // Đang ở / đang vuốt sang trang quảng cáo → ẩn lớp phủ (hàng nút + native dưới)
                val touchingAd = pages[position] is ObdPage.AdFull ||
                        (positionOffset > 0f && pages.getOrNull(position + 1) is ObdPage.AdFull)
                binding.layoutBottom.isInvisible = touchingAd
                binding.adContainer.isInvisible = touchingAd
            }
        })
    }

    private fun updateForPage(position: Int) {
        when (val page = pages[position]) {
            is ObdPage.Content -> {
                setupDots(page.index)
                binding.btnNext.setText(
                    if (page.index == contentPages.lastIndex) R.string.onboarding_get_started
                    else R.string.common_next
                )
                showBottomNativeFor(page.index)
            }
            is ObdPage.AdFull -> Unit   // lớp phủ đã ẩn trong onPageScrolled
        }
    }

    // ---------- Native dưới (obd1, obd3) ----------

    private fun showBottomNativeFor(contentIndex: Int) {
        binding.nativeObd1.isVisible = false
        binding.nativeObd3.isVisible = false
        when (contentIndex) {
            0 -> showBottomNative(binding.nativeObd1, AdPlacement.NATIVE_OBD1, fallback = null)
            2 -> showBottomNative(binding.nativeObd3, AdPlacement.NATIVE_OBD3_2F, fallback = AdPlacement.NATIVE_OBD3)
        }
    }

    private fun showBottomNative(container: FrameLayout, placement: AdPlacement, fallback: AdPlacement?) {
        when (bottomSlotStates[placement] ?: SlotState.NONE) {
            SlotState.LOADING, SlotState.LOADED -> container.isVisible = true
            SlotState.FAILED -> container.isVisible = false
            SlotState.NONE -> {
                bottomSlotStates[placement] = SlotState.LOADING
                AdsManager.loadNative(
                    activity = this,
                    container = container,
                    placement = placement,
                    layoutRes = R.layout.native_ad_medium,
                    loadingRes = R.layout.native_loading_medium,
                    fallback = fallback,
                ) { loaded ->
                    bottomSlotStates[placement] = if (loaded) SlotState.LOADED else SlotState.FAILED
                }
            }
        }
    }

    // ---------- Nút ----------

    private fun setupButtons() {
        binding.btnNext.setOnClickListener { goNext() }
    }

    /** Sang trang kế; trang cuối thì hoàn tất onboarding. Fragment quảng cáo cũng gọi hàm này khi bấm X */
    fun goNext() {
        val current = binding.viewPager.currentItem
        if (current < pages.lastIndex) {
            binding.viewPager.currentItem = current + 1
        } else {
            completeOnboarding()
        }
    }

    private fun completeOnboarding() {
        if (isNavigating) return
        isNavigating = true
        viewModel.completeOnboarding {
            startActivity(Intent(this, PermissionActivity::class.java))
            finish()
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Đang ở trang quảng cáo và chưa hết đếm ngược → không cho thoát
                if (!binding.viewPager.isUserInputEnabled) return

                val current = binding.viewPager.currentItem
                // Lùi về trang NỘI DUNG gần nhất phía trước (bỏ qua trang quảng cáo)
                val previous = (current - 1 downTo 0).firstOrNull { pages[it] is ObdPage.Content }
                if (previous != null) {
                    binding.viewPager.currentItem = previous
                } else {
                    finish()
                }
            }
        })
    }

    // ---------- Chấm tròn: chỉ tính 4 trang nội dung ----------

    private fun setupDots(selectedIndex: Int) {
        val heightPx = resources.getDimensionPixelSize(R.dimen.onboarding_dot_height)
        val marginPx = resources.getDimensionPixelSize(R.dimen.onboarding_dot_margin)
        val activeWidthPx = resources.getDimensionPixelSize(R.dimen.onboarding_dot_width_active)
        val inactiveWidthPx = resources.getDimensionPixelSize(R.dimen.onboarding_dot_width_inactive)

        // Tạo các chấm một lần trước khi ViewPager bố trí trang đầu.
        if (binding.layoutDots.childCount == 0) {
            contentPages.indices.forEach { index ->
                val widthPx = if (index == selectedIndex) activeWidthPx else inactiveWidthPx
                binding.layoutDots.addView(
                    View(this),
                    LinearLayout.LayoutParams(widthPx, heightPx).apply {
                        marginEnd = marginPx
                    }
                )
            }
        }

        contentPages.indices.forEach { index ->
            val dot = binding.layoutDots.getChildAt(index)
            val isSelected = index == selectedIndex
            val widthPx = if (isSelected) activeWidthPx else inactiveWidthPx
            if (dot.layoutParams.width != widthPx) {
                dot.layoutParams = dot.layoutParams.apply { width = widthPx }
            }
            dot.background = ContextCompat.getDrawable(
                this,
                if (isSelected) R.drawable.bg_dot_active else R.drawable.bg_dot_inactive
            )
        }
    }

    override fun onDestroy() {
        AppOpenManager.blockedByScreen = false
        fullAds.values.forEach { it.destroy() }
        fullAds.clear()
        super.onDestroy()
    }
}