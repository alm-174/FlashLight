package com.example.flashlight.core.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import com.example.flashlight.R

private class HandPulse(val animator: ObjectAnimator, val baseTranslationY: Float)

/** Bàn tay nhún: scale 1→0.85 và dịch lên 6dp, lặp vô hạn. Gọi lại khi đang chạy thì không restart. */
fun View.startHandPulse() {
    visibility = View.VISIBLE
    if (getTag(R.id.tag_hand_pulse) != null) return
    val baseTy = translationY
    val animator = ObjectAnimator.ofPropertyValuesHolder(
        this,
        PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 0.85f),
        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 0.85f),
        PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, baseTy, baseTy - context.dpToPx(6f)),
    ).apply {
        duration = 600L
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
    }
    setTag(R.id.tag_hand_pulse, HandPulse(animator, baseTy))
    animator.start()
}

/** Dừng animation, trả scale/translationY về giá trị gốc rồi ẩn view. */
fun View.stopHandPulse() {
    (getTag(R.id.tag_hand_pulse) as? HandPulse)?.let {
        it.animator.cancel()
        scaleX = 1f
        scaleY = 1f
        translationY = it.baseTranslationY
    }
    setTag(R.id.tag_hand_pulse, null)
    visibility = View.GONE
}
