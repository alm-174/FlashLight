package com.example.flashlight.ui.led.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.res.ResourcesCompat
import kotlin.math.PI
import kotlin.math.sin
import com.example.flashlight.ui.led.util.LedDirection
import com.example.flashlight.ui.led.util.LedEffect

/**
 * Bảng chữ chạy LED tự vẽ (thay cho marquee có sẵn của TextView).
 *
 * Vì sao tự vẽ? Marquee của TextView chỉ chạy sang trái, tốc độ cố định, cần isSelected,
 * và không có hiệu ứng. Tự vẽ bằng Canvas thì điều khiển được: 4 hướng, tốc độ theo giây,
 * phát sáng (Glow/Neon), nhấp nháy (Blink), mờ dần (Fade).
 *
 * Cách chạy: mỗi khung hình tính vị trí chữ theo THỜI GIAN đã trôi qua (không theo số khung hình),
 * nên máy nhanh hay chậm thì chữ vẫn chạy cùng tốc độ.
 */
class MarqueeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var text: String = ""
        set(value) { field = value; invalidate() }

    /** Cỡ chữ (pixel). Dùng setTextSizeSp() cho tiện. */
    var textSizePx: Float = spToPx(32f)
        set(value) { field = value; invalidate() }

    var textColor: Int = Color.YELLOW
        set(value) { field = value; invalidate() }

    var direction: LedDirection = LedDirection.LEFT
        set(value) { field = value; startTime = SystemClock.uptimeMillis(); invalidate() }

    var effect: LedEffect = LedEffect.GLOW
        set(value) { field = value; invalidate() }

    /** Thời gian chạy hết 1 lượt (ms). */
    var durationMs: Long = 5_000
        set(value) { field = value.coerceAtLeast(300); invalidate() }

    private var startTime = SystemClock.uptimeMillis()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    init {
        fillPaint.typeface = loadLedTypeface(context)
        strokePaint.typeface = fillPaint.typeface
    }

    fun setTextSizeSp(sp: Float) {
        textSizePx = spToPx(sp)
    }

    /** sp → px có tính cả cỡ chữ người dùng chỉnh trong Cài đặt máy. */
    private fun spToPx(sp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)

    override fun onDraw(canvas: Canvas) {
        if (text.isEmpty() || width == 0) return
        val elapsed = SystemClock.uptimeMillis() - startTime

        fillPaint.textSize = textSizePx
        strokePaint.textSize = textSizePx
        val textWidth = fillPaint.measureText(text)
        val fm = fillPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent
        val progress = (elapsed % durationMs).toFloat() / durationMs

        // Vị trí: chữ đi từ ngoài mép này sang hết mép kia
        val centerBaseline = height / 2f - (fm.ascent + fm.descent) / 2f
        val (x, baseline) = when (direction) {
            LedDirection.LEFT -> (width - progress * (width + textWidth)) to centerBaseline
            LedDirection.RIGHT -> (-textWidth + progress * (width + textWidth)) to centerBaseline
            LedDirection.UP -> ((width - textWidth) / 2f) to (height - progress * (height + textHeight) - fm.ascent)
            LedDirection.DOWN -> ((width - textWidth) / 2f) to (-textHeight + progress * (height + textHeight) - fm.ascent)
        }

        val alpha = when (effect) {
            LedEffect.BLINK -> if ((elapsed / 500) % 2 == 0L) 255 else 30
            LedEffect.FADE -> (255 * (0.2 + 0.8 * (0.5 + 0.5 * sin(2 * PI * elapsed / 1600.0)))).toInt()
            else -> 255
        }

        val glow = textSizePx * 0.3f
        when (effect) {
            LedEffect.NEON -> {
                // Viền màu phát sáng + lõi trắng: giống ống đèn neon
                strokePaint.color = textColor
                strokePaint.alpha = alpha
                strokePaint.strokeWidth = textSizePx * 0.06f
                strokePaint.setShadowLayer(glow, 0f, 0f, textColor)
                canvas.drawText(text, x, baseline, strokePaint)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = (alpha * 0.9f).toInt()
                fillPaint.setShadowLayer(glow / 3f, 0f, 0f, textColor)
                canvas.drawText(text, x, baseline, fillPaint)
            }
            else -> {
                fillPaint.color = textColor
                fillPaint.alpha = alpha
                // Figma: 2 lớp bóng cùng màu chữ (r20 + r10) → vẽ 2 lần
                fillPaint.setShadowLayer(glow, 0f, 0f, textColor)
                canvas.drawText(text, x, baseline, fillPaint)
                fillPaint.setShadowLayer(glow / 2f, 0f, 0f, textColor)
                canvas.drawText(text, x, baseline, fillPaint)
            }
        }

        // Xin vẽ khung hình tiếp theo (~60 lần/giây) → chữ chạy liên tục
        postInvalidateOnAnimation()
    }

    private companion object {
        /**
         * Font Orbitron Black (Figma). Tìm theo tên để dự án vẫn build được khi CHƯA thêm font;
         * chưa có font thì dùng chữ đậm mặc định.
         */
        fun loadLedTypeface(context: Context): Typeface {
            val id = context.resources.getIdentifier("orbitron_black", "font", context.packageName)
            return if (id != 0) {
                ResourcesCompat.getFont(context, id) ?: Typeface.DEFAULT_BOLD
            } else {
                Typeface.DEFAULT_BOLD
            }
        }
    }
}
