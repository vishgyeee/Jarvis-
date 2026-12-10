package com.jarvis

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

/**
 * Shared raised-glass / 3D styling for every Jarvis screen.
 * Uses native elevation, a cyan rim, a vertical face gradient and press-depth feedback.
 */
object Jarvis3DStyle {
    private const val CYAN = 0xFF35DFFF.toInt()
    private const val DEEP = 0xFF07182B.toInt()
    private const val FACE_TOP = 0xFF17496A.toInt()
    private const val FACE_BOTTOM = 0xFF0A263F.toInt()

    fun apply(root: View) {
        when (root) {
            is Button -> styleButton(root)
            is EditText -> styleInput(root)
            is ViewGroup -> {
                for (i in 0 until root.childCount) apply(root.getChildAt(i))
            }
        }
    }

    fun styleButton(button: Button) {
        val density = button.resources.displayMetrics.density
        val radius = 14f * density
        val face = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(FACE_TOP, FACE_BOTTOM, DEEP)
        ).apply {
            cornerRadius = radius
            setStroke((1.4f * density).toInt().coerceAtLeast(1), CYAN)
        }
        button.background = if (Build.VERSION.SDK_INT >= 21) {
            RippleDrawable(ColorStateList.valueOf(0x665DEBFF), face, null)
        } else face
        button.setTextColor(Color.WHITE)
        button.textSize = button.textSize.coerceAtLeast(14f)
        button.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        button.minHeight = (50f * density).toInt()
        button.setPadding((16*density).toInt(), (12*density).toInt(), (16*density).toInt(), (12*density).toInt())
        button.elevation = 8f * density
        (button.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
            params.topMargin = (6f * density).toInt()
            params.bottomMargin = (6f * density).toInt()
            params.leftMargin = (2f * density).toInt()
            params.rightMargin = (2f * density).toInt()
            button.layoutParams = params
        }
        if (Build.VERSION.SDK_INT >= 21) button.stateListAnimator = null
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.translationY = 3f * density
                    view.elevation = 3f * density
                    view.scaleX = 0.985f
                    view.scaleY = 0.985f
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.translationY = 0f
                    view.elevation = 8f * density
                    view.scaleX = 1f
                    view.scaleY = 1f
                }
            }
            false
        }
    }

    fun styleDialog(dialog: AlertDialog) {
        dialog.window?.decorView?.let { apply(it) }
        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)
            .forEach { which -> dialog.getButton(which)?.let { styleButton(it) } }
        dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
            setColor(0xFF081A2D.toInt())
            cornerRadius = 18f * dialog.context.resources.displayMetrics.density
            setStroke((1.3f * dialog.context.resources.displayMetrics.density).toInt().coerceAtLeast(1), CYAN)
        })
    }

    private fun styleInput(input: EditText) {
        val density = input.resources.displayMetrics.density
        input.background = GradientDrawable().apply {
            setColor(0xFF0C1D31.toInt())
            cornerRadius = 13f * density
            setStroke((1.2f * density).toInt().coerceAtLeast(1), 0xFF278DB4.toInt())
        }
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(0xFF8CCFE5.toInt())
        input.setPadding((14*density).toInt(), (12*density).toInt(), (14*density).toInt(), (12*density).toInt())
        input.elevation = 3f * density
    }
}


fun AlertDialog.Builder.showJarvis3D(): AlertDialog {
    val dialog = create()
    dialog.setOnShowListener { Jarvis3DStyle.styleDialog(dialog) }
    dialog.show()
    return dialog
}
