package com.example.flashlight.ui.alert

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.CompoundButton
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityAlertDetailBinding
import kotlinx.coroutines.launch
import androidx.core.view.isVisible
import com.example.flashlight.R
import com.example.flashlight.core.ui.fitSystemBars
import com.google.android.material.slider.Slider
import java.util.Locale

@AndroidEntryPoint
class AlertDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlertDetailBinding
    private val viewModel: AlertDetailViewModel by viewModels()
    private var draggingSlider = false

    private val switchListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        viewModel.setEnabled(isChecked)            // giai đoạn 6 sẽ thay bằng onSwitchChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityAlertDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootDetail.fitSystemBars()

        val type = viewModel.type
        binding.header.tvTitle.setText(type.titleRes)
        binding.header.btnBack.setOnClickListener { finish() }
        binding.circle.backgroundTintList = ContextCompat.getColorStateList(this, type.colorRes)
        binding.ivIcon.setImageResource(type.iconRes)
        binding.rowSelectApp.isVisible = type.hasAppSelection
        // rowSelectApp → SelectAppActivity (giai đoạn 7), btnTest → AlertTestActivity (giai đoạn 5)

        binding.btnTest.setOnClickListener {
            val c = viewModel.config.value
            startActivity(AlertTestActivity.newIntent(this, type, c.onMs, c.offMs))
        }

        setupSliders()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.collect { render(it) }
            }
        }
    }

    private fun setupSliders() {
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
        val on = config.enabled                    // giai đoạn 6: && NotificationAccess.isGranted(this)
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

    private fun snap(ms: Int): Float =
        ((ms / 100) * 100).coerceIn(AlertConfig.MIN_MS, AlertConfig.MAX_MS).toFloat()

    private fun formatSeconds(ms: Int) = String.format(Locale.US, "%.1fs", ms / 1000f)

    companion object {
        const val EXTRA_TYPE = "extra_alert_type"

        fun newIntent(context: Context, type: AlertType): Intent =
            Intent(context, AlertDetailActivity::class.java).putExtra(EXTRA_TYPE, type.name)
    }
}