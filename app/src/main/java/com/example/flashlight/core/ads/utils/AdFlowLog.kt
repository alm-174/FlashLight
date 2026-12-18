package com.example.flashlight.core.ads.utils

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.example.flashlight.BuildConfig

/** Log tạm để đo thời gian luồng inter → native full → màn tiếp theo. Chỉ chạy ở bản debug. */
internal fun adFlow(message: String) {
    if (BuildConfig.DEBUG) Log.d("AdFlow", "[${SystemClock.elapsedRealtime()}] $message")
}

internal fun Application.logActivityFlow() {
    if (!BuildConfig.DEBUG) return
    registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
        private fun log(a: Activity, event: String) = adFlow("${a.javaClass.simpleName}.$event")
        override fun onActivityCreated(a: Activity, s: Bundle?) = log(a, "onCreate")
        override fun onActivityStarted(a: Activity) = log(a, "onStart")
        override fun onActivityResumed(a: Activity) = log(a, "onResume")
        override fun onActivityPaused(a: Activity) = log(a, "onPause")
        override fun onActivityStopped(a: Activity) = log(a, "onStop")
        override fun onActivityDestroyed(a: Activity) = log(a, "onDestroy")
        override fun onActivitySaveInstanceState(a: Activity, o: Bundle) = Unit
    })
}
