package com.example.flashlight.core.ads

import android.app.Activity
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

object ConsentManager {

    private const val TAG = "Ads"

    private fun info(context: Context): ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    fun canRequestAds(context: Context): Boolean = info(context).canRequestAds()

    private fun debugSettings(activity: Activity): ConsentDebugSettings =
        ConsentDebugSettings.Builder(activity)
            .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
            // Máy thật: dán mã hash lấy từ Logcat
            // .addTestDeviceHashedId("MA_HASH_TU_LOGCAT")
            .build()

    fun gather(activity: Activity, onDone: (canRequestAds: Boolean) -> Unit) {
        val isDebug = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val params = ConsentRequestParameters.Builder().apply {
            if (isDebug) setConsentDebugSettings(debugSettings(activity))
        }.build()

        val consentInfo = info(activity)
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {   // (1) Cập nhật thành công → hiện form nếu cần
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    formError?.let { Log.w(TAG, "Consent form: ${it.errorCode} ${it.message}") }
                    Log.d(TAG, "Consent xong, canRequestAds = ${consentInfo.canRequestAds()}")
                    onDone(consentInfo.canRequestAds())
                }
            },
            { requestError ->   // (2) Lỗi (mất mạng...) → dùng trạng thái lần trước, KHÔNG chặn app
                Log.w(TAG, "Consent update lỗi: ${requestError.errorCode} ${requestError.message}")
                onDone(consentInfo.canRequestAds())
            }
        )
    }

    fun isPrivacyOptionsRequired(context: Context): Boolean =
        info(context).privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            formError?.let { Log.w(TAG, "Privacy form: ${it.message}") }
            onDone()
        }
    }

    fun resetForTesting(context: Context) {
        info(context).reset()
    }
}