package com.example.flashlight.core.ui

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.core.ads.startOutsideApp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.ui.nointernet.dialog.NoInternetDialog
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

fun Activity.openInternetSettings() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        // Bảng nổi Wi-Fi/4G, không rời app → không cần skipNext.
        startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
    } else {
        // Màn Cài đặt thật, app ra nền → báo AppOpenManager bỏ qua lần quay lại tới.
        startOutsideApp(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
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