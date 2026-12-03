package com.example.flashlight.ui.edge

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Giữ trạng thái màn xem trước EdgeLightingActivity đang hiển thị hay không,
 * để EdgeOverlayService tạm ẩn viền overlay và tránh vẽ 2 lớp chồng nhau.
 */
@Singleton
class EdgePreviewState @Inject constructor() {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun set(v: Boolean) {
        _visible.value = v
    }
}
