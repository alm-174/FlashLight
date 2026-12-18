package com.example.flashlight.core.ads

import android.app.Application
import com.ads.admob.admob.AdmobFactory
import com.ads.admob.config.AfAdConfig
import com.ads.admob.config.AfAdjustConfig
import com.ads.admob.config.NetworkProvider
import com.ads.admob.listener.AdmobCallBack
import java.util.concurrent.atomic.AtomicBoolean
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


object AdsInitializer {

    private const val ADJUST_TOKEN = "b4qhp5t99hts"
    private const val ADJUST_REVENUE_TOKEN = "b1ba62"
    private val started = AtomicBoolean(false)

    @Volatile
    var isReady = false
        private set

    fun init(app: Application, onReady: () -> Unit) {

        if (!started.compareAndSet(false, true)) {
            if (isReady) onReady()
            else pending += onReady
            return
        }

        CoroutineScope(Dispatchers.Main).launch {
            RemoteConfigLoader.awaitConfigForSdk()
            startSdk(app, onReady)
        }
    }

    private fun startSdk(app: Application, onReady: () -> Unit) {
        val adjust = AfAdjustConfig.Build(
            adjustToken = ADJUST_TOKEN,
            adRevenueKey = ADJUST_REVENUE_TOKEN,
            environmentProduct = false
        ).build()

        val config = AfAdConfig.Builder(
            afAdjustConfig = adjust
        )
            .intervalBetweenInterstitial(AdConfig.interIntervalMs)
            .buildVariantProduce(false)
            .mediationProvider(NetworkProvider.ADMOB)
            .build()

        AdmobFactory.INSTANCE.initAdmob(
            app,
            config,
            adCallback = object : AdmobCallBack {

                override fun initialized() {
                    Log.d("AdsInitializer", "Admob initialized")

                    CoroutineScope(Dispatchers.Main).launch {
                        RemoteConfigLoader.onAdjustInitialized()
                        isReady = true
                        onReady()
                        pending.forEach { it() }
                        pending.clear()
                    }
                }
            }
        )
    }

    private val pending = mutableListOf<() -> Unit>()
}
