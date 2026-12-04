package com.example.flashlight

import android.app.Application
import android.util.Log
import com.google.android.gms.ads.MobileAds
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HiltAndroidApp
class App : Application(){
    override fun onCreate() {
        super.onCreate()
        // Khởi động SDK quảng cáo 1 lần cho cả app, trên luồng nền
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@App) {
                Log.d("ADS", "SDK khởi động xong")
            }
        }
    }
}
