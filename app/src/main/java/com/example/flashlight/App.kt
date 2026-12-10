package com.example.flashlight

import android.app.Application
import com.example.flashlight.core.ads.AppOpenManager
import com.example.flashlight.core.ads.RemoteConfigLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppOpenManager.init(this)
        RemoteConfigLoader.fetchOnce(this)
    }
}
