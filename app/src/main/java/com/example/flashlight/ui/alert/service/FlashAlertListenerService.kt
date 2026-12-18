// Giữ tên component đã đăng ký để bảo toàn quyền đọc thông báo khi cập nhật app.
package com.example.flashlight.ui.alert

import android.app.Notification
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.flashlight.core.torch.FlashPatterns
import com.example.flashlight.core.torch.TorchController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.alert.model.AlertType
import com.example.flashlight.ui.alert.util.AlertConfig
import com.example.flashlight.ui.alert.util.AlertStore

@AndroidEntryPoint
class FlashAlertListenerService : NotificationListenerService() {

    @Inject
    lateinit var store: AlertStore
    @Inject lateinit var torch: TorchController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile private var config = AlertConfig()
    private var collectJob: Job? = null
    private var stopJob: Job? = null
    private var ringingKey: String? = null

    override fun onListenerConnected() {
        collectJob?.cancel()
        collectJob = scope.launch { store.flow.collect { config = it } }
    }

    override fun onListenerDisconnected() {
        collectJob?.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val type = classify(sbn) ?: return
        val c = config[type]
        if (!c.enabled) return
        if (type != AlertType.CALL && n.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        val pattern = FlashPatterns.strobe(c.onMs.toLong(), c.offMs.toLong())
        if (type == AlertType.CALL) {
            ringingKey = sbn.key
            torch.play { pattern }
            stopAfter(60_000)
        } else {
            torch.play(repeat = 3) { pattern }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == ringingKey) {
            ringingKey = null
            torch.turnOff()
        }
    }

    private fun classify(sbn: StatusBarNotification): AlertType? {
        val n = sbn.notification
        return when {
            n.category == Notification.CATEGORY_CALL -> AlertType.CALL
            sbn.packageName == Telephony.Sms.getDefaultSmsPackage(this) -> AlertType.SMS
            sbn.packageName in config.selectedApps -> AlertType.NOTIFICATION
            else -> null
        }
    }

    private fun stopAfter(ms: Long) {
        stopJob?.cancel()
        stopJob = scope.launch {
            delay(ms)
            if (ringingKey != null) {
                ringingKey = null
                torch.turnOff()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}