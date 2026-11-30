package com.example.flashlight.core.ui

import com.example.flashlight.R
import com.google.android.material.slider.Slider

/**
 * Đổi núm Slider sang bản có quầng sáng vàng xung quanh (Figma). Gọi 1 lần lúc setup,
 * không gọi cho thanh zoom của Camera (thiết kế riêng, giữ núm trắng mặc định).
 */
fun Slider.applyGlowThumb() = setCustomThumbDrawable(R.drawable.bg_slider_thumb_glow)
