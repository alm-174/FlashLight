package com.example.flashlight.core.ads

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.adjust.sdk.Adjust
import com.example.flashlight.BuildConfig
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigFetchThrottledException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object RemoteConfigLoader {

    private const val TAG = "AdsConfig"
    private const val KEY_ORGANIC = "ad_config_organic"
    private const val KEY_PAID = "ad_config_paid"
    private const val ATTRIBUTION_PREFS = "adjust_attribution"
    private const val KEY_NETWORK = "network"
    private const val ATTRIBUTION_TIMEOUT_MS = 3_000L
    private const val SDK_CONFIG_WAIT_MS = 8_000L
    private const val FETCH_INTERVAL_RELEASE_SEC = 3_600L
    private const val MAX_ATTEMPTS = 3
    private const val RETRY_DELAY_MS = 4_000L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Main)
    private val initialFetchFinished = CompletableDeferred<Unit>()
    private val firstFetchApplied = CompletableDeferred<Unit>()
    private val attributionRead = CompletableDeferred<Unit>()
    private lateinit var appContext: Context
    private var started = false
    private var network: String? = null
    private var attributionDeadlineMs = 0L
    private var sdkConfigDeadlineMs = 0L
    private var reportedUserType: String? = null

    suspend fun awaitInitialFetch() = initialFetchFinished.await()

    internal suspend fun awaitConfigForSdk() {
        val remainingMs = sdkConfigDeadlineMs - SystemClock.elapsedRealtime()
        if (remainingMs > 0L) withTimeoutOrNull(remainingMs) { firstFetchApplied.await() }
    }

    /** Gọi một lần từ Application.onCreate(). */
    fun fetchOnce(context: Context) {
        if (started) return
        started = true
        sdkConfigDeadlineMs = SystemClock.elapsedRealtime() + SDK_CONFIG_WAIT_MS
        appContext = context.applicationContext
        network = attributionPreferences().getString(KEY_NETWORK, null)

        val rc = FirebaseRemoteConfig.getInstance()
        applySelectedConfig(rc, reason = "startup-cache")
        val settings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(if (BuildConfig.DEBUG) 0L else FETCH_INTERVAL_RELEASE_SEC)
            .build()

        rc.setConfigSettingsAsync(settings)
            .continueWithTask { rc.setDefaultsAsync(defaultsForFirebase()) }
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    Log.w(TAG, "Không đặt được Remote Config defaults", task.exception)
                }
                fetchWithRetry(rc, attempt = 1)
            }
    }

    /** Gọi trên main thread sau khi thư viện đã gọi Adjust.initSdk(). */
    internal suspend fun onAdjustInitialized() {
        if (AdConfig.debugOverride != AdsMode.AUTO) return
        if (attributionDeadlineMs == 0L) {
            attributionDeadlineMs = SystemClock.elapsedRealtime() + ATTRIBUTION_TIMEOUT_MS
            Adjust.getAttribution { attribution ->
                val resolved = attribution?.network?.trim()?.takeIf { it.isNotEmpty() }
                if (resolved != null && resolved != network) {
                    network = resolved
                    attributionPreferences().edit().putString(KEY_NETWORK, resolved).apply()
                    reloadForUserType()
                }
                attributionRead.complete(Unit)
            }
        }
        awaitAttributionIfPending()
    }

    fun reloadForUserType() {
        if (!started) return
        applySelectedConfig(FirebaseRemoteConfig.getInstance(), reason = "attribution")
    }

    private fun attributionPreferences() =
        appContext.getSharedPreferences(ATTRIBUTION_PREFS, Context.MODE_PRIVATE)

    private suspend fun awaitAttributionIfPending() {
        if (AdConfig.debugOverride != AdsMode.AUTO || network != null || attributionDeadlineMs == 0L) return
        val remainingMs = attributionDeadlineMs - SystemClock.elapsedRealtime()
        if (remainingMs > 0L) withTimeoutOrNull(remainingMs) { attributionRead.await() }
    }

    private fun defaultsForFirebase(): Map<String, Any> {
        val json = AdConfig.defaultsJson()
        return mapOf(KEY_ORGANIC to json, KEY_PAID to json)
    }

    private fun fetchWithRetry(rc: FirebaseRemoteConfig, attempt: Int) {
        rc.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                scope.launch {
                    // Nếu Adjust chưa init, dùng cache/Organic ngay để SDK có thể khởi tạo sau consent.
                    awaitAttributionIfPending()
                    applySelectedConfig(rc, "fetch attempt=$attempt success=true activated=${task.result}")
                    firstFetchApplied.complete(Unit)
                    initialFetchFinished.complete(Unit)
                }
                return@addOnCompleteListener
            }

            val error = task.exception
            applySelectedConfig(rc, "fetch attempt=$attempt success=false activated=false")
            firstFetchApplied.complete(Unit)
            when {
                error is FirebaseRemoteConfigFetchThrottledException -> {
                    Log.w(TAG, "Firebase giới hạn fetch, dùng cache hoặc mặc định")
                    initialFetchFinished.complete(Unit)
                }
                attempt < MAX_ATTEMPTS -> {
                    Log.w(TAG, "Fetch lỗi lần $attempt, thử lại sau ${RETRY_DELAY_MS}ms", error)
                    mainHandler.postDelayed({ fetchWithRetry(rc, attempt + 1) }, RETRY_DELAY_MS)
                }
                else -> {
                    Log.w(TAG, "Fetch lỗi $MAX_ATTEMPTS lần, dùng cache hoặc mặc định", error)
                    initialFetchFinished.complete(Unit)
                }
            }
        }
    }

    private fun applySelectedConfig(rc: FirebaseRemoteConfig, reason: String) {
        AdConfig.attributedOrganicUser = network?.contains("organic", ignoreCase = true) ?: true
        val organic = AdConfig.isOrganicUser
        val key = if (organic) KEY_ORGANIC else KEY_PAID
        val value = rc.getValue(key)
        val raw = value.asString().ifBlank { AdConfig.defaultsJson() }
        AdConfig.applyRemoteJson(raw)

        val userType = if (organic) "organic" else "paid"
        if (reportedUserType != userType) {
            FirebaseAnalytics.getInstance(appContext).setUserProperty("user_type", userType)
            reportedUserType = userType
        }

        if (BuildConfig.DEBUG) {
            val source = when (value.source) {
                FirebaseRemoteConfig.VALUE_SOURCE_STATIC -> "STATIC"
                FirebaseRemoteConfig.VALUE_SOURCE_DEFAULT -> "DEFAULT"
                FirebaseRemoteConfig.VALUE_SOURCE_REMOTE -> "REMOTE"
                else -> "UNKNOWN(${value.source})"
            }
            Log.d(TAG, "$reason key=$key network=$network isOrganicUser=$organic source=$source raw=$raw")
            Log.d(
                TAG,
                "key=$key config_ads=${AdConfig.adsEnabled} isFullAds=${AdConfig.isFullAds} " +
                    "interval_between_interstitial=${AdConfig.interIntervalMs} DEBUG_FORCE=${AdConfig.debugOverride}",
            )
        }
    }
}
