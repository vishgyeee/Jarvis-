package com.jarvis

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Optional, user-started floating control. It is never started automatically.
 * The bubble offers an immediate kill switch and a separate close control.
 */
class FloatingControlService : Service() {
    private var windowManager: WindowManager? = null
    private var root: LinearLayout? = null
    private var status: TextView? = null
    private var panel: LinearLayout? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (root != null) {
            refreshStatus()
            return START_NOT_STICKY
        }
        try {
            showOverlay()
        } catch (_: Exception) {
            removeOverlay()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 10)
            setBackgroundColor(0xEE101A2B.toInt())
        }
        val bubble = Button(this).apply {
            text = "J"
            contentDescription = "Open Jarvis floating controls"
            textSize = 18f
            setOnClickListener { togglePanel() }
        }
        status = TextView(this).apply {
            textSize = 12f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 6, 8, 6)
        }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        panel?.addView(status)
        panel?.addView(TextView(this).apply {
            text = "Floating controls active"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 11f
        })
        container.orientation = LinearLayout.HORIZONTAL
        container.addView(bubble)
        container.addView(Button(this).apply {
            text = "STOP"
            contentDescription = "Emergency stop Jarvis immediately"
            setOnClickListener { emergencyStop() }
        })
        container.addView(Button(this).apply {
            text = "×"
            contentDescription = "Close floating controls"
            setOnClickListener { stopSelf() }
        })
        container.addView(panel)
        root = container
        refreshStatus()

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = 12
            y = 0
        }
        windowManager?.addView(container, params)
    }

    private fun togglePanel() {
        val target = panel ?: return
        target.visibility = if (target.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        refreshStatus()
    }

    private fun refreshStatus() {
        status?.text = when {
            SafetyCenter.isKillSwitchActive(this) -> "Jarvis STOPPED"
            JarvisService.isRunning -> "Jarvis LISTENING"
            else -> "Jarvis IDLE"
        }
    }

    private fun emergencyStop() {
        SafetyCenter.setKillSwitch(this, true)
        stopService(Intent(this, JarvisService::class.java).apply {
            action = JarvisService.ACTION_STOP
        })
        refreshStatus()
    }

    private fun removeOverlay() {
        val view = root ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
            // The system may already have removed the overlay after permission revocation.
        }
        root = null
        status = null
        panel = null
        windowManager = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
