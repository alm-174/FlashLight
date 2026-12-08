package com.example.flashlight.ui.camera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AdsManager
import com.example.flashlight.core.network.NetworkMonitor
import com.example.flashlight.core.torch.TorchController
import com.example.flashlight.core.ui.enableDarkEdgeToEdge
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.core.ui.observeInternet
import com.example.flashlight.databinding.ActivityCameraBinding
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject


@AndroidEntryPoint
class CameraActivity : AppCompatActivity() {

    @Inject lateinit var torch: TorchController

    private lateinit var binding: ActivityCameraBinding
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var torchOn = false

    @Inject
    lateinit var networkMonitor: NetworkMonitor

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else {
                Toast.makeText(this, R.string.camera_permission_needed, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        binding = ActivityCameraBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.rootCamera.fitSystemBars()

        AdsManager.loadBanner(this, binding.bannerContainer, AdPlacement.BANNER_ALL)

        setupControls()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }

        observeInternet(networkMonitor)
    }

    private fun setupControls() {
        binding.btnClose.setOnClickListener { finish() }
        binding.btnCapture.setOnClickListener { takePhoto() }
        binding.btnTorch.setOnClickListener { toggleTorch() }

        binding.sliderZoom.setCustomThumbDrawable(R.drawable.bg_zoom_thumb)

        binding.sliderZoom.addOnChangeListener { _, value, fromUser ->
            if (fromUser) camera?.cameraControl?.setLinearZoom(value)
        }
        binding.btnZoomOut.setOnClickListener { stepZoom(-0.1f) }
        binding.btnZoomIn.setOnClickListener { stepZoom(+0.1f) }
    }

    private fun startCamera() {
        torch.turnOff() // nhả đèn để camera mở được
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewView.surfaceProvider)
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            imageCapture = capture

            provider.unbindAll()
            camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            binding.btnTorch.isEnabled = camera?.cameraInfo?.hasFlashUnit() == true
        }, ContextCompat.getMainExecutor(this))
    }

    private fun stepZoom(delta: Float) {
        val value = (binding.sliderZoom.value + delta).coerceIn(0f, 1f)
        binding.sliderZoom.value = value
        camera?.cameraControl?.setLinearZoom(value)
    }

    private fun toggleTorch() {
        val control = camera?.cameraControl ?: return
        torchOn = !torchOn
        control.enableTorch(torchOn)
        binding.btnTorch.setColorFilter(
            ContextCompat.getColor(this, if (torchOn) R.color.primary else R.color.text_primary)
        )
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val name = "FL_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Flashlight")
            }
        }
        val options = ImageCapture.OutputFileOptions.Builder(
            contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ).build()

        binding.btnCapture.isEnabled = false // chống bấm liên tục khi đang lưu
        capture.takePicture(options, ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    binding.btnCapture.isEnabled = true
                    Toast.makeText(this@CameraActivity, R.string.camera_saved, Toast.LENGTH_SHORT).show()
                }

                override fun onError(exception: ImageCaptureException) {
                    binding.btnCapture.isEnabled = true
                    Toast.makeText(this@CameraActivity, R.string.camera_save_failed, Toast.LENGTH_SHORT).show()
                }
            })
    }
}
