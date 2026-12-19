package com.jarvis

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Shared screen chrome so every new Jarvis screen looks like one product. */
object JarvisUi {
    // Palette values are mutable so the same builders can render a dark or a light theme.
    var BACKGROUND = 0xFF040914.toInt()
        private set
    var ACCENT = 0xFF35DFFF.toInt()
        private set
    var MUTED = 0xFF8CCFE5.toInt()
        private set
    var CARD = 0xFF0A1B2B.toInt()
        private set
    var TEXT = 0xFFD6EEF9.toInt()
        private set
    var PANEL_TOP = 0xFF102538.toInt()
        private set
    var PANEL_BORDER = 0xFF236A8B.toInt()
        private set
    var INPUT_BG = 0xFF0C1D31.toInt()
        private set
    var INPUT_BORDER = 0xFF278DB4.toInt()
        private set
    var ACCENT_SOFT = 0xFF7FD8F0.toInt()
        private set

    /** Dark = the original neon night palette; light = high-contrast paper palette. */
    fun applyTheme(dark: Boolean) {
        if (dark) {
            BACKGROUND = 0xFF040914.toInt()
            ACCENT = 0xFF35DFFF.toInt()
            MUTED = 0xFF8CCFE5.toInt()
            CARD = 0xFF0A1B2B.toInt()
            TEXT = 0xFFD6EEF9.toInt()
            PANEL_TOP = 0xFF102538.toInt()
            PANEL_BORDER = 0xFF236A8B.toInt()
            INPUT_BG = 0xFF0C1D31.toInt()
            INPUT_BORDER = 0xFF278DB4.toInt()
            ACCENT_SOFT = 0xFF7FD8F0.toInt()
        } else {
            BACKGROUND = 0xFFF2F7FB.toInt()
            ACCENT = 0xFF0A6C8F.toInt()
            MUTED = 0xFF3F6072.toInt()
            CARD = 0xFFFFFFFF.toInt()
            TEXT = 0xFF10202B.toInt()
            PANEL_TOP = 0xFFFFFFFF.toInt()
            PANEL_BORDER = 0xFF9BC3D6.toInt()
            INPUT_BG = 0xFFFFFFFF.toInt()
            INPUT_BORDER = 0xFF7FB2C9.toInt()
            ACCENT_SOFT = 0xFF0A6C8F.toInt()
        }
    }

    fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    fun column(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(context, 18), dp(context, 20), dp(context, 18), dp(context, 28))
        setBackgroundColor(BACKGROUND)
    }

    /** Wraps the column in a scroll view and applies the global 3D styling pass. */
    fun screen(context: Context, column: LinearLayout): View {
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            setBackgroundColor(BACKGROUND)
            addView(column, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        Jarvis3DStyle.apply(scroll)
        return scroll
    }

    fun title(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 24f
        setTextColor(ACCENT)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        gravity = Gravity.CENTER
        letterSpacing = 0.08f
        setPadding(0, dp(context, 6), 0, dp(context, 4))
    }

    fun caption(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 10f
        letterSpacing = 0.18f
        setTextColor(MUTED)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, dp(context, 12))
    }

    fun heading(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 15f
        setTextColor(TEXT)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(0, dp(context, 14), 0, dp(context, 6))
    }

    fun body(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        textSize = 13.5f
        setTextColor(TEXT)
        setLineSpacing(dp(context, 3).toFloat(), 1f)
        setPadding(0, dp(context, 4), 0, dp(context, 8))
        setTextIsSelectable(true)
    }

    /** Rounded, rim-lit panel used for cards and result blocks. */
    fun panel(context: Context, accent: Int = PANEL_BORDER): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(PANEL_TOP, CARD)
            ).apply {
                cornerRadius = dp(context, 16).toFloat()
                setStroke(dp(context, 1).coerceAtLeast(1), accent)
            }
            elevation = dp(context, 4).toFloat()
        }

    fun statCard(context: Context, label: String, value: String, note: String): LinearLayout =
        panel(context).apply {
            addView(TextView(context).apply {
                text = label
                textSize = 10f
                letterSpacing = 0.16f
                setTextColor(MUTED)
            })
            addView(TextView(context).apply {
                text = value
                textSize = 20f
                setTextColor(TEXT)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setPadding(0, dp(context, 2), 0, 0)
            })
            addView(TextView(context).apply {
                text = note
                textSize = 11f
                setTextColor(ACCENT_SOFT)
            })
        }

    fun field(context: Context, hint: String, multiline: Boolean = false): EditText = EditText(context).apply {
        this.hint = hint
        textSize = 14f
        setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
        maxLines = if (multiline) 6 else 2
        background = GradientDrawable().apply {
            setColor(INPUT_BG)
            cornerRadius = dp(context, 12).toFloat()
            setStroke(dp(context, 1).coerceAtLeast(1), INPUT_BORDER)
        }
        setTextColor(TEXT)
        setHintTextColor(MUTED)
    }

    fun actionButton(
        context: Context,
        label: String,
        hint: String? = null,
        accent: Int = ACCENT,
        animations: Boolean = true,
        onPress: () -> Unit
    ): Jarvis3DButton = Jarvis3DButton(context, label, accent, animations, hint).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(context, if (hint == null) 52 else 58)
        ).apply { topMargin = dp(context, 6); bottomMargin = dp(context, 6) }
        this.onPress = onPress
    }

    /** Standard framework button for secondary actions; keeps key-entry behaviour familiar. */
    fun plainButton(context: Context, label: String, onPress: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setOnClickListener { onPress() }
            Jarvis3DStyle.styleButton(this)
        }

    fun toast(context: Context, text: String) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }

    fun dialog(context: Context, title: String, message: String) {
        AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("THEEK HAI", null)
            .showJarvis3D()
    }

    /** Spacer to keep card groups breathing. */
    fun gap(context: Context, height: Int = 8): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, height))
    }
}
