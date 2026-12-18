package com.example.flashlight.ui.alert.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.InterAdsUtils
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.setupInterBackToHome
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.observeInternet
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityFlashAlertBinding
import javax.inject.Inject
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.ViewAlertItemBinding
import com.example.flashlight.ui.alert.model.AlertType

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

        NativeAdsUtils.bind(this, AdPlacement.NATIVE_ALL, binding.nativeContainer)

        binding.header.tvTitle.setText(R.string.alert_title)
        setupInterBackToHome(binding.header.btnBack)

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
            InterAdsUtils.loadAndShow(this, this, AdPlacement.INTER_CLICK) {
                startActivity(AlertDetailActivity.newIntent(this, type))
            }
        }
    }
}