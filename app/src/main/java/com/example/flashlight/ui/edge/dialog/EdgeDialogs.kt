package com.example.flashlight.ui.edge.dialog

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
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
import com.example.flashlight.databinding.DialogDisplayModeBinding
import kotlinx.coroutines.launch
import com.example.flashlight.ui.edge.activity.EdgeLightingActivity
import com.example.flashlight.ui.edge.util.DisplayMode
import com.example.flashlight.ui.edge.viewmodel.EdgeLightingViewModel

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

class DisplayModeDialog : DarkDialog() {

    private var _binding: DialogDisplayModeBinding? = null
    private val binding get() = _binding!!
    private var selected: MutableSet<DisplayMode> = mutableSetOf()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogDisplayModeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Khôi phục lựa chọn tạm khi xoay máy từ savedInstanceState; lần đầu mở thì lấy từ arguments.
        val initialNames = savedInstanceState?.getStringArrayList(KEY_SELECTED)
            ?: arguments?.getStringArrayList(ARG_MODES)
            ?: arrayListOf(DisplayMode.OVERLAY.name)
        selected = initialNames
            .mapNotNull { runCatching { DisplayMode.valueOf(it) }.getOrNull() }
            .toMutableSet()

        val options = mapOf(
            DisplayMode.HOME to (binding.optionHome to binding.switchHome),
            DisplayMode.LOCK to (binding.optionLock to binding.switchLock),
            DisplayMode.OVERLAY to (binding.optionOverlay to binding.switchOverlay)
        )

        fun render() {
            options.forEach { (mode, pair) -> pair.second.isChecked = mode in selected }
            val enabled = selected.isNotEmpty()
            binding.btnApply.isEnabled = enabled
            binding.btnApply.alpha = if (enabled) 1f else 0.5f
        }

        options.forEach { (mode, pair) ->
            pair.first.setOnClickListener {
                if (mode in selected) selected.remove(mode) else selected.add(mode)
                render()
            }
        }
        render()

        binding.btnApply.setOnClickListener {
            val manager = parentFragmentManager
            if (selected.isEmpty() || manager.isStateSaved) return@setOnClickListener

            val result = bundleOf(RESULT_MODES to ArrayList(selected.map { it.name }))
            dismissNow()
            manager.setFragmentResult(REQUEST_KEY, result)
        }
        binding.btnCancel.setOnClickListener { dismiss() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Giữ lại các công tắc đang bật/tắt dở nếu xoay màn hình trước khi bấm Apply.
        outState.putStringArrayList(KEY_SELECTED, ArrayList(selected.map { it.name }))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "DisplayModeDialog"
        const val REQUEST_KEY = "edge_display_mode"
        private const val ARG_MODES = "modes"
        private const val KEY_SELECTED = "selected"
        private const val RESULT_MODES = "result_modes"

        fun newInstance(current: Set<DisplayMode>) = DisplayModeDialog().apply {
            arguments = bundleOf(ARG_MODES to ArrayList(current.map { it.name }))
        }

        fun modesFrom(result: Bundle): Set<DisplayMode> =
            result.getStringArrayList(RESULT_MODES)
                ?.mapNotNull { runCatching { DisplayMode.valueOf(it) }.getOrNull() }
                ?.toSet()
                ?: emptySet()
    }
}
