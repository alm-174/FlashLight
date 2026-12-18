package com.example.flashlight.ui.alert.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.flashlight.core.torch.FlashPatterns
import com.example.flashlight.core.torch.TorchController
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.example.flashlight.databinding.ActivityAlertTestBinding
import com.example.flashlight.ui.alert.model.AlertType

@AndroidEntryPoint
class AlertTestActivity : AppCompatActivity(){

    @Inject
    lateinit var torch: TorchController
    private lateinit var binding: ActivityAlertTestBinding

    private val type by lazy { AlertType.valueOf(intent.getStringExtra(EXTRA_TYPE)!!) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityAlertTestBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootTest.fitSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val isCall = type == AlertType.CALL
        binding.layoutCall.isVisible = isCall
        binding.layoutNotification.isVisible = !isCall
        binding.tvNotificationTitle.setText(type.titleRes)
        binding.ivNotificationIcon.setImageResource(type.iconRes)
        binding.notificationIconBg.backgroundTintList = ContextCompat.getColorStateList(this, type.colorRes)

        binding.btnBack.setOnClickListener { finish() }


    }

    override fun onStart() {
        super.onStart()
        val onMs = intent.getIntExtra(EXTRA_ON, 500).toLong()
        val offMs = intent.getIntExtra(EXTRA_OFF, 500).toLong()
        torch.play { FlashPatterns.strobe(onMs, offMs) }
    }

    override fun onStop() {
        super.onStop()
        torch.turnOff()
    }

    companion object {
        private const val EXTRA_TYPE = "type"
        private const val EXTRA_ON = "on"
        private const val EXTRA_OFF = "off"

        fun newIntent(context: Context, type: AlertType, onMs: Int, offMs: Int): Intent =
            Intent(context, AlertTestActivity::class.java)
                .putExtra(EXTRA_TYPE, type.name)
                .putExtra(EXTRA_ON, onMs)
                .putExtra(EXTRA_OFF, offMs)
    }
}