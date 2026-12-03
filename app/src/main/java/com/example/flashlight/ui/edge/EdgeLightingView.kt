package com.example.flashlight.ui.edge

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

class EdgeLightingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var config = EdgeConfig()
    private val density = resources.displayMetrics.density
    private val startTime = SystemClock.uptimeMillis()

    private val borderPath = Path()
    private val notchPath = Path()
    private val segmentPath = Path()
    private val measure = PathMeasure()
    private var pathLength = 0f
    private val rect = RectF()
    private val gradientMatrix = Matrix()
    private var gradient: SweepGradient? = null
    private var gradientColors: IntArray = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())
    private var currentGradientAngle = 0f

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private var iconDrawable: Drawable? = null
    private val pos = FloatArray(2)
    private val tan = FloatArray(2)

    fun setConfig(newConfig: EdgeConfig) {
        val geometryChanged = newConfig.topRadius != config.topRadius ||
                newConfig.bottomRadius != config.bottomRadius ||
                newConfig.width != config.width ||
                newConfig.notch != config.notch
        val colorsChanged = newConfig.colors != config.colors
        val iconChanged = newConfig.icon != config.icon
        config = newConfig
        if (colorsChanged || gradient == null) buildGradient()
        if (iconChanged) {
            val id = EdgeIconRes.idOf(context, newConfig.icon)
            // Cache sẵn và gọi mutate() để setTint chỉ tác động lên icon của View này, không load lại trong onDraw.
            iconDrawable = if (id != 0) ContextCompat.getDrawable(context, id)?.mutate() else null
        }
        if (geometryChanged || iconChanged) buildPaths()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        buildPaths()
        buildGradient()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && width > 0 && height > 0) {
            if (pathLength == 0f) buildPaths()
            if (gradient == null) buildGradient()
            invalidate()
        }
    }

    private fun iconSizePx(): Float = max(18 * density, config.width * density * 3f)

    private fun buildPaths() {
        if (width == 0 || height == 0) return
        val stroke = config.width * density
        strokePaint.strokeWidth = stroke
        // Khi vẽ icon thì thụt đường chạy vào đủ nửa kích thước icon (+1dp đệm) để icon không bị cắt mép.
        val inset = if (iconDrawable != null) {
            max(stroke / 2f, iconSizePx() / 2f + 1 * density)
        } else {
            stroke / 2f
        }
        rect.set(inset, inset, width - inset, height - inset)

        val top = config.topRadius * density
        val bottom = config.bottomRadius * density
        borderPath.reset()
        // 8 số = (rx, ry) của 4 góc theo thứ tự: trên-trái, trên-phải, dưới-phải, dưới-trái
        borderPath.addRoundRect(rect, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
        measure.setPath(borderPath, true)
        pathLength = measure.length

        notchPath.reset()
        val cx = width / 2f
        when (config.notch) {
            NotchStyle.FULL -> Unit
            NotchStyle.WATER -> notchPath.addArc(RectF(cx - 18 * density, -14 * density, cx + 18 * density, 22 * density), 0f, 180f)
            NotchStyle.HOLE -> notchPath.addCircle(cx, 18 * density, 10 * density, Path.Direction.CW)
            NotchStyle.PILL -> notchPath.addRoundRect(
                RectF(cx - 48 * density, 6 * density, cx + 48 * density, 34 * density),
                14 * density, 14 * density, Path.Direction.CW
            )
        }
    }

    private fun buildGradient() {
        if (width == 0 || height == 0) return
        val colors = config.colors.ifEmpty { listOf(0xFFFFFFFF.toInt()) }
        // Lặp lại màu đầu ở cuối để chỗ nối dải màu không bị gãy (dùng chung cho cả SweepGradient và colorAt).
        val array = (if (colors.size == 1) listOf(colors[0], colors[0]) else colors + colors.first()).toIntArray()
        gradientColors = array
        gradient = SweepGradient(width / 2f, height / 2f, array, null)
        strokePaint.shader = gradient
    }

    override fun onDraw(canvas: Canvas) {
        if (!isShown || pathLength == 0f) return
        val elapsed = SystemClock.uptimeMillis() - startTime
        // colorSpeed 10 = 1 vòng/giây, 1 = 1 vòng/10 giây
        val periodMs = (11 - config.colorSpeed.coerceIn(1, 10)) * 3000f
        val phase = (elapsed % periodMs.toLong()) / periodMs      // 0..1

        // Xoay dải màu: Rotation xoay theo phase; các kiểu khác xoay chậm để màu "sống"
        val angle = when (config.runStyle) {
            RunStyle.NONE -> 0f
            RunStyle.ROTATION -> phase * 360f
            else -> phase * 90f
        }
        currentGradientAngle = angle
        gradientMatrix.setRotate(angle, width / 2f, height / 2f)
        gradient?.setLocalMatrix(gradientMatrix)

        val reverse = config.runStyle in setOf(RunStyle.R_RUN, RunStyle.R_CRAWLER, RunStyle.R_SNAKE)
        val offset = (if (reverse) -phase else phase) * pathLength

        // Khi có icon thì CHỈ vẽ icon dọc viền (không vẽ dải sáng phía dưới); không có icon thì vẽ viền như cũ.
        if (iconDrawable == null) {
            when (config.runStyle) {
                RunStyle.NONE, RunStyle.ROTATION -> {
                    strokePaint.pathEffect = null
                    canvas.drawPath(borderPath, strokePaint)
                }
                RunStyle.RUN, RunStyle.R_RUN -> drawDashed(canvas, pathLength / 12f, offset)
                RunStyle.CRAWLER, RunStyle.R_CRAWLER -> drawDashed(canvas, pathLength / 40f, offset * 2)
                RunStyle.SNAKE, RunStyle.R_SNAKE -> drawSnake(canvas, offset)
            }
        } else {
            drawIcons(canvas, offset)
        }

        if (!notchPath.isEmpty) {
            strokePaint.pathEffect = null
            canvas.drawPath(notchPath, strokePaint)
        }

        postInvalidateOnAnimation()
    }

    private fun drawDashed(canvas: Canvas, dash: Float, offset: Float) {
        strokePaint.pathEffect = DashPathEffect(floatArrayOf(dash, dash), -offset)
        canvas.drawPath(borderPath, strokePaint)
        strokePaint.pathEffect = null
    }

    private fun drawSnake(canvas: Canvas, offset: Float) {
        val length = pathLength / 4f
        val start = ((offset % pathLength) + pathLength) % pathLength
        val end = start + length
        segmentPath.reset()
        measure.getSegment(start, minOf(end, pathLength), segmentPath, true)
        if (end > pathLength) measure.getSegment(0f, end - pathLength, segmentPath, true)  // vắt qua điểm đầu
        strokePaint.pathEffect = null
        canvas.drawPath(segmentPath, strokePaint)
    }

    private fun drawIcons(canvas: Canvas, offset: Float) {
        val icon = iconDrawable ?: return
        val size = iconSizePx()
        val spacing = size * 1.8f
        val count = (pathLength / spacing).roundToInt().coerceAtLeast(1)
        val step = pathLength / count
        val shift = if (config.runStyle == RunStyle.NONE) 0f else ((offset % step) + step) % step
        val half = (size / 2f).roundToInt()

        for (i in 0 until count) {
            val d = (i * step + shift) % pathLength
            measure.getPosTan(d, pos, tan)
            val color = colorAt(pos[0], pos[1])
            canvas.save()
            canvas.translate(pos[0], pos[1])
            // Xoay icon theo hướng tiếp tuyến của cạnh viền tại điểm đang vẽ.
            val raw = Math.toDegrees(atan2(tan[1].toDouble(), tan[0].toDouble())).toFloat()
            val angle = when {
                raw > 90f -> 180f - raw    // góc dưới-phải & cạnh dưới: +90° → 0°
                raw < -90f -> -180f - raw  // cạnh dưới & góc dưới-trái: 0° → -90°
                else -> raw                // cạnh trên (0°), cạnh phải (+90°), cạnh trái (-90°) giữ nguyên
            }
            canvas.rotate(angle)
            //canvas.rotate(Math.toDegrees(atan2(tan[1].toDouble(), tan[0].toDouble())).toFloat())
            icon.setBounds(-half, -half, half, half)
            icon.setTint(color)
            icon.draw(canvas)
            canvas.restore()
        }
    }

    /** Lấy màu tại toạ độ (x, y) khớp đúng với dải màu SweepGradient đang xoay. */
    private fun colorAt(x: Float, y: Float): Int {
        val colors = gradientColors
        if (colors.size <= 1) return colors.firstOrNull() ?: 0xFFFFFFFF.toInt()
        val cx = width / 2f
        val cy = height / 2f
        val rawDeg = Math.toDegrees(atan2((y - cy).toDouble(), (x - cx).toDouble())).toFloat()
        val angle = ((rawDeg - currentGradientAngle) % 360f + 360f) % 360f
        val t = (angle / 360f) * (colors.size - 1)
        val i = floor(t).toInt().coerceIn(0, colors.size - 2)
        val f = (t - i).coerceIn(0f, 1f)
        return ColorUtils.blendARGB(colors[i], colors[i + 1], f)
    }
}
