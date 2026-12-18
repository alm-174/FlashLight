package com.example.flashlight.ui.edge.util

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Vị trí hiện tại của thiết bị để quyết định có hiển thị viền Edge hay không. */
enum class EdgePlace { SCREEN_OFF, LOCK, HOME, APPS, OWN_APP }

@Singleton
class EdgePlaceDetector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val keyguardManager = context.getSystemService(KeyguardManager::class.java)
    private val usageStatsManager = context.getSystemService(UsageStatsManager::class.java)
    private val appOpsManager = context.getSystemService(AppOpsManager::class.java)

    // Lưu gói app trên cùng gần nhất vì queryEvents trong 10 giây có thể rỗng nếu người dùng đứng yên lâu ở 1 màn.
    @Volatile
    private var lastForegroundPackage: String? = null

    // Cache tên gói Launcher mặc định để không phải resolve lại mỗi giây.
    private val launcherPackage: String? by lazy {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager
            .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo
            ?.packageName
    }

    fun currentPlace(): EdgePlace {
        if (!powerManager.isInteractive) return EdgePlace.SCREEN_OFF
        if (keyguardManager.isKeyguardLocked) return EdgePlace.LOCK

        val foreground = foregroundPackage()
        return when {
            foreground == context.packageName -> EdgePlace.OWN_APP
            foreground != null && foreground == launcherPackage -> EdgePlace.HOME
            else -> EdgePlace.APPS
        }
    }

    private fun foregroundPackage(): String? {
        if (!hasUsageAccess()) {
            lastForegroundPackage = null
            return null
        }
        val now = System.currentTimeMillis()
        val events = usageStatsManager.queryEvents(now - 10_000L, now)
        val event = UsageEvents.Event()
        val targetType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }
        var latestPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == targetType && !event.packageName.isNullOrEmpty()) {
                latestPkg = event.packageName
            }
        }
        if (latestPkg != null) {
            lastForegroundPackage = latestPkg
        }
        return lastForegroundPackage
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccess(): Boolean {
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOpsManager.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            appOpsManager.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
}
