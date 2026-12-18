package com.example.flashlight.ui.edge.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tạm ẩn viền overlay khi màn Edge hoặc màn Set Wallpaper đang hiển thị.
 * Hai màn có thể cùng ở trạng thái STARTED trong lúc chuyển Activity.
 */
@Singleton
class EdgePreviewState @Inject constructor() {
    private var visiblePreviews = 0
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun onPreviewStarted() {
        visiblePreviews++
        _visible.value = true
    }

    fun onPreviewStopped() {
        visiblePreviews--
        _visible.value = visiblePreviews > 0
    }
}
