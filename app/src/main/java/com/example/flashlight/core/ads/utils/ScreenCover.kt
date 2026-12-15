package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/**
 * Lớp che đen phủ toàn màn, add vào android.R.id.content của Activity.
 * Dùng giữa lúc đóng inter và lúc native full hiện để không lộ màn hiện tại.
 * Phải gọi [hide] ở MỌI nhánh (dialog mở, native không có, inter lỗi) để không kẹt màn đen.
 */
internal object ScreenCover {
    private const val TAG = "ad_screen_cover"

    fun show(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG) != null) return
        val cover = View(activity).apply {
            tag = TAG
            setBackgroundColor(Color.BLACK)
            isClickable = true
            isFocusable = true
            elevation = 10_000f
        }
        content.addView(
            cover,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    fun hide(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        content.findViewWithTag<View>(TAG)?.let(content::removeView)
    }
}
