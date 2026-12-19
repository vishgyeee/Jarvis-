package com.jarvis

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated "hologram" dashboard hero: rotating radar sweep, pulsing rings, orbiting nodes and
 * a soft core glow. Pure Canvas drawing — no GPU 3D pipeline, no textures, no models.
 */
class JarvisRadarView(
    context: Context,
    private val animations: Boolean = true
) : View(context) {

    private val density = resources.displayMetrics.density
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var angle = 0f
    private var pulse = 0f
    private var animator: ValueAnimator? = null

    init {
        ringPaint.style = Paint.Style.STROKE
        ringPaint.color = 0xFF2AA8CC.toInt()
        sweepPaint.style = Paint.Style.STROKE
        sweepPaint.strokeWidth = 2.2f * density
        nodePaint.color = 0xFF48E9FF.toInt()
        gridPaint.color = 0x3356D7F5
        gridPaint.style = Paint.Style.STROKE
        gridPaint.strokeWidth = 1f * density
        if (animations) start()
    }

    private fun start() {
        animator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 5200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                angle = (it.animatedValue as? Float) ?: 0f
                pulse = (angle % 360f) / 360f
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f
        val maxRadius = minOf(w, h) / 2f - 6f * density

        // Core glow.
        glowPaint.shader = RadialGradient(
            cx, cy, maxRadius * 0.9f,
            intArrayOf(0x5535DFFF, 0x221A5C7A, 0x00040A18),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, maxRadius, glowPaint)

        // Concentric rings, the outer one breathing with the pulse.
        for (i in 1..4) {
            ringPaint.alpha = 120 - i * 18
            canvas.drawCircle(cx, cy, maxRadius * (i / 4.2f), ringPaint)
        }
        ringPaint.alpha = 200
        ringPaint.strokeWidth = 1.6f * density
        canvas.drawCircle(cx, cy, maxRadius * (0.62f + 0.06f * sin(pulse * 6.283f)), ringPaint)

        // Cross-hair grid.
        canvas.drawLine(cx - maxRadius, cy, cx + maxRadius, cy, gridPaint)
        canvas.drawLine(cx, cy - maxRadius, cx, cy + maxRadius, gridPaint)

        // Radar sweep as a fading wedge of rays.
        for (i in 0 until 26) {
            val rayAngle = Math.toRadians((angle + i * 2.6f).toDouble())
            val fade = 1f - i / 26f
            sweepPaint.color = 0xFF35DFFF.toInt()
            sweepPaint.alpha = (fade * 120).toInt()
            canvas.drawLine(
                cx, cy,
                cx + (maxRadius * cos(rayAngle)).toFloat(),
                cy + (maxRadius * sin(rayAngle)).toFloat(),
                sweepPaint
            )
        }

        // Orbit nodes with a glow dot at the sweep head.
        for (i in 0 until 3) {
            val orbit = Math.toRadians((angle * (1f + i * 0.35f) + i * 120f).toDouble())
            val radius = maxRadius * (0.42f + i * 0.17f)
            val nx = cx + (radius * cos(orbit)).toFloat()
            val ny = cy + (radius * sin(orbit)).toFloat()
            nodePaint.alpha = 90
            canvas.drawCircle(nx, ny, 7f * density, nodePaint)
            nodePaint.alpha = 255
            canvas.drawCircle(nx, ny, 2.6f * density, nodePaint)
        }

        // Sweep head.
        val headX = cx + (maxRadius * 0.95f * cos(Math.toRadians(angle.toDouble()))).toFloat()
        val headY = cy + (maxRadius * 0.95f * sin(Math.toRadians(angle.toDouble()))).toFloat()
        nodePaint.alpha = 255
        canvas.drawCircle(headX, headY, 4f * density, nodePaint)
    }
}
