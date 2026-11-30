package com.example.flashlight.ui.screenlight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScreenLightViewModel @Inject constructor(
    private val store: ScreenLightStore
) : ViewModel() {

    /**
     * stateIn: biến Flow đọc từ DataStore thành StateFlow luôn có giá trị hiện tại.
     * WhileSubscribed(5000): xoay máy (UI ngắt nghe < 5 giây) thì không phải đọc lại từ đầu.
     */
    val config: StateFlow<ScreenLightConfig> = store.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScreenLightConfig())

    fun selectColor(color: Int) = viewModelScope.launch {
        store.update { it.copy(color = color) }
    }

    fun setBrightness(percent: Int) = viewModelScope.launch {
        store.update { it.copy(brightness = percent) }
    }

    /** Màu mới từ hộp chọn màu: thêm vào cuối bảng (nếu chưa có) và chọn luôn. */
    fun addColor(color: Int) = viewModelScope.launch {
        store.update { c ->
            val custom = if (color in c.customColors) c.customColors else c.customColors + color
            c.copy(color = color, customColors = custom)
        }
    }
}