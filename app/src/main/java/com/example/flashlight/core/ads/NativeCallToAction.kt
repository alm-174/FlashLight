package com.example.flashlight.core.ads

import android.widget.TextView
import com.google.android.gms.ads.nativead.NativeAdView

internal fun NativeAdView.formatNativeCallToAction() {
    val button = callToActionView as? TextView ?: return
    button.setAllCaps(false)
    val label = button.text.toString()
    if (label == "INSTALL") {
        button.text = label.lowercase().replaceFirstChar(Char::uppercaseChar)
    }
}
