package com.example.flashlight.ui.led

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    fun addColor(color: Int) = edit { c ->
        val custom = if (color in c.customColors) c.customColors else c.customColors + color
        c.copy(color = color, customColors = custom)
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
}
