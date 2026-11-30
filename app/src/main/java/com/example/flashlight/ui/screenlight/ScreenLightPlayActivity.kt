package com.example.flashlight.ui.screenlight

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.core.ui.enterImmersiveMode
import com.example.flashlight.databinding.ActivityScreenLightPlayBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Màn hình phát sáng toàn màn hình.
 *  - FLAG_KEEP_SCREEN_ON: không tự tắt màn hình khi đang dùng làm đèn.
 *  - screenBrightness: chỉ đổi độ sáng CỦA CỬA SỔ NÀY, thoát ra là máy về độ sáng cũ,
 *    nên không cần quyền WRITE_SETTINGS.
 * Chạm vào màn hình để ẩn/hiện nút đóng.
 */
@AndroidEntryPoint
class ScreenLightPlayActivity : AppCompatActivity() {

    @Inject lateinit var store: ScreenLightStore

    private lateinit var binding: ActivityScreenLightPlayBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScreenLightPlayBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enterImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding.btnClose.setOnClickListener { finish() }
        binding.rootPlay.setOnClickListener {
            binding.btnClose.animate().alpha(if (binding.btnClose.alpha > 0f) 0f else 1f).start()
        }

        lifecycleScope.launch {
            val config = store.current()
            binding.rootPlay.setBackgroundColor(config.color)
            window.attributes = window.attributes.apply {
                screenBrightness = (config.brightness / 100f).coerceIn(0.05f, 1f)
            }
        }
    }
}