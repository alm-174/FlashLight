package com.example.flashlight.core.ui.colorpicker

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.os.bundleOf
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.setFragmentResult
import com.example.flashlight.R
import com.example.flashlight.core.ui.fitSystemBars
import com.example.flashlight.databinding.DialogColorPickerBinding
import kotlin.math.roundToInt

/**
 * Hộp chọn màu dùng chung cho ScreenLight, LED, Edge Lighting.
 *
 * Trả kết quả bằng Fragment Result API thay vì truyền callback (lambda) vào dialog. Vì sao?
 *  Khi xoay máy / đổi ngôn ngữ, hệ thống tạo lại dialog bằng constructor rỗng → lambda truyền vào
 *  sẽ mất. Fragment Result gắn với requestKey, nên Activity vẫn nhận được kết quả sau khi tạo lại.
 *
 * Theo Figma: không có nút Cancel – đóng không chọn màu bằng cách chạm ra vùng tối ngoài thẻ
 * hoặc bấm Back. Vì cửa sổ được phóng to phủ kín màn hình (để thẻ nằm đúng vị trí dưới header),
 * cơ chế "chạm ngoài để đóng" mặc định của Dialog không còn tác dụng, nên rootPicker tự
 * setOnClickListener { dismiss() }; card (thẻ trắng) clickable riêng để chặn chạm lọt xuống rootPicker.
 *
 * Cách dùng ở Activity:
 *   supportFragmentManager.setFragmentResultListener(KEY, this) { _, b ->
 *       val color = ColorPickerDialog.colorFrom(b)
 *   }
 *   ColorPickerDialog.show(supportFragmentManager, KEY, initialColor)
 */
class ColorPickerDialog : DialogFragment() {

    private var _binding: DialogColorPickerBinding? = null
    private val binding get() = _binding!!

    /** Màu đang chọn ở dạng HSV: [hue 0..360, saturation 0..1, value 0..1]. */
    private val hsv = FloatArray(3)

    /** Độ trong suốt đang chọn, 0..255 (tách riêng khỏi hsv vì Color.colorToHSV bỏ qua alpha). */
    private var alpha = 255

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogColorPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val args = requireArguments()
        val startColor = savedInstanceState?.getInt(KEY_COLOR) ?: args.getInt(ARG_INITIAL)
        Color.colorToHSV(startColor, hsv)
        alpha = Color.alpha(startColor)

        val titleRes = args.getInt(ARG_TITLE)
        val subtitleRes = args.getInt(ARG_SUBTITLE)
        binding.tvTitle.isVisible = titleRes != 0
        binding.tvSubtitle.isVisible = subtitleRes != 0
        if (titleRes != 0) binding.tvTitle.setText(titleRes)
        if (subtitleRes != 0) binding.tvSubtitle.setText(subtitleRes)
        binding.btnConfirm.setText(args.getInt(ARG_CONFIRM))

        binding.satVal.hue = hsv[0]
        binding.satVal.setSatVal(hsv[1], hsv[2])
        binding.hueSlider.hue = hsv[0]
        binding.alphaSlider.alphaValue = alpha / 255f

        binding.hueSlider.onChanged = { hue ->
            hsv[0] = hue
            binding.satVal.hue = hue
            renderValues()
        }
        binding.satVal.onChanged = { s, v ->
            hsv[1] = s
            hsv[2] = v
            renderValues()
        }
        binding.alphaSlider.onChanged = { a ->
            alpha = (a * 255).roundToInt()
            renderValues()
        }
        binding.btnConfirm.setOnClickListener {
            setFragmentResult(args.getString(ARG_REQUEST_KEY)!!, bundleOf(RESULT_COLOR to currentColor()))
            dismiss()
        }

        // Cửa sổ phủ kín màn hình (xem onStart) nên tự lo chạm-ngoài-để-đóng + inset thanh trạng thái.
        binding.rootPicker.fitSystemBars()
        binding.rootPicker.setOnClickListener { dismiss() }

        renderValues()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            WindowCompat.setDecorFitsSystemWindows(this, false)
            setDimAmount(0.5f)
        }
    }

    private fun currentColor(): Int = Color.HSVToColor(alpha, hsv)

    private fun renderValues() {
        val solid = Color.HSVToColor(hsv)
        binding.alphaSlider.color = solid
        binding.tvHex.text = String.format("#%06X", 0xFFFFFF and solid)
        binding.tvRed.text = Color.red(solid).toString()
        binding.tvGreen.text = Color.green(solid).toString()
        binding.tvBlue.text = Color.blue(solid).toString()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_COLOR, currentColor())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val TAG = "ColorPickerDialog"
        private const val ARG_REQUEST_KEY = "request_key"
        private const val ARG_INITIAL = "initial"
        private const val ARG_TITLE = "title"
        private const val ARG_SUBTITLE = "subtitle"
        private const val ARG_CONFIRM = "confirm"
        private const val KEY_COLOR = "color"
        private const val RESULT_COLOR = "result_color"

        fun show(
            fm: FragmentManager,
            requestKey: String,
            initialColor: Int,
            @StringRes title: Int = 0,
            @StringRes subtitle: Int = 0,
            @StringRes confirm: Int = R.string.ft_choose
        ) {
            if (fm.findFragmentByTag(TAG) != null) return   // bấm 2 lần không mở 2 hộp
            ColorPickerDialog().apply {
                arguments = bundleOf(
                    ARG_REQUEST_KEY to requestKey,
                    ARG_INITIAL to initialColor,
                    ARG_TITLE to title,
                    ARG_SUBTITLE to subtitle,
                    ARG_CONFIRM to confirm
                )
            }.show(fm, TAG)
        }

        fun colorFrom(result: Bundle): Int = result.getInt(RESULT_COLOR)
    }
}
