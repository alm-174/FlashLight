package com.example.flashlight.core.ads

import android.util.Log

object AdConfig {

    const val KEY_CONFIG_ADS = "config_ads"
    const val KEY_INTERVAL_INTER = "interval_between_interstitial"
    // Key cho các con số trong phần mô tả
    const val KEY_SPLASH_TIMEOUT_MS = "splash_inter_timeout_ms"
    const val KEY_COLLAPSE_RELOAD_SEC = "native_collapse_reload_sec"

    const val KEY_NATIVE_FULL_CLOSE_SEC = "native_full_close_delay_sec"

    // ===== Giá trị mặc định = cột "Default Value" trong sheet =====

    fun enabledKey(placement: AdPlacement): String = placement.key
    private val DEFAULTS: Map<String, Any> = buildMap {
        put(KEY_CONFIG_ADS, true)                 // TRUE = bật full ads
        put(KEY_INTERVAL_INTER, 30_000L)          // 30s giữa 2 lần inter
        put(KEY_SPLASH_TIMEOUT_MS, 25_000L)
        put(KEY_COLLAPSE_RELOAD_SEC, 15L)
        put(KEY_NATIVE_FULL_CLOSE_SEC, 3L)
        // Mỗi placement 1 cờ bật/tắt, mặc định ON theo sheet
        AdPlacement.entries.forEach { put(enabledKey(it), true) }
    }

    private val values = DEFAULTS.toMutableMap()

    fun isPlacementEnabled(placement: AdPlacement): Boolean =
        values[enabledKey(placement)] as? Boolean ?: true

    // ===== Bên ngoài chỉ ĐỌC qua các thuộc tính này =====
    val adsEnabled: Boolean get() = values[KEY_CONFIG_ADS] as Boolean
    val interIntervalMs: Long get() = values[KEY_INTERVAL_INTER] as Long
    val splashTimeoutMs: Long get() = values[KEY_SPLASH_TIMEOUT_MS] as Long
    val collapseReloadSec: Long get() = values[KEY_COLLAPSE_RELOAD_SEC] as Long

    val nativeFullCloseDelaySec: Long get() = values[KEY_NATIVE_FULL_CLOSE_SEC] as Long

    /** Dùng khi test: ví dụ rút interval xuống 5s để test nhanh */
    fun overrideForDebug(key: String, value: Any) {
        values[key] = value
        Log.d("Ads", "AdConfig override $key = $value")
    }

    // ===== Dành cho Remote Config sau này =====
    fun defaultsForRemoteConfig(): Map<String, Any> = DEFAULTS

    fun applyRemote(getBoolean: (String) -> Boolean, getLong: (String) -> Long) {
        DEFAULTS.forEach { (key, default) ->
            values[key] = when (default) {
                is Boolean -> getBoolean(key)
                is Long -> getLong(key)
                else -> default
            }
        }
        Log.d("Ads", "AdConfig từ Remote Config: $values")
    }
}