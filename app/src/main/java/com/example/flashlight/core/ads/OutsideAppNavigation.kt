package com.example.flashlight.core.ads

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log

/**
 * Mở một màn NGOÀI app (cài đặt, chia sẻ, Play Store, email, trình duyệt...).
 * Tự báo AppOpenManager bỏ qua lần quay lại tới.
 */
fun Activity.startOutsideApp(intent: Intent) {
    AppOpenManager.skipNext()
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        AppOpenManager.cancelSkip()        // không mở được → người dùng không rời app
        Log.w("Ads", "Không mở được: $intent", e)
    }
}