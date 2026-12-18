package com.example.flashlight.ui.led.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.flashlight.core.ui.DefaultPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.led.util.LedBackgrounds
import com.example.flashlight.ui.led.util.LedConfig
import com.example.flashlight.ui.led.util.LedDirection
import com.example.flashlight.ui.led.util.LedEffect
import com.example.flashlight.ui.led.util.LedStore

@OptIn(FlowPreview::class)
@HiltViewModel
class LedViewModel @Inject constructor(
    private val store: LedStore,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    val config: StateFlow<LedConfig> = store.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedConfig())

    private val _backgrounds = MutableStateFlow<List<String>>(emptyList())
    val backgrounds: StateFlow<List<String>> = _backgrounds.asStateFlow()

    /**
     * Chữ người dùng đang gõ. Lưu sau khi NGỪNG gõ 400ms (debounce)
     * → gõ 20 ký tự chỉ ghi DataStore 1 lần thay vì 20 lần.
     */
    private val typedText = MutableStateFlow<String?>(null)

    init {
        refreshBackgrounds()
        viewModelScope.launch {
            typedText.drop(1).debounce(400).collect { text ->
                if (text != null) store.update { it.copy(text = text) }
            }
        }
    }

    /** Chữ đã lưu – đọc thẳng từ DataStore (không dùng config.value vì lúc mở màn có thể chưa tải xong). */
    suspend fun savedText(): String = store.current().text

    fun onTextChanged(text: String) {
        typedText.value = text
    }

    fun setFontSize(size: Int) = edit { it.copy(fontSize = size) }
    fun setSpeed(seconds: Int) = edit { it.copy(speedSec = seconds) }
    fun selectColor(color: Int) = edit { it.copy(color = color) }
    fun setDirection(direction: LedDirection) = edit { it.copy(direction = direction) }
    fun setEffect(effect: LedEffect) = edit { it.copy(effect = effect) }

    /** Giữ nguyên 6 màu mặc định đầu tiên, tối đa 9 màu: màu mới thêm vào vị trí số 7 và xóa màu ở cuối. */
    fun addColor(color: Int) = edit { current ->
        val defaultColors = DefaultPalette.colors.take(DEFAULT_COLOR_COUNT)
        val maxCustom = MAX_TOTAL_COLORS - defaultColors.size
        val updatedCustom = if (color in defaultColors) {
            current.customColors.take(maxCustom)
        } else {
            (listOf(color) + current.customColors.filterNot { it == color }).take(maxCustom)
        }
        current.copy(color = color, customColors = updatedCustom)
    }

    /** Bấm lại ảnh đang chọn = bỏ chọn (về nền đen). */
    fun toggleBackground(path: String) = edit { c ->
        c.copy(background = if (c.background == path) null else path)
    }

    fun importBackground(uri: Uri) = viewModelScope.launch {
        val path = LedBackgrounds.import(appContext, uri) ?: return@launch
        store.update { it.copy(background = path) }
        refreshBackgrounds()
    }

    private fun refreshBackgrounds() = viewModelScope.launch {
        _backgrounds.value = LedBackgrounds.list(appContext)
    }

    private fun edit(transform: (LedConfig) -> LedConfig) = viewModelScope.launch {
        store.update(transform)
    }

    private companion object {
        const val DEFAULT_COLOR_COUNT = 6
        const val MAX_TOTAL_COLORS = 9
    }
}
