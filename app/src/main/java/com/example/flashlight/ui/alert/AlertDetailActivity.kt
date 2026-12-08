package com.example.flashlight.ui.alert

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.CompoundButton
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.core.ads.startOutsideApp
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityAlertDetailBinding
import kotlinx.coroutines.launch
import androidx.core.view.isVisible
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.ui.applyGlowThumb
import com.example.flashlight.core.ui.fitSystemBars
import com.google.android.material.slider.Slider
import java.util.Locale

@AndroidEntryPoint
class AlertDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlertDetailBinding
    private val viewModel: AlertDetailViewModel by viewModels()
    private var draggingSlider = false
    private var pendingEnable = false

    private val switchListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        onSwitchChanged(isChecked)
    }



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityAlertDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootDetail.fitSystemBars()

        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)
        AdsManager.preloadInter(this, AdPlacement.INTER_BACK)


        val type = viewModel.type
        binding.header.tvTitle.setText(type.titleRes)
        binding.header.btnBack.setOnClickListener { exitWithAd() }
        binding.circle.backgroundTintList = ContextCompat.getColorStateList(this, type.colorRes)
        binding.ivIcon.setImageResource(type.detailIconRes)
        binding.rowSelectApp.isVisible = type.hasAppSelection

        binding.rowSelectApp.setOnClickListener {
            startActivity(Intent(this, SelectAppActivity::class.java))
        }

        binding.btnTest.setOnClickListener {
            val c = viewModel.config.value
            startActivity(AlertTestActivity.newIntent(this, type, c.onMs, c.offMs))
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    exitWithAd()
                }
            }
        )

        setupSliders()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.collect { render(it) }
            }
        }
    }


    override fun onResume() {
        super.onResume()
        // Quay về từ màn Cài đặt: nếu vừa cấp quyền và trước đó người dùng muốn bật → bật luôn
        if (pendingEnable && NotificationAccess.isGranted(this)) {
            viewModel.setEnabled(true)
        }
        pendingEnable = false
        render(viewModel.config.value)
    }

    private fun setupSliders() {
        binding.sliderOn.applyGlowThumb()
        binding.sliderOff.applyGlowThumb()
        binding.sliderOn.addOnChangeListener { _, v, _ -> binding.tvOnValue.text = formatSeconds(v.toInt()) }
        binding.sliderOff.addOnChangeListener { _, v, _ -> binding.tvOffValue.text = formatSeconds(v.toInt()) }


        val saveOnRelease = object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) { draggingSlider = true }
            override fun onStopTrackingTouch(slider: Slider) {
                draggingSlider = false
                if (slider == binding.sliderOn) viewModel.setOnMs(slider.value.toInt())
                else viewModel.setOffMs(slider.value.toInt())
            }
        }
        binding.sliderOn.addOnSliderTouchListener(saveOnRelease)
        binding.sliderOff.addOnSliderTouchListener(saveOnRelease)
    }

    private fun render(config: AlertTypeConfig) {
        val on = config.enabled
        binding.tvStatus.setText(if (on) R.string.alert_status_on else R.string.alert_status_off)
        binding.switchStatus.setOnCheckedChangeListener(null)
        binding.switchStatus.isChecked = on
        binding.switchStatus.setOnCheckedChangeListener(switchListener)

        if (!draggingSlider) {
            binding.sliderOn.value = snap(config.onMs)
            binding.sliderOff.value = snap(config.offMs)
            binding.tvOnValue.text = formatSeconds(config.onMs)
            binding.tvOffValue.text = formatSeconds(config.offMs)
        }
    }

    private fun onSwitchChanged(isChecked: Boolean) {
        when {
            !isChecked -> viewModel.setEnabled(false)
            NotificationAccess.isGranted(this) -> viewModel.setEnabled(true)
            else -> {
                render(viewModel.config.value)      // trả công tắc về OFF
                askNotificationAccess()
            }
        }
    }

    private fun askNotificationAccess() {
        AlertDialog.Builder(this)
            .setTitle(R.string.alert_access_title)
            .setMessage(getString(R.string.alert_access_message, getString(R.string.app_name)))
            .setPositiveButton(R.string.alert_access_open) { _, _ ->
                pendingEnable = true
                startOutsideApp(NotificationAccess.settingsIntent())
            }
            .setNegativeButton(R.string.ft_cancel, null)
            .show()
    }

    private fun exitWithAd() {
        AdsManager.showInterThen(this, AdPlacement.INTER_BACK) { finish() }
    }
    private fun snap(ms: Int): Float =
        ((ms / 100) * 100).coerceIn(AlertConfig.MIN_MS, AlertConfig.MAX_MS).toFloat()

    private fun formatSeconds(ms: Int) = String.format(Locale.US, "%.1fs", ms / 1000f)

    companion object {
        const val EXTRA_TYPE = "extra_alert_type"

        fun newIntent(context: Context, type: AlertType): Intent =
            Intent(context, AlertDetailActivity::class.java).putExtra(EXTRA_TYPE, type.name)
    }
}