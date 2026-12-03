package com.example.flashlight.ui.edge

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import dagger.hilt.android.AndroidEntryPoint
import com.example.flashlight.databinding.ActivityEdgeLightingBinding
@AndroidEntryPoint
class EdgeLightingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEdgeLightingBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityEdgeLightingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootEdge.fitSystemBars()
    }
}