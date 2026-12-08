package com.example.flashlight.ui.alert

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.observeInternet
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityFlashAlertBinding
import javax.inject.Inject
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.ViewAlertItemBinding

@AndroidEntryPoint
class FlashAlertActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFlashAlertBinding

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityFlashAlertBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootAlert.fitSystemBars()

        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)

        binding.header.tvTitle.setText(R.string.alert_title)
        binding.header.btnBack.setOnClickListener { finish() }

        bindItem(binding.itemCalls, AlertType.CALL)
        bindItem(binding.itemSms, AlertType.SMS)
        bindItem(binding.itemNotification, AlertType.NOTIFICATION)

        observeInternet(networkMonitor)
    }

    private fun bindItem(item: ViewAlertItemBinding, type: AlertType) {
        item.ivIcon.setImageResource(type.iconRes)
        item.ivIcon.setImageResource(type.iconRes)
        item.tvTitle.setText(type.titleRes)
        item.tvSubtitle.setText(type.subtitleRes)
        item.root.setOnClickListener {
            startActivity(AlertDetailActivity.newIntent(this, type))
        }
    }
}