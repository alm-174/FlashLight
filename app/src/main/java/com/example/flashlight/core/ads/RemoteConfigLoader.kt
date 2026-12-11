package com.example.flashlight.core.ads

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigFetchThrottledException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CompletableDeferred

object RemoteConfigLoader {

    private const val TAG = "Ads"
    private const val KEY_ADS_CONFIG = "ads_config"
    private const val FETCH_INTERVAL_RELEASE_SEC = 43_200L   // 12 giờ (theo tài liệu)
    private var started = false

    private const val MAX_ATTEMPTS = 3                 // tổng số lần fetch (1 lần đầu + 2 lần thử lại)
    private const val FIRST_RETRY_DELAY_MS = 2_000L    // lần thử lại đầu chờ 2 giây, sau đó gấp đôi
    private val mainHandler = Handler(Looper.getMainLooper())

    private val initialFetchFinished = CompletableDeferred<Unit>()

    suspend fun awaitInitialFetch() = initialFetchFinished.await()

    /** Gọi 1 lần ở App.onCreate. Chạy nền, không chặn app */
    fun fetchOnce(context: Context) {
        if (started) return
        started = true

        val rc = FirebaseRemoteConfig.getInstance()

        val isDebug = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(if (isDebug) 0L else FETCH_INTERVAL_RELEASE_SEC)
            .build()

        rc.setConfigSettingsAsync(settings)
            .continueWithTask { rc.setDefaultsAsync(defaultsForFirebase()) }
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    Log.w(TAG, "RemoteConfig: đặt settings/defaults lỗi", task.exception)
                }
                applyToAdConfig(rc)
                fetchWithRetry(rc, attempt = 1)
            }
    }


    private fun defaultsForFirebase(): Map<String, Any> =
        mapOf(KEY_ADS_CONFIG to AdConfig.defaultsJson())

    private fun applyToAdConfig(rc: FirebaseRemoteConfig) {
        AdConfig.applyRemoteJson(rc.getString(KEY_ADS_CONFIG))
    }

    private fun fetchWithRetry(rc: FirebaseRemoteConfig, attempt: Int) {
        rc.fetchAndActivate().addOnCompleteListener { task ->
            // (1) Thành công
            if (task.isSuccessful) {
                Log.d(TAG, "RemoteConfig fetch OK (lần $attempt), có giá trị mới = ${task.result}")
                applyToAdConfig(rc)
                initialFetchFinished.complete(Unit)
                return@addOnCompleteListener
            }

            val error = task.exception
            // (2) Bị Firebase giới hạn → không thử lại
            if (error is FirebaseRemoteConfigFetchThrottledException) {
                Log.w(TAG, "RemoteConfig bị giới hạn, dùng giá trị đang có")
                initialFetchFinished.complete(Unit)
                return@addOnCompleteListener
            }

            // (3) Còn lượt → hẹn giờ thử lại
            if (attempt < MAX_ATTEMPTS) {
                val delayMs = FIRST_RETRY_DELAY_MS * (1L shl (attempt - 1))   // 2s, 4s
                Log.w(TAG, "RemoteConfig fetch lỗi (lần $attempt), thử lại sau ${delayMs}ms", error)
                mainHandler.postDelayed({ fetchWithRetry(rc, attempt + 1) }, delayMs)
                return@addOnCompleteListener
            }

            // (4) Hết lượt → dùng giá trị đang có (cache lần trước / mặc định)
            Log.w(TAG, "RemoteConfig fetch lỗi $MAX_ATTEMPTS lần, dùng mặc định", error)
            applyToAdConfig(rc)
            initialFetchFinished.complete(Unit)
        }
    }
}