package com.example.flashlight.core.ads

/**
 * Chế độ quảng cáo dùng để test. Đổi [MODE] rồi build lại.
 *
 * - AUTO: theo Remote Config (config_ads)
 * - FORCE_NORMAL: ép chế độ Normal
 * - FORCE_FULL: ép chế độ Full
 *
 * Bản release (BuildConfig.DEBUG = false) LUÔN bỏ qua giá trị này và dùng Remote Config.
 */
object AdsModeOverride {
    val MODE: AdsMode = AdsMode.FORCE_NORMAL
}
