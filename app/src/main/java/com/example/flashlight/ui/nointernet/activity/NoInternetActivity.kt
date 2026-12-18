package com.example.flashlight.ui.nointernet.activity

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.openInternetSettings
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.example.flashlight.databinding.ActivityNoInternetBinding
import com.example.flashlight.ui.home.activity.HomeActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.activity.addCallback
import com.example.flashlight.core.ui.fitSystemBars

@AndroidEntryPoint
class NoInternetActivity : AppCompatActivity() {

    @Inject lateinit var networkMonitor: NetworkMonitor
    private lateinit var binding: ActivityNoInternetBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityNoInternetBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootNoInternet.fitSystemBars()
        binding.content.btnSettings.setOnClickListener { openInternetSettings() }
        binding.content.btnCancel.setOnClickListener { finishAffinity() }
        onBackPressedDispatcher.addCallback(this) {
            finishAffinity()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                networkMonitor.isOnline.first { it }     // đợi tới khi có mạng

                val intent = Intent(this@NoInternetActivity, HomeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()

            }
        }
    }

}