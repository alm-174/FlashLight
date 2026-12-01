package com.example.flashlight.core.ui.colorpicker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.example.flashlight.core.ui.dpToPx

/**
 * Ô vuông chọn độ đậm (saturation, trục ngang) và độ sáng (value, trục dọc) cho 1 sắc màu (hue).
 *
 * Satuation: độ đậm nhạt
 * Value: độ sáng
 *
 * Cách vẽ: vẽ 2 lớp chồng lên nhau trong cùng khung bo góc
 *   - lớp 1 ngang: trắng → màu thuần của hue  (độ đậm tăng dần sang phải)
 *   - lớp 2 dọc:   trong suốt → đen            (tối dần xuống dưới)
 * (Không dùng ComposeShader vì trên Android < 9 tăng tốc phần cứng không ghép được 2 LinearGradient.)
 */
class SatValView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var hue: Float = 0f
        set(value) { field = value; shader = null; invalidate() }
    var saturation: Float = 1f
        private set
    var value: Float = 1f
        private set

    /** Gọi khi người dùng kéo: (saturation, value) trong khoảng 0..1. */
    var onChanged: ((Float, Float) -> Unit)? = null

    private val radius = context.dpToPx(7f)
    private val thumbRadius = context.dpToPx(8.5f)
    private val rect = RectF()
    private var shader: Shader? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dpToPx(1.7f)
        color = Color.WHITE
        setShadowLayer(context.dpToPx(4f), 0f, 0f, 0xB3000000.toInt())
    }

    fun setSatVal(s: Float, v: Float) {
        //coerceIn nếu soos vươt quá min hoặc max thì trả về min hoặc max
        saturation = s.coerceIn(0f, 1f)
        value = v.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        shader = null
        shadePaint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val s = shader ?: buildShader().also { shader = it }
        paint.shader = s
        canvas.drawRoundRect(rect, radius, radius, paint)
        canvas.drawRoundRect(rect, radius, radius, shadePaint)

        val x = saturation * width
        val y = (1f - value) * height
        canvas.drawCircle(x, y, thumbRadius, thumbPaint)
    }

    private fun buildShader(): Shader {
        val pureHue = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
        return LinearGradient(0f, 0f, width.toFloat(), 0f, Color.WHITE, pureHue, Shader.TileMode.CLAMP)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                // Đang kéo trong ô màu thì không cho ScrollView/Dialog cướp thao tác
                parent?.requestDisallowInterceptTouchEvent(true)
                setSatVal(event.x / width, 1f - event.y / height)
                onChanged?.invoke(saturation, value)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
