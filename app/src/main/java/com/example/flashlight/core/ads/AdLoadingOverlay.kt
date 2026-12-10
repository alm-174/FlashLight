package com.example.flashlight.core.ads

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import com.example.flashlight.R

object AdLoadingOverlay {
    fun show(activity: Activity): View? {
        val root = activity.window.decorView as? ViewGroup ?: return null
        val overlay = activity.layoutInflater.inflate(R.layout.view_ad_loading, root, false)
        root.addView(overlay)
        return overlay
    }

    fun hide(overlay: View?) {
        (overlay?.parent as? ViewGroup)?.removeView(overlay)
    }
}
