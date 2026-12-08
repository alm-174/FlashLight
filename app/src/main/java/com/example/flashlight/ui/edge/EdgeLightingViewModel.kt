package com.example.flashlight.ui.edge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.flashlight.core.ads.AdUnlockRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EdgeLightingViewModel @Inject constructor(
    private val store: EdgeStore,
    private val adUnlockRepository: AdUnlockRepository,
) : ViewModel() {

    val config: StateFlow<EdgeConfig> = store.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EdgeConfig())

    private val _category = MutableStateFlow(EdgeIconCategory.WEATHER)
    val category: StateFlow<EdgeIconCategory> = _category.asStateFlow()

    val unlockedKeys: StateFlow<Set<String>> = adUnlockRepository.unlockedKeys
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    fun selectCategory(c: EdgeIconCategory) { _category.value = c }

    fun setEnabled(enabled: Boolean) = edit { it.copy(enabled = enabled) }
    fun toggleIcon(icon: String) = edit { it.copy(icon = if (it.icon == icon) null else icon) }
    fun setRunStyle(style: RunStyle) = edit { it.copy(runStyle = style) }
    fun setTopRadius(dp: Int) = edit { it.copy(topRadius = dp) }
    fun setBottomRadius(dp: Int) = edit { it.copy(bottomRadius = dp) }
    fun setWidth(dp: Int) = edit { it.copy(width = dp) }
    fun setColorSpeed(speed: Int) = edit { it.copy(colorSpeed = speed) }
    fun setNotch(notch: NotchStyle) = edit { it.copy(notch = notch) }

    fun addColor(color: Int) = edit {
        if (color in it.colors) return@edit it
        val updated = if (it.colors.size >= EdgeConfig.MAX_COLORS) {
            (listOf(color) + it.colors).take(EdgeConfig.MAX_COLORS)
        } else {
            it.colors + color
        }
        it.copy(colors = updated)
    }

    fun removeColor(color: Int): Boolean {
        if (config.value.colors.size <= 1) return false
        edit { c -> if (c.colors.size <= 1) c else c.copy(colors = c.colors - color) }
        return true
    }

    fun applyDisplayModes(modes: Set<DisplayMode>) = edit { it.copy(displayModes = modes, enabled = true) }

    private fun edit(transform: (EdgeConfig) -> EdgeConfig) = viewModelScope.launch {
        store.update(transform)
    }

    fun unlock(key: String) {
        viewModelScope.launch { adUnlockRepository.unlock(key) }
    }
}