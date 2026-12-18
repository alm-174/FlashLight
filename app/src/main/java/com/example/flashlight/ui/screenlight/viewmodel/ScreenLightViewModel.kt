package com.example.flashlight.ui.screenlight.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.flashlight.core.ui.DefaultPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.screenlight.util.ScreenLightConfig
import com.example.flashlight.ui.screenlight.util.ScreenLightStore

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
    fun addColor(color: Int) {
        val defaultColors = DefaultPalette.colors.take(6)
        val maxCustom = 9 - defaultColors.size // = 2 màu mới

        viewModelScope.launch {
            store.update { current ->
                val updatedCustom = if (color in defaultColors) {
                    // Nếu màu vừa chọn trùng với 7 màu mặc định thì không cần thêm vào custom
                    current.customColors.takeLast(maxCustom)
                } else {
                    // Xóa nếu đã tồn tại để tránh trùng, thêm màu mới vào cuối, rồi giữ lại 2 màu mới nhất
                    (listOf(color) + current.customColors.filterNot { it == color }).take(maxCustom)
                }
                current.copy(
                    color = color,
                    customColors = updatedCustom
                )
            }
        }
    }
}