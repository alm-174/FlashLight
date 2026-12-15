package com.example.flashlight.core.ads

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.ads.admob.AdmobManager
import com.ads.admob.helper.appoppen.AppResumeAdConfig
import com.ads.admob.helper.appoppen.AppResumeAdHelper
import com.example.flashlight.ui.ads.NativeFullAfterInterActivity
import com.example.flashlight.ui.splash.SplashActivity
import com.google.android.gms.ads.AdActivity

object AppOpenResume : Application.ActivityLifecycleCallbacks {
    private val placement = AdPlacement.APP_OPEN_RESUME
    private val processOwner get() = ProcessLifecycleOwner.get()

    private var helper: AppResumeAdHelper? = null
    private var skipNextResume = false

    var blockedByScreen = false
        set(blocked) {
            field = blocked
            if (blocked) {
                helper?.setDisableAppResumeOnScreen()
            } else {
                helper?.setEnableAppResumeOnScreen()
            }
        }

    fun init(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    fun start(activity: Activity) {
        if (helper != null ||
            !AdsInitializer.isReady ||
            !AdConfig.canRequest(activity, placement)
        ) return

        helper = AppResumeAdHelper(
            activity.application,
            processOwner,
            AppResumeAdConfig(
                idAds = placement.unitId,
                listClassInValid = mutableListOf<Class<*>>(
                    SplashActivity::class.java,
                    AdActivity::class.java,
                    NativeFullAfterInterActivity::class.java,
                ),
                canShowAds = AdConfig.isPlacementEnabled(placement),
                canReloadAds = true,
                adPlacement = placement.key,
                loadOnResume = false,
            ),
        ).apply {
            if (blockedByScreen) setDisableAppResumeOnScreen()
            requestAppOpenResume()
        }
    }

    fun skipNext() {
        skipNextResume = true
    }

    fun cancelSkip() {
        skipNextResume = false
    }

    override fun onActivityStarted(activity: Activity) {
        val current = helper ?: return

        if (!AdConfig.canRequest(activity, placement)) {
            stopHelper()
            return
        }

        val appReturningFromBackground =
            processOwner.lifecycle.currentState == Lifecycle.State.CREATED
        val skipThisResume = appReturningFromBackground && skipNextResume
        if (appReturningFromBackground) skipNextResume = false

        val canShow = appReturningFromBackground &&
                !activity.isFinishing &&
                !activity.isDestroyed &&
                activity !is SplashActivity &&
                activity !is AdActivity &&
                activity !is NativeFullAfterInterActivity &&
                !blockedByScreen &&
                !AdmobManager.isShowAdsFullScreen

        current.setRequestAppResumeValid(canShow)

        // Một số callback của thư viện đã tự đánh dấu click quảng cáo.
        if (canShow && skipThisResume && !AdmobManager.isAdsClicked) {
            current.setDisableAppResumeByClickAction()
        }
    }

    override fun onActivityPaused(activity: Activity) {
        if (helper != null && !AdConfig.canRequest(activity, placement)) {
            stopHelper()
        }
    }

    private fun stopHelper() {
        val current = helper ?: return
        helper = null
        current.destroyAds()
        processOwner.lifecycle.removeObserver(current)
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}