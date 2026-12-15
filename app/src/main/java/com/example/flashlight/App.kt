package com.example.flashlight

import android.app.Application
import com.example.flashlight.core.ads.AdsModeOverride
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.RemoteConfigLoader
import com.example.flashlight.core.ads.utils.logActivityFlow
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        setDebugUserType()
        logActivityFlow()
        AppOpenResume.init(this)
        RemoteConfigLoader.fetchOnce(this)
    }

    private fun setDebugUserType() {
        if (!BuildConfig.DEBUG) return
        AdsModeOverride.DEBUG_USER_TYPE?.let { userType ->
            FirebaseAnalytics.getInstance(this).setUserProperty("user_type", userType)
        }
    }
}
