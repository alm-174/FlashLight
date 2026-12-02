package com.example.flashlight.core.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.ui.nointernet.NoInternetDialog
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

fun Context.openInternetSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)   // bảng nổi Wi-Fi/4G, không rời app
    } else {
        Intent(Settings.ACTION_WIRELESS_SETTINGS)
    }
    startActivity(intent)
}

@OptIn(FlowPreview::class)
fun AppCompatActivity.observeInternet(monitor: NetworkMonitor) {
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            monitor.isOnline
                .debounce { online -> if (online) 0L else 1_500L }
                .collect { online ->
                    if (online) NoInternetDialog.hide(supportFragmentManager)
                    else NoInternetDialog.show(supportFragmentManager)
                }
        }
    }
}