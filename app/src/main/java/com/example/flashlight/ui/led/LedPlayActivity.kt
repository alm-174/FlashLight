package com.example.flashlight.ui.led

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.enterImmersiveMode
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivityLedPlayBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

import androidx.activity.OnBackPressedCallback

/** Phát chữ LED toàn màn hình, màn ngang. Chạm màn hình để ẩn/hiện nút đóng. */
@AndroidEntryPoint
class LedPlayActivity : AppCompatActivity() {

    @Inject lateinit var store: LedStore

    private lateinit var binding: ActivityLedPlayBinding

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLedPlayBinding.inflate(layoutInflater)
        setContentView(binding.root)
        enterImmersiveMode()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding.btnClose.setOnClickListener { exitWithAd() }
        binding.rootPlay.setOnClickListener {
            binding.btnClose.animate().alpha(if (binding.btnClose.alpha > 0f) 0f else 1f).start()
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    exitWithAd()
                }
            }
        )

        lifecycleScope.launch {
            val config = store.current()
            binding.marquee.apply {
                text = config.text.ifBlank { getString(R.string.led_text_default) }
                textColor = config.color
                direction = config.direction
                effect = config.effect
                durationMs = config.speedSec * 1000L
                setTextSizeSp(config.fontSize.toFloat())
            }
            config.background?.let { path ->
                val width = resources.displayMetrics.widthPixels.coerceAtLeast(resources.displayMetrics.heightPixels)
                binding.ivBackground.setImageBitmap(LedBackgrounds.decode(this@LedPlayActivity, path, width))
            }
        }

        observeInternet(networkMonitor)
    }


    private fun exitWithAd() {
        AdsManager.showInterThen(this, AdPlacement.INTER_BACK) { finish() }
    }
}
