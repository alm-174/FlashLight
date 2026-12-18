package com.example.flashlight.ui.edge.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.flashlight.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.flashlight.ui.edge.util.DisplayMode
import com.example.flashlight.ui.edge.util.EdgePlace
import com.example.flashlight.ui.edge.util.EdgePlaceDetector
import com.example.flashlight.ui.edge.util.EdgePreviewState
import com.example.flashlight.ui.edge.util.EdgeStore
import com.example.flashlight.ui.edge.view.EdgeLightingView

@AndroidEntryPoint
class EdgeOverlayService : Service() {

    @Inject
    lateinit var store: EdgeStore

    @Inject
    lateinit var previewState: EdgePreviewState

    @Inject
    lateinit var placeDetector: EdgePlaceDetector

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var overlayContainer: FrameLayout? = null
    private var edgeView: EdgeLightingView? = null

    // Tăng bộ đếm mỗi khi có sự kiện bật/tắt/mở khoá màn hình để làm mới luồng theo dõi ngay lập tức.
    private val screenEvents = MutableStateFlow(0)
    private var receiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            screenEvents.value++
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val place: Flow<EdgePlace> = screenEvents
        .flatMapLatest {
            flow {
                var current = placeDetector.currentPlace()
                emit(current)
                // Chỉ kiểm tra mỗi 1 giây khi màn đang bật và không khoá để phát hiện chuyển app, tiết kiệm pin.
                while (current != EdgePlace.SCREEN_OFF && current != EdgePlace.LOCK) {
                    delay(1_000L)
                    current = placeDetector.currentPlace()
                    emit(current)
                }
            }
        }
        .distinctUntilChanged()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        registerScreenReceiver()
        addOverlay()
        scope.launch {
            combine(store.flow, place, previewState.visible) { config, currentPlace, previewVisible ->
                Triple(config, currentPlace, previewVisible)
            }.collect { (config, currentPlace, previewVisible) ->
                if (!config.enabled || config.displayModes.isEmpty()) {
                    stopSelf()
                    return@collect
                }
                val modes = config.displayModes
                // Ẩn khi đang mở màn xem trước hoặc đang tắt màn hình / ở trong chính app Flashlight.
                val show = !previewVisible && when (currentPlace) {
                    EdgePlace.SCREEN_OFF, EdgePlace.OWN_APP -> false
                    EdgePlace.LOCK -> DisplayMode.LOCK in modes
                    EdgePlace.HOME -> DisplayMode.HOME in modes
                    EdgePlace.APPS -> DisplayMode.OVERLAY in modes
                }
                Log.d(TAG, "place=$currentPlace preview=$previewVisible modes=$modes show=$show")
                edgeView?.let { view ->
                    // GONE dừng vẽ và postInvalidateOnAnimation trên view con, trong khi container giữ sẵn cửa sổ.
                    view.visibility = if (show) View.VISIBLE else View.GONE
                    view.setConfig(config)
                }
            }
        }
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        // Broadcast màn hình/mở khoá do hệ thống gửi, dùng RECEIVER_EXPORTED để không bị chặn trên một số máy OEM.
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
    }

    private fun addOverlay() {
        val wm = getSystemService(WindowManager::class.java)
        val view = EdgeLightingView(this).apply { visibility = View.GONE }
        // Bọc trong FrameLayout luôn VISIBLE làm root cửa sổ để WindowManager giữ sẵn kích thước & Surface;
        // nếu gắn trực tiếp view ở trạng thái GONE làm root, một số máy không vẽ lại khi chuyển sang VISIBLE.
        val container = FrameLayout(this).apply {
            addView(
                view,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(container, params)
        overlayContainer = container
        edgeView = view
    }

    // Nâng cấp EdgeOverlayService từ dịch vụ nền thông thường lên dịch vụ ưu tiên cao.
    private fun startAsForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.edge_notification_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flashlight)
            .setContentTitle(getString(R.string.edge_title))
            .setContentText(getString(R.string.edge_notification_text))
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0

        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    override fun onDestroy() {
        scope.cancel()
        if (receiverRegistered) {
            unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
        overlayContainer?.let { getSystemService(WindowManager::class.java).removeView(it) }
        overlayContainer = null
        edgeView = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "EdgeOverlay"
        private const val CHANNEL_ID = "edge_lighting"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) =
            ContextCompat.startForegroundService(context, Intent(context, EdgeOverlayService::class.java))

        fun stop(context: Context) =
            context.stopService(Intent(context, EdgeOverlayService::class.java))
    }
}