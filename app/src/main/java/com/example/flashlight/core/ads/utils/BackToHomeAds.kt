package com.example.flashlight.core.ads.utils

import android.view.View
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.ui.ads.activity.NativeFullAfterInterActivity

fun AppCompatActivity.setupInterBackToHome(backButton: View) {
    val placement = AdPlacement.INTER_BACK
    val goBack = {
        var nativeRequested = false
        InterAdsUtils.loadAndShow(
            this,
            this,
            placement,
            onShow = {
                nativeRequested = true
                NativeFullAds.preload(this, AdPlacement.NATIVE_FULL_AFTER_INTER)
            },
        ) {
            val opened = nativeRequested && NativeFullAfterInterActivity.launchIfReady(
                host = this,
                destination = null,
                finishHost = true,
            )
            if (!opened) {
                if (nativeRequested) NativeAdsUtils.destroy(AdPlacement.NATIVE_FULL_AFTER_INTER)
                finish()
            }
        }
    }

    backButton.setOnClickListener { goBack() }
    onBackPressedDispatcher.addCallback(this) { goBack() }
}
