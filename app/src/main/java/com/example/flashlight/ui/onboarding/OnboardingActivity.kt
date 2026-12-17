package com.example.flashlight.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.applyBottomSystemBarsPadding
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivityOnboardingBinding
import com.example.flashlight.ui.permission.PermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@AndroidEntryPoint
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    private val viewModel: OnboardingViewModel by viewModels()
    private var isNavigating = false
    private var interStartRequested = false
    private val visitedContentPages = mutableSetOf<Int>()
    private var lastSelectedContentIndex: Int? = null

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    private val pages = mutableListOf<ObdPage>()
    private lateinit var pagerAdapter: OnboardingPagerAdapter

    // 4 trang nội dung (giữ nguyên như cũ)
    private val contentPages = listOf(
        OnboardingPage(R.drawable.img_onboarding_1, R.string.onboarding_1_title, R.string.onboarding_1_desc),
        OnboardingPage(R.drawable.img_onboarding_2, R.string.onboarding_2_title, R.string.onboarding_2_desc),
        OnboardingPage(R.drawable.img_onboarding_3, R.string.onboarding_3_title, R.string.onboarding_3_desc),
        OnboardingPage(R.drawable.img_onboarding_4, R.string.onboarding_4_title, R.string.onboarding_4_desc)
    )

    private val waitingForFull = mutableSetOf<AdPlacement>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.adContainer.applyBottomSystemBarsPadding()

        contentPages.forEachIndexed { index, page ->
            pages.add(ObdPage.Content(index, page))
        }

        setupViewPager(savedInstanceState?.getInt(STATE_CONTENT_PAGE) ?: 0)
        updateForPage(binding.viewPager.currentItem)
        setupButtons()
        setupBackNavigation()

        observeInternet(networkMonitor)
    }


    fun setSwipeEnabled(enabled: Boolean) {
        binding.viewPager.isUserInputEnabled = enabled
    }

    // ---------- ViewPager ----------

    private fun setupViewPager(initialPage: Int) {
        pagerAdapter = OnboardingPagerAdapter(this, pages)

        binding.viewPager.adapter = pagerAdapter
        binding.viewPager.setCurrentItem(initialPage.coerceIn(0, contentPages.lastIndex), false)

        binding.viewPager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {

                override fun onPageSelected(position: Int) {
                    AppOpenResume.blockedByScreen =
                        pagerAdapter.isNativeFullPage(position)

                    updateForPage(position)
                }

                override fun onPageScrolled(
                    position: Int,
                    positionOffset: Float,
                    positionOffsetPixels: Int
                ) {
                    val touchingAd =
                        pages.getOrNull(position) is ObdPage.AdFull ||
                                (positionOffset > 0f &&
                                        pages.getOrNull(position + 1) is ObdPage.AdFull)

                    binding.layoutBottom.isInvisible = touchingAd
                    binding.adContainer.isInvisible = touchingAd
                }
            }
        )
    }

    private fun updateForPage(position: Int) {
        when (val page = pages.getOrNull(position)) {
            is ObdPage.Content -> {
                setupDots(page.index)
                binding.btnNext.setText(
                    if (page.index == contentPages.lastIndex) R.string.onboarding_get_started
                    else R.string.common_next
                )
                val entered = lastSelectedContentIndex != page.index
                val revisited = !visitedContentPages.add(page.index)
                lastSelectedContentIndex = page.index
                showBottomNativeFor(contentIndex = page.index, refresh = entered && revisited)
                if (page.index != contentPages.lastIndex) {
                    preloadFullAfter(page.index)
                }
            }
            is ObdPage.AdFull -> lastSelectedContentIndex = null
            null -> Unit
        }
    }

    private fun showBottomNativeFor(contentIndex: Int, refresh: Boolean = false) {
        val slots = listOf(binding.nativeObd1, binding.nativeObd2, binding.nativeObd3, binding.nativeObd4)
        val containers = listOf(
            binding.nativeObd1Content, binding.nativeObd2Content,
            binding.nativeObd3Content, binding.nativeObd4Content,
        )
        val placements = listOf(
            AdPlacement.NATIVE_OBD1, AdPlacement.NATIVE_OBD2,
            AdPlacement.NATIVE_OBD3, AdPlacement.NATIVE_OBD4,
        )
        slots.forEachIndexed { index, slot -> slot.isVisible = index == contentIndex }
        if (refresh) {
            NativeAdsUtils.refresh(this, placements[contentIndex], containers[contentIndex])
        } else {
            NativeAdsUtils.bind(this, placements[contentIndex], containers[contentIndex])
        }
    }

    private fun preloadFullAfter(contentIndex: Int) {
        val placement = when (contentIndex) {
            0 -> AdPlacement.NATIVE_OBD12_FULL
            1 -> AdPlacement.NATIVE_OBD23_FULL
            2 -> AdPlacement.NATIVE_OBD34_FULL
            else -> return
        }
        val alreadyInserted = pages.any { it is ObdPage.AdFull && it.placement == placement }
        if (alreadyInserted || !AdConfig.canRequest(this, placement) ||
            !waitingForFull.add(placement)
        ) return

        NativeFullAds.preload(this, placement)
        lifecycleScope.launch {
            try {
                val ready = withTimeoutOrNull(FULL_PRELOAD_WINDOW_MS) {
                    while (pages.getOrNull(binding.viewPager.currentItem) is ObdPage.Content) {
                        val current = pages[binding.viewPager.currentItem] as ObdPage.Content
                        if (current.index != contentIndex) return@withTimeoutOrNull false
                        if (NativeFullAds.isReady(this@OnboardingActivity, placement) &&
                            binding.viewPager.scrollState == ViewPager2.SCROLL_STATE_IDLE
                        ) return@withTimeoutOrNull true
                        delay(FULL_PRELOAD_CHECK_MS)
                    }
                    false
                } == true
                if (ready) {
                    binding.viewPager.post {
                        if (!isFinishing && !isDestroyed) {
                            insertFullBefore(contentIndex + 1, placement)
                        }
                    }
                }
            } finally {
                waitingForFull.remove(placement)
            }
        }
    }

    fun goNextFromFull(placement: AdPlacement) {
        val current = pages.getOrNull(binding.viewPager.currentItem) as? ObdPage.AdFull ?: return
        if (current.placement == placement) goNext()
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
            if (interStartRequested || isNavigating) return
            interStartRequested = true
            InterAdsUtils.loadAndShow(this, this, AdPlacement.INTER_START) {
                if (!isFinishing && !isDestroyed) completeOnboarding()
            }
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

    private fun insertFullBefore(
        nextContentIndex: Int,
        placement: AdPlacement,
    ) {
        val insertAt = pages.indexOfFirst {
            it is ObdPage.Content && it.index == nextContentIndex
        }

        val alreadyInserted = pages.any {
            it is ObdPage.AdFull && it.placement == placement
        }

        if (alreadyInserted ||
            insertAt <= binding.viewPager.currentItem ||
            binding.viewPager.scrollState != ViewPager2.SCROLL_STATE_IDLE ||
            !NativeFullAds.isReady(this, placement)
        ) return

        pages.add(insertAt, ObdPage.AdFull(placement))
        pagerAdapter.notifyItemInserted(insertAt)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val current = binding.viewPager.currentItem
        val content = (pages.getOrNull(current) as? ObdPage.Content)
            ?: pages.drop(current + 1).filterIsInstance<ObdPage.Content>().firstOrNull()
        outState.putInt(STATE_CONTENT_PAGE, content?.index ?: contentPages.lastIndex)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        AppOpenResume.blockedByScreen = false
        super.onDestroy()
    }

    private companion object {
        const val STATE_CONTENT_PAGE = "obd_content_page"
        const val FULL_PRELOAD_WINDOW_MS = 10_000L
        const val FULL_PRELOAD_CHECK_MS = 100L
    }
}