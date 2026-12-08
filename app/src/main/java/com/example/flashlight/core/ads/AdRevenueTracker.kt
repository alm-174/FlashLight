package com.example.flashlight.core.ads

import android.util.Log
import com.google.android.gms.ads.OnPaidEventListener
import com.google.android.gms.ads.ResponseInfo

object AdRevenueTracker {

    fun listener(placement: AdPlacement, responseInfo: () -> ResponseInfo?) =
        OnPaidEventListener { value ->
            val revenue = value.valueMicros / 1_000_000.0
            val source = responseInfo()?.loadedAdapterResponseInfo?.adSourceName ?: "unknown"
            Log.d(
                "AdRevenue",
                "placement=${placement.key} format=${placement.format} " +
                    "revenue=$revenue ${value.currencyCode} precision=${value.precisionType} source=$source"
            )
        }
}
