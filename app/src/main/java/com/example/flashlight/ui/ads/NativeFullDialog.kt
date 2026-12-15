package com.example.flashlight.ui.ads

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.BundleCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import com.ads.admob.data.ContentAd
import com.example.flashlight.R
import com.example.flashlight.core.ads.AdConfig
import com.example.flashlight.core.ads.AdPlacement
import com.example.flashlight.core.ads.AppOpenResume
import com.example.flashlight.core.ads.utils.NativeAdsUtils
import com.example.flashlight.core.ads.utils.adFlow
import com.example.flashlight.core.ads.utils.NativeFullAds
import com.example.flashlight.core.ads.utils.NativeLayout
import com.example.flashlight.core.ads.utils.ScreenCover
import com.example.flashlight.databinding.DialogNativeFullBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NativeFullDialog : DialogFragment(R.layout.dialog_native_full) {
    class AdState : ViewModel() {
        var ad: ContentAd? = null
        var closeAtMs: Long? = null

        override fun onCleared() {
            NativeAdsUtils.release(ad)
        }
    }

    private val state: AdState by viewModels()
    private var canClose = false
    private var reported = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        ComponentDialog(requireContext(), R.style.Theme_FlashLight).apply {
            onBackPressedDispatcher.addCallback {
                if (canClose) closeAndReport()
            }
        }

    override fun onStart() {
        super.onStart()
        adFlow("dialog.onStart")
        dialog?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            window.setWindowAnimations(0)
            window.setLayout(MATCH_PARENT, MATCH_PARENT)
        }
        AppOpenResume.blockedByScreen = true
        // Dialog đã hiện → gỡ lớp che đen của màn host (nếu có).
        ScreenCover.hide(requireActivity())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adFlow("dialog.onViewCreated")
        val binding = DialogNativeFullBinding.bind(view)
        canClose = false
        binding.applyCloseStatusBarInset()
        val host = requireActivity() as AppCompatActivity
        val placement = AdPlacement.valueOf(requireArguments().getString(ARG_PLACEMENT)!!)
        val delayMs = requireArguments().getLong(ARG_CLOSE_DELAY)

        if (state.ad == null) state.ad = NativeFullAds.take(host, placement)
        val ad = state.ad
        if (ad == null || !AdConfig.canRequest(host, placement) ||
            !NativeAdsUtils.render(host, ad, NativeLayout.FULL, binding.adContainer)
        ) {
            viewLifecycleOwner.lifecycleScope.launch {
                viewLifecycleOwner.lifecycle.withStarted { closeAndReport() }
            }
            return
        }

        adFlow("dialog: bind quảng cáo xong")
        val close = binding.btnClose
        val countdown = binding.tvCountdown
        close.setOnClickListener { if (canClose) closeAndReport() }

        if (delayMs < 0L) {
            countdown.isVisible = false
            canClose = true
            return
        }

        val closeAt = state.closeAtMs ?: (SystemClock.elapsedRealtime() + delayMs).also {
            state.closeAtMs = it
        }
        viewLifecycleOwner.lifecycleScope.launch {
            var remainingMs = closeAt - SystemClock.elapsedRealtime()
            while (remainingMs > 0L) {
                countdown.isVisible = true
                countdown.text = ((remainingMs + 999) / 1_000).toString()
                delay((remainingMs - 1) % 1_000 + 1)
                remainingMs = closeAt - SystemClock.elapsedRealtime()
            }
            countdown.isVisible = false
            close.isVisible = true
            canClose = true
        }
    }

    private fun closeAndReport() {
        if (reported) return
        reported = true
        adFlow("dialog.closeAndReport (bấm X/Back)")
        val args = requireArguments()
        val host = requireActivity()
        ScreenCover.hide(host)

        if (args.getString(ARG_PLACEMENT) == AdPlacement.NATIVE_FULL_AFTER_INTER.name) {
            NativeFullAds.preload(host, AdPlacement.NATIVE_FULL_AFTER_INTER)
        }
        // ĐIỀU HƯỚNG TRƯỚC, đóng dialog SAU: dialog vẫn che màn cũ cho tới khi màn mới lên.
        val destination = BundleCompat.getParcelable(args, ARG_DESTINATION, Intent::class.java)
        adFlow("điều hướng destination=${destination?.component?.shortClassName} finishHost=${args.getBoolean(ARG_FINISH_HOST)}")
        destination?.let { host.startActivity(it) }
        val finishHost = args.getBoolean(ARG_FINISH_HOST)
        if (finishHost) host.finish()
        if (destination != null || finishHost) {
            @Suppress("DEPRECATION")
            host.overridePendingTransition(0, 0)
        }

        when {
            // Host đang finish: dialog đi cùng Activity, không dismiss sớm kẻo lộ màn cũ.
            finishHost -> Unit
            // Màn mới là Activity: giữ dialog che màn cũ tới khi host thật sự stop.
            destination != null -> host.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) {
                    owner.lifecycle.removeObserver(this)
                    if (isAdded) dismissAllowingStateLoss()
                }
            })
            else -> dismissAllowingStateLoss()
        }
    }

    override fun onDestroyView() {
        adFlow("dialog.onDestroyView")
        AppOpenResume.blockedByScreen = false
        super.onDestroyView()
    }

    companion object {
        const val TAG = "NativeFullDialog"
        private const val ARG_PLACEMENT = "placement"
        private const val ARG_CLOSE_DELAY = "closeDelayMs"
        private const val ARG_DESTINATION = "destination"
        private const val ARG_FINISH_HOST = "finishHost"

        fun showIfReady(
            activity: AppCompatActivity,
            placement: AdPlacement,
            destination: Intent? = null,
            finishHost: Boolean = false,
        ): Boolean {
            val manager = activity.supportFragmentManager
            if (manager.findFragmentByTag(TAG) != null) return true
            val skipReason = when {
                activity.isFinishing || activity.isDestroyed -> "activity đang đóng"
                manager.isStateSaved -> "FragmentManager đã lưu state"
                !AdConfig.canRequest(activity, placement) -> "config hoặc consent"
                !NativeFullAds.isReady(activity, placement) -> "native chưa load hoặc cache hết hạn"
                else -> null
            }
            if (skipReason != null) {
                Log.d("Ads", "skip ${placement.key}: $skipReason")
                return false
            }

            val delayMs = if (placement == AdPlacement.NATIVE_FULL_AFTER_INTER) {
                AdConfig.closeDelayAfterInterMs
            } else {
                AdConfig.closeDelayFullMs
            }
            AppOpenResume.blockedByScreen = true
            adFlow("dialog.show()")
            NativeFullDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_PLACEMENT, placement.name)
                    putLong(ARG_CLOSE_DELAY, delayMs)
                    putParcelable(ARG_DESTINATION, destination)
                    putBoolean(ARG_FINISH_HOST, finishHost)
                }
            }.show(manager, TAG)
            Log.d("Ads", "${placement.key}: mở NativeFullDialog")
            return true
        }
    }
}

internal fun DialogNativeFullBinding.applyCloseStatusBarInset() {
    val initialTop = (btnClose.layoutParams as FrameLayout.LayoutParams).topMargin
    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val top = initialTop + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
        btnClose.updateLayoutParams<FrameLayout.LayoutParams> { topMargin = top }
        tvCountdown.updateLayoutParams<FrameLayout.LayoutParams> { topMargin = top }
        insets
    }
    root.doOnAttach { ViewCompat.requestApplyInsets(it) }
}
