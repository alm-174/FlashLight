package com.example.flashlight

import android.app.Application
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.RemoteConfigLoader
import com.example.flashlight.core.ads.utils.logActivityFlow
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        logActivityFlow()
        AppOpenResume.init(this)
        RemoteConfigLoader.fetchOnce(this)
    }
}
