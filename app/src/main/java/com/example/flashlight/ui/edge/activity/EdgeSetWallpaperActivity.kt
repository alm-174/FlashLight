package com.example.flashlight.ui.edge.activity

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsInitializer
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.utils.RewardAdsUtils
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.ActivityEdgeSetWallpaperBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject
import com.example.flashlight.ui.edge.service.EdgeOverlayService
import com.example.flashlight.ui.edge.util.DisplayMode
import com.example.flashlight.ui.edge.util.EdgePlaceDetector
import com.example.flashlight.ui.edge.util.EdgePreviewState
import com.example.flashlight.ui.edge.util.EdgeStore

@AndroidEntryPoint
class EdgeSetWallpaperActivity : AppCompatActivity() {
    @Inject lateinit var edgeStore: EdgeStore
    @Inject lateinit var networkMonitor: NetworkMonitor
    @Inject lateinit var placeDetector: EdgePlaceDetector
    @Inject lateinit var previewState: EdgePreviewState

    private lateinit var binding: ActivityEdgeSetWallpaperBinding
    private var modes: Set<DisplayMode> = emptySet()
    private var settingsSaved = false
    private var waitingForUsageChoice = false
    private var usageDialog: AlertDialog? = null

    private val overlaySettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(this)) {
                lifecycleScope.launch {
                    lifecycle.withResumed {
                        if (!isFinishing) startEffect()
                    }
                }
            } else {
                finish()
            }
        }

    private val usageSettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modes = intent.getStringArrayListExtra(EXTRA_MODES).orEmpty()
            .mapNotNull { name -> DisplayMode.entries.firstOrNull { it.name == name } }
            .toSet()
        if (modes.isEmpty()) {
            finish()
            return
        }

        enableDarkEdgeToEdge()
        binding = ActivityEdgeSetWallpaperBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.controls.fitSystemBars()

        settingsSaved = savedInstanceState?.getBoolean(STATE_SETTINGS_SAVED) == true
        binding.btnSetWallpaper.isEnabled = !settingsSaved
        binding.btnBack.setOnClickListener { finish() }
        binding.btnSetWallpaper.setOnClickListener { setWallpaper() }

        lifecycleScope.launch {
            val config = edgeStore.current()
            binding.edgePreview.setConfig(config.copy(enabled = true, displayModes = modes))
        }

        if (savedInstanceState?.getBoolean(STATE_USAGE_CHOICE) == true) {
            askUsageAccess()
        }
    }

    override fun onStart() {
        super.onStart()
        previewState.onPreviewStarted()
    }

    override fun onStop() {
        previewState.onPreviewStopped()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (!::binding.isInitialized) return

        binding.tvAdBadge.isVisible =
            AdConfig.isPlacementEnabled(AdPlacement.REWARD_FUNCTION)
    }

    private fun setWallpaper() {
        if (settingsSaved || !binding.btnSetWallpaper.isEnabled) return
        binding.btnSetWallpaper.isEnabled = false

        if (!networkMonitor.isOnlineNow()) {
            applyAfterReward()
            return
        }

        RewardAdsUtils.loadAndShow(this, this, AdPlacement.REWARD_FUNCTION) {
            applyAfterReward()
        }
    }

    private fun applyAfterReward() {
        if (isFinishing || isDestroyed) return
        lifecycleScope.launch {
            val canApply = lifecycle.withResumed { !isFinishing && !isDestroyed }
            if (!canApply) return@launch

            try {
                edgeStore.update { it.copy(displayModes = modes, enabled = true) }
                settingsSaved = true
            } catch (_: IOException) {
                Toast.makeText(
                    this@EdgeSetWallpaperActivity, R.string.edge_wallpaper_save_failed, Toast.LENGTH_SHORT,
                ).show()
                return@launch
            } finally {
                if (!isFinishing && !isDestroyed) binding.btnSetWallpaper.isEnabled = true
            }

            if (isFinishing || isDestroyed) return@launch
            if (Settings.canDrawOverlays(this@EdgeSetWallpaperActivity)) {
                startEffect()
            } else {
                Toast.makeText(
                    this@EdgeSetWallpaperActivity, R.string.edge_overlay_permission, Toast.LENGTH_LONG,
                ).show()
                openSettings(
                    overlaySettings,
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()),
                )
            }
        }
    }

    private fun startEffect() {
        EdgeOverlayService.start(this)
        val needsUsageAccess = (DisplayMode.HOME in modes) xor (DisplayMode.OVERLAY in modes)
        if (needsUsageAccess && !placeDetector.hasUsageAccess()) {
            askUsageAccess()
        } else {
            finish()
        }
    }

    private fun askUsageAccess() {
        waitingForUsageChoice = true
        usageDialog = AlertDialog.Builder(this)
            .setTitle(R.string.edge_usage_access_title)
            .setMessage(getString(R.string.edge_usage_access_message, getString(R.string.app_name)))
            .setPositiveButton(R.string.edge_usage_access_open) { _, _ ->
                waitingForUsageChoice = false
                openSettings(usageSettings, placeDetector.usageAccessIntent())
            }
            .setNegativeButton(R.string.ft_cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun openSettings(launcher: ActivityResultLauncher<Intent>, intent: Intent) {
        AppOpenResume.skipNext()
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            AppOpenResume.cancelSkip()
            Toast.makeText(this, R.string.open_link_error, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SETTINGS_SAVED, settingsSaved)
        outState.putBoolean(STATE_USAGE_CHOICE, waitingForUsageChoice)
    }

    override fun onDestroy() {
        usageDialog?.dismiss()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODES = "edge_set_wallpaper_modes"
        private const val STATE_SETTINGS_SAVED = "settings_saved"
        private const val STATE_USAGE_CHOICE = "usage_choice"
    }
}