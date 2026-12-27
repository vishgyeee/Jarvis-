package com.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.LinearLayout

/**
 * Permission manager: shows the real grant state of every permission Jarvis can use and takes the
 * user straight to the right Android screen. Nothing is granted automatically.
 */
class PermissionManagerActivity : Activity() {

    private lateinit var listBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "PERMISSIONS"))
        column.addView(JarvisUi.caption(context, "SIRF AAPKI MARZI SE"))

        listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listBox)

        column.addView(JarvisUi.body(context,
            "Jarvis bina permission ke kuch nahi karta. Har permission alag se di jaati hai aur " +
                "Android Settings se kabhi bhi wapas li ja sakti hai."
        ))

        setContentView(JarvisUi.screen(context, column))
        refresh()
    }

    override fun onResume() {
        super.onResume()
        if (::listBox.isInitialized) refresh()
    }

    private fun refresh() {
        val context = this
        listBox.removeAllViews()

        row(
            "Microphone", "Voice commands aur wake phrase",
            has(Manifest.permission.RECORD_AUDIO),
            "Grant karo"
        ) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 41) }

        row(
            "Contacts", "Naam se call karne ke liye",
            has(Manifest.permission.READ_CONTACTS),
            "Grant karo"
        ) { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 42) }

        if (Build.VERSION.SDK_INT >= 33) {
            row(
                "Notifications", "Reminders aur listening notification",
                has(Manifest.permission.POST_NOTIFICATIONS),
                "Grant karo"
            ) { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 43) }
        }

        row(
            "Calendar", "Aaj ke events dashboard par",
            has(Manifest.permission.READ_CALENDAR),
            "Grant karo"
        ) { requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 44) }

        row(
            "Accessibility service", "Screen padhna aur navigation (optional)",
            accessibilityEnabled(),
            "Settings kholo"
        ) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        row(
            "Display over other apps", "Optional floating status bubble with emergency stop",
            Settings.canDrawOverlays(this),
            "Settings kholo"
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + packageName)
            )
            try {
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
        }

        row(
            "Battery optimization", "Background listening band na ho",
            batteryIgnored(),
            "Settings kholo"
        ) {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + packageName)
            )
            try {
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        if (Settings.canDrawOverlays(this)) {
            val overlayCard = JarvisUi.panel(context)
            overlayCard.addView(JarvisUi.heading(context, "Floating Jarvis control"))
            overlayCard.addView(JarvisUi.body(context,
                "Bubble sirf tab chalega jab aap ise yahan se manually start karoge. STOP JARVIS dabane par listening band hogi aur Kill Switch active hoga."
            ))
            overlayCard.addView(JarvisUi.plainButton(context, "Floating bubble chalu karo") {
                try {
                    startService(Intent(this, FloatingControlService::class.java))
                } catch (_: Exception) {
                    refresh()
                }
            })
            overlayCard.addView(JarvisUi.plainButton(context, "Floating bubble band karo") {
                stopService(Intent(this, FloatingControlService::class.java))
            })
            listBox.addView(overlayCard)
            listBox.addView(JarvisUi.gap(context, 8))
        }

        listBox.addView(JarvisUi.gap(context, 10))
        listBox.addView(JarvisUi.body(context,
            "Floating bubble optional hai. Android ya phone manufacturer background service ko kabhi bhi rok sakta hai; isliye notification aur main app ke Stop controls bhi available rahenge."
        ))
    }

    private fun row(title: String, why: String, granted: Boolean, actionLabel: String, onAction: () -> Unit) {
        val context = this
        val card = JarvisUi.panel(context)
        card.addView(JarvisUi.heading(context, (if (granted) "✅ " else "⚠️ ") + title))
        card.addView(JarvisUi.body(context, why + "\nStatus: " + if (granted) "granted" else "not granted"))
        if (!granted) {
            card.addView(JarvisUi.plainButton(context, actionLabel) { onAction() })
        }
        listBox.addView(card)
        listBox.addView(JarvisUi.gap(context, 8))
    }

    private fun has(permission: String): Boolean =
        checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun accessibilityEnabled(): Boolean {
        val enabled = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        } catch (_: Exception) {
            null
        } ?: return false
        return enabled.contains(packageName + "/.JarvisAccessibilityService") ||
            enabled.contains(packageName + "/com.jarvis.JarvisAccessibilityService")
    }

    private fun batteryIgnored(): Boolean = try {
        val power = getSystemService(PowerManager::class.java)
        power?.isIgnoringBatteryOptimizations(packageName) == true
    } catch (_: Exception) {
        false
    }
}
