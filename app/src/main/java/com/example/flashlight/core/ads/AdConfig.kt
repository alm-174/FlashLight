package com.example.flashlight.core.ads

import android.util.Log
import org.json.JSONException
import org.json.JSONObject

object AdConfig {

    const val KEY_CONFIG_ADS = "config_ads"
    const val KEY_INTERVAL_INTER = "interval_between_interstitial"
    // Key cho các con số trong phần mô tả
    const val KEY_SPLASH_TIMEOUT_MS = "splash_inter_timeout_ms"
    const val KEY_COLLAPSE_RELOAD_SEC = "native_collapse_reload_sec"

    const val KEY_NATIVE_FULL_CLOSE_SEC = "native_full_close_delay_sec"
    private const val MAX_CLOSE_DELAY_SEC = 15L

    // ===== Giá trị mặc định = cột "Default Value" trong sheet =====

    fun defaultsJson(): String = JSONObject(DEFAULTS).toString()

    fun enabledKey(placement: AdPlacement): String = placement.key
    private val DEFAULTS: Map<String, Any> = buildMap {
        put(KEY_CONFIG_ADS, true)
        put(KEY_INTERVAL_INTER, 30_000L)
        put(KEY_SPLASH_TIMEOUT_MS, 25_000L)
        put(KEY_COLLAPSE_RELOAD_SEC, 15L)
        put(KEY_NATIVE_FULL_CLOSE_SEC, 3L)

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

    val nativeFullCloseDelaySec: Long
        get() = (values[KEY_NATIVE_FULL_CLOSE_SEC] as Long).coerceAtMost(MAX_CLOSE_DELAY_SEC)

    /** Dùng khi test: ví dụ rút interval xuống 5s để test nhanh */
    fun overrideForDebug(key: String, value: Any) {
        values[key] = value
        Log.d("Ads", "AdConfig override $key = $value")
    }


    fun applyRemoteJson(raw: String) {
        // (1) Chuỗi → JSONObject. Hỏng cú pháp thì thôi, giữ giá trị đang có
        val json = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            Log.w("Ads", "ads_config không phải JSON hợp lệ, dùng mặc định", e)
            return
        }

        // (2) Duyệt từng key của DEFAULTS, lấy giá trị trong JSON theo đúng kiểu
        DEFAULTS.forEach { (key, default) ->
            if (!json.has(key)) return@forEach
            values[key] = try {
                when (default) {
                    is Boolean -> json.getBoolean(key)
                    is Long -> json.getLong(key)
                    else -> default
                }
            } catch (e: JSONException) {
                Log.w("Ads", "ads_config: '$key' sai kiểu, dùng mặc định", e)
                default
            }
        }
        Log.d("Ads", "AdConfig từ Remote Config (JSON): $values")
    }
}