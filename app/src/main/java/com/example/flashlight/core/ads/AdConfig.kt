package com.example.flashlight.core.ads

import android.content.Context
import android.util.Log
import com.example.flashlight.BuildConfig
import com.google.android.ump.UserMessagingPlatform
import org.json.JSONException
import org.json.JSONObject

object AdConfig {

    const val KEY_CONFIG_ADS = "config_ads"
    const val KEY_INTERVAL_INTER = "interval_between_interstitial"
    const val KEY_SPLASH_TIMEOUT_MS = "splash_inter_timeout_ms"
    private const val KEY_CLOSE_FULL_MS = "time_close_native_full"
    private const val KEY_CLOSE_AFTER_INTER_MS = "time_close_native_full_after_inter"
    private const val KEY_OBD_AUTO_SKIP_MS = "obd_full_auto_skip"
    private const val MAX_CLOSE_DELAY_MS = 15_000L

    fun defaultsJson(): String = JSONObject(DEFAULTS).toString()

    private val DEFAULTS: Map<String, Any> = buildMap {
        put(KEY_CONFIG_ADS, false)
        put(KEY_INTERVAL_INTER, 20_000L)
        put(KEY_SPLASH_TIMEOUT_MS, 25_000L)
        put(KEY_CLOSE_FULL_MS, 3_000L)
        put(KEY_CLOSE_AFTER_INTER_MS, 5_000L)
        put(KEY_OBD_AUTO_SKIP_MS, 7_000L)

        AdPlacement.entries
            .filterNot { it.key.endsWith("_2f") }
            .forEach { put(it.key, true) }
    }

    private val values = DEFAULTS.toMutableMap()

    fun isPlacementEnabled(placement: AdPlacement): Boolean {
        val primary = when (placement) {
            AdPlacement.NATIVE_LANGUAGE_SELECT_2F -> AdPlacement.NATIVE_LANGUAGE_SELECT
            AdPlacement.NATIVE_OBD3_2F -> AdPlacement.NATIVE_OBD3
            else -> placement
        }

        if (!isFullAds && !primary.normalOn) return false
        return values[primary.key] as? Boolean ?: true
    }

    fun canRequest(context: Context, placement: AdPlacement): Boolean =
        isPlacementEnabled(placement) &&
                UserMessagingPlatform.getConsentInformation(context).canRequestAds()

    var debugOverride: AdsMode = AdsMode.AUTO

    private val remoteFullAds: Boolean
        get() = values[KEY_CONFIG_ADS] as Boolean

    val isFullAds: Boolean
        get() {
            if (BuildConfig.DEBUG) {
                when (debugOverride) {
                    AdsMode.FORCE_NORMAL -> return false
                    AdsMode.FORCE_FULL -> return true
                    AdsMode.AUTO -> Unit
                }
            }
            return remoteFullAds
        }

    val interIntervalMs: Long get() = values[KEY_INTERVAL_INTER] as Long
    val splashTimeoutMs: Long get() = values[KEY_SPLASH_TIMEOUT_MS] as Long

    val closeDelayFullMs: Long
        get() = (values[KEY_CLOSE_FULL_MS] as Long).coerceIn(-1L, MAX_CLOSE_DELAY_MS)

    val closeDelayAfterInterMs: Long
        get() = (values[KEY_CLOSE_AFTER_INTER_MS] as Long).coerceIn(-1L, MAX_CLOSE_DELAY_MS)

    val obdAutoSkipMs: Long get() = values[KEY_OBD_AUTO_SKIP_MS] as Long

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
            if (!json.has(key)) {
                values[key] = default
                return@forEach
            }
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