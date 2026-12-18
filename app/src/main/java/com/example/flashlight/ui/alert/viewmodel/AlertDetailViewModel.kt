package com.example.flashlight.ui.alert.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.alert.activity.AlertDetailActivity
import com.example.flashlight.ui.alert.model.AlertType
import com.example.flashlight.ui.alert.util.AlertStore
import com.example.flashlight.ui.alert.util.AlertTypeConfig

@HiltViewModel
class AlertDetailViewModel @Inject constructor(
    private val store: AlertStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val type: AlertType = AlertType.valueOf(savedStateHandle[AlertDetailActivity.EXTRA_TYPE]!!)

    val config: StateFlow<AlertTypeConfig> = store.flow
        .map { it[type] }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlertTypeConfig())

    fun setEnabled(enabled: Boolean) = edit { it.copy(enabled = enabled) }
    fun setOnMs(ms: Int) = edit { it.copy(onMs = ms) }
    fun setOffMs(ms: Int) = edit { it.copy(offMs = ms) }

    private fun edit(transform: (AlertTypeConfig) -> AlertTypeConfig) = viewModelScope.launch {
        store.update { it.with(type, transform) }
    }
}