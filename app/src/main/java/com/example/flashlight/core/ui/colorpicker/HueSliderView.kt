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

/** Thanh cầu vồng chọn sắc màu (hue 0..360). Nút tròn tô đúng màu đang chọn, viền trắng. */
class HueSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var hue: Float = 0f
        set(value) { field = value.coerceIn(0f, 360f); invalidate() }

    var onChanged: ((Float) -> Unit)? = null

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.dpToPx(1.7f)
        color = Color.WHITE
        setShadowLayer(context.dpToPx(4f), 0f, 0f, 0xB3000000.toInt())
    }
    private val rect = RectF()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val r = h / 2f
        rect.set(r, 0f, w - r, h.toFloat())   // chừa nửa nút ở 2 đầu để nút không bị cắt
        // 7 mốc: đỏ → vàng → xanh lá → lục lam → xanh dương → tím → đỏ
        val colors = IntArray(7) { i -> Color.HSVToColor(floatArrayOf(i * 60f, 1f, 1f)) }
        trackPaint.shader = LinearGradient(rect.left, 0f, rect.right, 0f, colors, null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        canvas.drawRoundRect(rect, r, r, trackPaint)
        val x = rect.left + hue / 360f * rect.width()
        thumbFill.color = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
        canvas.drawCircle(x, r, r - thumbStroke.strokeWidth, thumbFill)
        canvas.drawCircle(x, r, r - thumbStroke.strokeWidth, thumbStroke)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                hue = ((event.x - rect.left) / rect.width()).coerceIn(0f, 1f) * 360f
                onChanged?.invoke(hue)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
