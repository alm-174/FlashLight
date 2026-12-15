package com.example.flashlight.core.ads.utils

import androidx.annotation.MainThread
import com.ads.admob.AdmobManager

@MainThread
internal fun tryReserveFullscreenAd(): Boolean = synchronized(AdmobManager) {
    if (AdmobManager.isShowAdsFullScreen) return@synchronized false
    AdmobManager.adsShowFullScreen()
    true
}

@MainThread
internal fun releaseFullscreenAd() {
    synchronized(AdmobManager) { AdmobManager.adsFullScreenDismiss() }
}
