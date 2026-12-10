package com.example.flashlight.core.ads

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

object RemoteConfigLoader {

    private const val TAG = "Ads"
    private const val FETCH_INTERVAL_RELEASE_SEC = 43_200L   // 12 giờ (theo tài liệu)
    private var started = false

    /** Gọi 1 lần ở App.onCreate. Chạy nền, không chặn app */
    fun fetchOnce(context: Context) {
        if (started) return
        started = true

        val rc = FirebaseRemoteConfig.getInstance()

        // (1) Debug: hỏi server mỗi lần mở app để test nhanh. Bản thật: 12 giờ
        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(if (isDebug) 0L else FETCH_INTERVAL_RELEASE_SEC)
            .build()

        rc.setConfigSettingsAsync(settings)
            // (2) Đặt mặc định = DEFAULTS của AdConfig
            .continueWithTask { rc.setDefaultsAsync(AdConfig.defaultsForRemoteConfig()) }
            // (3) Áp ngay giá trị đã có (cache lần trước hoặc mặc định)
            .addOnSuccessListener { applyToAdConfig(rc) }
            // (4) Hỏi server lấy giá trị mới
            .continueWithTask { rc.fetchAndActivate() }
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "RemoteConfig fetch xong, có giá trị mới = ${task.result}")
                } else {
                    Log.w(TAG, "RemoteConfig fetch lỗi, dùng giá trị cũ/mặc định", task.exception)
                }
                // (5) Áp lại (thành công thì là giá trị mới, lỗi thì vẫn là giá trị cũ)
                applyToAdConfig(rc)
            }
    }

    private fun applyToAdConfig(rc: FirebaseRemoteConfig) {
        AdConfig.applyRemote(
            getBoolean = { key -> rc.getBoolean(key) },
            getLong = { key -> rc.getLong(key) },
        )
    }
}