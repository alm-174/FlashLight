package com.example.flashlight.ui.edge.view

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
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import com.example.flashlight.ui.edge.util.EdgeConfig
import com.example.flashlight.ui.edge.util.EdgeIconRes
import com.example.flashlight.ui.edge.util.NotchStyle
import com.example.flashlight.ui.edge.util.RunStyle

private data class Hole(val hx: Float, val hy: Float, val rr: Float, val c: Float)
class EdgeLightingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var config = EdgeConfig()
    private val density = resources.displayMetrics.density
    private val startTime = SystemClock.uptimeMillis()

    private val borderPath = Path()
    private val segmentPath = Path()
    private val measure = PathMeasure()
    private var pathLength = 0f

    private val arcRect = RectF()
    private val gradientMatrix = Matrix()
    private var gradient: SweepGradient? = null
    private var gradientColors: IntArray = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt())
    private var currentGradientAngle = 0f

    private var borderTop = 0f

    private val windowPos = IntArray(2)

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

        // Nửa bề dày của THỨ ĐANG VẼ: nét viền, hoặc icon nếu có icon
        val halfThing = if (iconDrawable != null) iconSizePx() / 2f else stroke / 2f
        // Thụt vào để không bị cắt mép (giữ logic cũ của bạn)
        val inset = if (iconDrawable != null) max(stroke / 2f, halfThing + 1 * density) else stroke / 2f
        val l = inset; val t = inset; val r = width - inset; val b = height - inset

        // Bo góc không được quá nửa cạnh ngắn, nếu không đường bị xoắn
        val maxR = min(r - l, b - t) / 2f
        val tr = (config.topRadius * density).coerceAtMost(maxR)
        val br = (config.bottomRadius * density).coerceAtMost(maxR)

        // Khoảng hở từ tâm đường tới mép camera = nửa thứ đang vẽ + 4dp
        val gap = halfThing + 4 * density

        // Hole: lấy lỗ camera (thật hoặc ước lượng); null = không cần lượn
        val hole = if (config.notch == NotchStyle.HOLE) findHole(l, t, gap) else null

        borderPath.reset()
        if (hole != null) {
            // Bắt đầu ngay chỗ đường vòng qua lỗ nhập vào cạnh trên
            borderPath.moveTo(hole.hx + hole.rr + hole.c, t)
        } else {
            borderPath.moveTo(l + tr, t)
            when (config.notch) {
                NotchStyle.WATER -> waterDetour(width / 2f, t, gap)
                NotchStyle.PILL -> pillDetour(width / 2f, t, gap)
                else -> Unit
            }
        }
        borderPath.lineTo(r - tr, t)

        corner(r - 2 * tr, t, r, t + 2 * tr, -90f)       // trên phải
        borderPath.lineTo(r, b - br)
        corner(r - 2 * br, b - 2 * br, r, b, 0f)         // dưới phải
        borderPath.lineTo(l + br, b)
        corner(l, b - 2 * br, l + 2 * br, b, 90f)        // dưới trái

        if (hole != null) {
            holeCorner(l, hole)                           // góc trên trái: vòng qua lỗ
        } else {
            borderPath.lineTo(l, t + tr)
            corner(l, t, l + 2 * tr, t + 2 * tr, 180f)   // trên trái bình thường
        }
        borderPath.close()

        measure.setPath(borderPath, true)
        pathLength = measure.length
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

    private fun corner(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float) {
        if (right - left <= 0f) return
        arcRect.set(left, top, right, bottom)
        borderPath.arcTo(arcRect, startAngle, 90f, false)
    }

    private fun waterDetour(cx: Float, t: Float, gap: Float) {
        val bottomY = 26 * density + gap          // đáy giọt nước + khoảng hở
        if (bottomY <= t) return                  // đường đã nằm thấp hơn camera → khỏi lượn
        val w = 18 * density + gap + 8 * density  // nửa bề rộng chỗ lõm (gồm "vai")
        borderPath.lineTo(cx - w, t)
        borderPath.cubicTo(cx - w * 0.45f, t, cx - w * 0.55f, bottomY, cx, bottomY)
        borderPath.cubicTo(cx + w * 0.55f, bottomY, cx + w * 0.45f, t, cx + w, t)
    }


    private fun pillDetour(cx: Float, t: Float, gap: Float) {
        val s = 8 * density
        val bottomY = 34 * density + gap
        if (bottomY <= t + s) return
        val hw = 48 * density + gap
        val pr = 14 * density
        borderPath.lineTo(cx - hw - s, t)
        borderPath.quadTo(cx - hw, t, cx - hw, t + s)
        borderPath.lineTo(cx - hw, bottomY - pr)
        arcRect.set(cx - hw, bottomY - 2 * pr, cx - hw + 2 * pr, bottomY)
        borderPath.arcTo(arcRect, 180f, -90f, false)
        borderPath.lineTo(cx + hw - pr, bottomY)
        arcRect.set(cx + hw - 2 * pr, bottomY - 2 * pr, cx + hw, bottomY)
        borderPath.arcTo(arcRect, 90f, -90f, false)
        borderPath.lineTo(cx + hw, t + s)
        borderPath.quadTo(cx + hw, t, cx + hw + s, t)
    }

    private fun findHole(l: Float, t: Float, gap: Float): Hole? {
        var cx = 26 * density            // ước lượng: tâm lỗ cách mép trái 26dp
        var cy = 26 * density            //            và cách mép trên 26dp
        var radius = 6 * density         //            bán kính lỗ 6dp

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Lỗ đục là hình nhỏ; tai thỏ dài thì bề rộng lớn → bỏ qua
            val rect = rootWindowInsets?.displayCutout?.boundingRects
                ?.firstOrNull { it.width() < width / 4 }
            if (rect != null) {
                // boundingRects tính theo toạ độ CỬA SỔ → trừ vị trí của View trong cửa sổ
                getLocationInWindow(windowPos)
                cx = rect.exactCenterX() - windowPos[0]
                cy = rect.exactCenterY() - windowPos[1]
                radius = max(rect.width(), rect.height()) / 2f
            }
        }

        val rr = radius + gap            // vòng lượn cách mép lỗ một khoảng gap
        val c = 8 * density              // bo mềm ở 2 chỗ rẽ
        if (cy + rr <= t) return null    // đường đã nằm thấp hơn lỗ → khỏi lượn
        // Giữ đủ chỗ cho 2 chỗ rẽ bo tròn, kể cả khi viền/icon rất dày
        return Hole(max(cx, l + c), max(cy, t + c), rr, c)
    }

    private fun holeCorner(l: Float, h: Hole) {
        val (hx, hy, rr, c) = h
        val t = h.hy.let { _ -> borderTop }               // xem ghi chú bên dưới
        borderPath.lineTo(l, hy + rr + c)                  // đi lên cạnh trái tới ngang dưới lỗ
        arcRect.set(l, hy + rr, l + 2 * c, hy + rr + 2 * c)
        borderPath.arcTo(arcRect, 180f, 90f, false)        // rẽ phải: hướng lên → hướng sang phải
        borderPath.lineTo(hx, hy + rr)                     // chạy ngang ngay dưới lỗ
        arcRect.set(hx - rr, hy - rr, hx + rr, hy + rr)
        borderPath.arcTo(arcRect, 90f, -90f, false)        // vòng 1/4 quanh lỗ: đáy → bên phải
        borderPath.lineTo(hx + rr, t + c)                  // đi lên sát bên phải lỗ
        arcRect.set(hx + rr, t, hx + rr + 2 * c, t + 2 * c)
        borderPath.arcTo(arcRect, 180f, 90f, false)        // rẽ phải: nhập lại cạnh trên
    }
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
