package com.example.flashlight.core.ads.utils

import android.view.View
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.core.ads.AdPlacement

fun AppCompatActivity.setupInterBackToHome(backButton: View) {
    val placement = AdPlacement.INTER_BACK
    InterAdsUtils.preload(this, placement)
    NativeFullAds.preload(this, AdPlacement.NATIVE_FULL_AFTER_INTER)

    val goBack = {
        InterAdsUtils.show(this, placement, nativeFullOnBack = true) {
            finish()
        }
    }

    backButton.setOnClickListener { goBack() }
    onBackPressedDispatcher.addCallback(this) { goBack() }
}
