package com.example.flashlight.ui.edge

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.flashlight.R
import com.example.flashlight.core.ui.ColorPaletteAdapter
import com.example.flashlight.core.ui.DefaultPalette
import com.example.flashlight.core.ui.colorpicker.ColorPickerDialog
import com.example.flashlight.core.ui.setupPalette
import com.example.flashlight.databinding.DialogEditColorsBinding
import kotlinx.coroutines.launch

/** Hộp thoại nhỏ nền tối dùng chung (Edit Colors, Display Mode...): nền trong suốt, cao theo nội dung, dim 50%. */
abstract class DarkDialog : DialogFragment() {
    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.5f)
        }
    }
}

class EditColorsDialog : DarkDialog() {

    private var _binding: DialogEditColorsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: EdgeLightingViewModel by activityViewModels()

    private val adapter = ColorPaletteAdapter(
        addIcon = R.drawable.ic_add,
        onAddClick = {
            // Mở trên fragment manager của Activity (không phải của dialog) để listener KEY_ADD_COLOR
            // đăng ký ở EdgeLightingActivity nhận được kết quả.
            ColorPickerDialog.show(
                requireActivity().supportFragmentManager,
                EdgeLightingActivity.KEY_ADD_COLOR,
                DefaultPalette.colors.first(),
                title = R.string.edge_add_color_title,
                subtitle = R.string.edge_add_color_desc
            )
        },
        onColorClick = { },
        onDeleteClick = { color ->
            if (!viewModel.removeColor(color)) {
                Toast.makeText(requireContext(), R.string.edge_min_one_color, Toast.LENGTH_SHORT).show()
            }
        }
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogEditColorsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rvColors.setupPalette(adapter)
        binding.btnChoose.setOnClickListener { dismiss() }
        binding.btnCancel.setOnClickListener { dismiss() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.config.collect { adapter.submit(it.colors, selected = null, deletable = true) }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "EditColorsDialog"

        fun show(fm: FragmentManager) {
            if (fm.findFragmentByTag(TAG) != null) return
            EditColorsDialog().show(fm, TAG)
        }
    }
}
