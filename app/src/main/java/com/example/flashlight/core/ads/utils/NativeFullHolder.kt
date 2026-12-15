package com.example.flashlight.core.ads.utils

import com.ads.admob.data.ContentAd

/**
 * Giữ native full (sau inter) đã load để chuyển từ màn gọi sang [com.example.flashlight.ui.ads.NativeFullAfterInterActivity].
 * Không truyền qua Intent. Không giữ Activity/Context.
 */
object NativeFullHolder {
    var ad: ContentAd? = null
        private set

    /** Mốc (elapsedRealtime) được phép đóng, giữ lại để xoay màn hình không reset đếm ngược. */
    var closeAtMs: Long? = null

    fun put(newAd: ContentAd) {
        clear()
        ad = newAd
    }

    fun clear() {
        NativeAdsUtils.release(ad)
        ad = null
        closeAtMs = null
    }
}
