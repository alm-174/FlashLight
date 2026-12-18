package com.example.flashlight.ui.nointernet.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.example.flashlight.core.ui.openInternetSettings
import com.example.flashlight.databinding.DialogNoInternetBinding

class NoInternetDialog : DialogFragment() {

    private var _binding: DialogNoInternetBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _binding = DialogNoInternetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.content.btnSettings.setOnClickListener { requireActivity().openInternetSettings() }
        binding.content.btnCancel.setOnClickListener {
            requireActivity().finishAffinity() // Đổi thành dismiss() nếu chỉ muốn đóng dialog
        }
    }

    override fun onStart() {
        super.onStart()
        isCancelable = false
        dialog?.setCanceledOnTouchOutside(false)
        dialog?.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "NoInternetDialog"

        fun show(fm: FragmentManager) {
            if (fm.findFragmentByTag(TAG) != null || fm.isStateSaved) return
            NoInternetDialog().show(fm, TAG)
        }

        fun hide(fm: FragmentManager) {
            (fm.findFragmentByTag(TAG) as? DialogFragment)?.dismissAllowingStateLoss()
        }
    }
}