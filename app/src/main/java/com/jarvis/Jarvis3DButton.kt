package com.jarvis

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * A Canvas-drawn "3D" button: raised face, rim light, soft ground shadow and a press that
 * physically sinks the face. This is real-time 2D vector rendering with depth shading —
 * not a 3D engine — and it never loads a model or a texture.
 */
class Jarvis3DButton(
    context: Context,
    private var label: String,
    private val accent: Int = 0xFF35DFFF.toInt(),
    private val animations: Boolean = true,
    private var subtitle: String? = null
) : View(context) {

    var onPress: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var press = 0f
    private var pressAnimator: ValueAnimator? = null
    private var pulse = 0f
    private var pulseAnimator: ValueAnimator? = null

    init {
        isClickable = true
        setOnClickListener { onPress?.invoke() }
        rimPaint.style = Paint.Style.STROKE
        rimPaint.strokeWidth = 1.4f * density
        rimPaint.color = accent
        glossPaint.color = Color.argb(38, 255, 255, 255)
        shadowPaint.color = Color.argb(90, 0, 0, 0)
        textPaint.color = Color.WHITE
        textPaint.textSize = 15f * density
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        subPaint.color = 0xFF7FD8F0.toInt()
        subPaint.textSize = 10f * density
        subPaint.textAlign = Paint.Align.CENTER
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> animatePress(1f)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> animatePress(0f)
            }
            false
        }
        if (animations) startPulse()
    }

    fun setLabel(text: String, hint: String? = subtitle) {
        label = text
        subtitle = hint
        invalidate()
    }

    private fun animatePress(target: Float) {
        if (!animations) {
            press = target
            invalidate()
            return
        }
        pressAnimator?.cancel()
        pressAnimator = ValueAnimator.ofFloat(press, target).apply {
            duration = 90L
            addUpdateListener {
                press = (it.animatedValue as? Float) ?: target
                invalidate()
            }
            start()
        }
    }

    private fun startPulse() {
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                pulse = (it.animatedValue as? Float) ?: 0f
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        pressAnimator?.cancel()
        pulseAnimator?.cancel()
        pressAnimator = null
        pulseAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val depth = (7f * density) * (1f - press * 0.65f)
        val inset = 2f * density
        val top = inset + press * 3f * density
        val bottom = h - inset - depth + press * 3f * density

        // Ground shadow grows softer as the button lifts.
        rect.set(inset + 2f * density, h - depth * 0.9f, w - inset - 2f * density, h - inset * 0.5f)
        shadowPaint.color = Color.argb((70 + (press * 60).toInt()).coerceAtMost(150), 0, 0, 0)
        canvas.drawRoundRect(rect, 14f * density, 14f * density, shadowPaint)

        // Raised face with a vertical gradient for depth.
        rect.set(inset, top, w - inset, bottom)
        facePaint.shader = LinearGradient(
            0f, top, 0f, bottom,
            intArrayOf(0xFF1B527A.toInt(), 0xFF12324C.toInt(), 0xFF081A2C.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, 14f * density, 14f * density, facePaint)

        // Cyan rim with a travelling highlight (the "neon energy" pulse).
        rimPaint.color = accent
        rimPaint.alpha = 200 + (pulse * 55).toInt()
        canvas.drawRoundRect(rect, 14f * density, 14f * density, rimPaint)

        // Top gloss band makes the face read as a physical surface.
        val glossHeight = (bottom - top) * 0.34f
        rect.set(inset + 3f * density, top + 2f * density, w - inset - 3f * density, top + glossHeight)
        canvas.drawRoundRect(rect, 11f * density, 11f * density, glossPaint)

        // Text block, vertically centred in the face.
        val faceCenter = (top + bottom) / 2f
        val hasSub = !subtitle.isNullOrBlank()
        val labelY = if (hasSub) faceCenter - 2f * density else faceCenter + textPaint.textSize * 0.35f
        canvas.drawText(label, w / 2f, labelY, textPaint)
        if (hasSub) {
            canvas.drawText(subtitle!!, w / 2f, labelY + 15f * density, subPaint)
        }
    }
}
