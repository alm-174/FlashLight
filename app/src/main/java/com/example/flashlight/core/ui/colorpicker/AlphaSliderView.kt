package com.example.flashlight.core.ui.colorpicker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import com.example.flashlight.core.ui.dpToPx

/**
 * Thanh độ trong suốt (alpha) cho 1 màu đặc. Nền ô cờ lộ ra khi kéo về phía trong suốt.
 * Nút tròn luôn tô màu ĐẶC đang chọn (không đổi theo alpha), giống nút của HueSliderView.
 */
class AlphaSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /** Màu đặc hiện tại (không mang alpha). Đổi màu thì vẽ lại gradient trong suốt → đặc. */
    var color: Int = Color.WHITE
        set(value) {
            field = value
            updateGradient()
            invalidate()
        }

    /** Độ trong suốt đang chọn: 0 = trong suốt hẳn, 1 = đặc hẳn. */
    var alphaValue: Float = 1f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    var onChanged: ((Float) -> Unit)? = null

    private val checkerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dpToPx(1.7f)
        color = Color.WHITE
        setShadowLayer(context.dpToPx(4f), 0f, 0f, 0xB3000000.toInt())
    }
    private val rect = RectF()

    init {
        // Bitmap ô cờ 2x2 (mỗi ô 4dp) tạo MỘT LẦN ở đây, không tạo lại trong onDraw.
        val cell = context.dpToPx(4f).toInt().coerceAtLeast(1)
        val checker = Bitmap.createBitmap(cell * 2, cell * 2, Bitmap.Config.ARGB_8888)
        Canvas(checker).apply {
            drawColor(Color.WHITE)
            val gray = Paint().apply { color = 0xFFDADADA.toInt() }
            drawRect(0f, 0f, cell.toFloat(), cell.toFloat(), gray)
            drawRect(cell.toFloat(), cell.toFloat(), cell * 2f, cell * 2f, gray)
        }
        checkerPaint.shader = BitmapShader(checker, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val r = h / 2f
        rect.set(r, 0f, w - r, h.toFloat())   // chừa nửa nút ở 2 đầu để nút không bị cắt
        updateGradient()
    }

    private fun updateGradient() {
        if (rect.width() <= 0f) return
        gradientPaint.shader = LinearGradient(
            rect.left, 0f, rect.right, 0f,
            ColorUtils.setAlphaComponent(color, 0),
            ColorUtils.setAlphaComponent(color, 255),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        canvas.drawRoundRect(rect, r, r, checkerPaint)
        canvas.drawRoundRect(rect, r, r, gradientPaint)

        val x = rect.left + alphaValue * rect.width()
        thumbFill.color = color
        canvas.drawCircle(x, r, r - thumbStroke.strokeWidth, thumbFill)
        canvas.drawCircle(x, r, r - thumbStroke.strokeWidth, thumbStroke)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                alphaValue = ((event.x - rect.left) / rect.width()).coerceIn(0f, 1f)
                onChanged?.invoke(alphaValue)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
