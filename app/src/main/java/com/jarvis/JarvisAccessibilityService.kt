package com.jarvis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.graphics.Path
import android.accessibilityservice.GestureDescription
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class JarvisAccessibilityService : AccessibilityService() {

    private var tts: TextToSpeech? = null

    companion object {
        var instance: JarvisAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.setLanguage(Locale("hi", "IN"))
        }
        val info = serviceInfo ?: AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        info.notificationTimeout = 250
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        tts?.shutdown()
        super.onDestroy()
    }


    /**
     * Performs a bounded swipe inside the active, user-allowed app.
     * The gesture is limited to the central 60% of the display and does not target
     * system navigation/permission surfaces.
     */
    fun swipe(direction: String): Boolean {
        val root = allowedRoot() ?: return false
        val bounds = Rect()
        root.getBoundsInScreen(bounds)
        if (bounds.width() < 100 || bounds.height() < 100) return false

        val metrics = resources.displayMetrics
        val left = maxOf(bounds.left, (metrics.widthPixels * 0.20f).toInt())
        val right = minOf(bounds.right, (metrics.widthPixels * 0.80f).toInt())
        val top = maxOf(bounds.top, (metrics.heightPixels * 0.20f).toInt())
        val bottom = minOf(bounds.bottom, (metrics.heightPixels * 0.80f).toInt())
        if (right - left < 80 || bottom - top < 80) return false

        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        val path = Path()
        when (direction.lowercase(Locale.ROOT)) {
            "left" -> { path.moveTo(right - 20f, cy); path.lineTo(left + 20f, cy) }
            "right" -> { path.moveTo(left + 20f, cy); path.lineTo(right - 20f, cy) }
            "up" -> { path.moveTo(cx, bottom - 20f); path.lineTo(cx, top + 20f) }
            "down" -> { path.moveTo(cx, top + 20f); path.lineTo(cx, bottom - 20f) }
            else -> return false
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 350L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun showRecents() = performGlobalAction(GLOBAL_ACTION_RECENTS)

    /** All screen access is scoped to the user's per-app allow-list. */
    private fun allowedRoot(expectedPackage: String? = null): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val activePackage = root.packageName?.toString().orEmpty()
        if (activePackage.isBlank() ||
            (expectedPackage != null && activePackage != expectedPackage) ||
            !AppControlStore.isControlAllowed(this, activePackage)) {
            SafetyCenter.record(this, "ACCESSIBILITY_APP_BLOCKED")
            return null
        }
        return root
    }

    /** Returns the currently active package only when it is in the user's app allow-list. */
    fun activeAllowedPackage(): String? =
        allowedRoot()?.packageName?.toString()?.takeIf { it.isNotBlank() }

    fun scroll(down: Boolean): Boolean {
        val root = allowedRoot() ?: return false
        val node = findScrollable(root, 0, intArrayOf(0)) ?: return false
        return node.performAction(
            if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        )
    }

    private fun findScrollable(
        node: AccessibilityNodeInfo,
        depth: Int,
        visited: IntArray
    ): AccessibilityNodeInfo? {
        if (depth > 24 || visited[0]++ > 500) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollable(child, depth + 1, visited)
            if (found != null) return found
        }
        return null
    }

    fun readScreen(): String {
        val root = allowedRoot() ?: return "Is app ke liye Jarvis screen access allowed nahi hai."
        val sb = StringBuilder()
        collectText(root, sb, 0, intArrayOf(0))
        val result = sb.toString().trim()
        return if (result.isEmpty()) "Is screen par koi text nahi mila." else result
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        sb: StringBuilder,
        depth: Int,
        visited: IntArray
    ) {
        if (depth > 24 || visited[0]++ > 500 || sb.length >= 5000) return
        val label = node.text?.toString()?.takeIf { it.isNotBlank() }
            ?: node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
        if (label != null) sb.append(label.take(300)).append(". ")
        for (i in 0 until node.childCount) {
            if (sb.length >= 5000) break
            node.getChild(i)?.let { collectText(it, sb, depth + 1, visited) }
        }
    }

    fun tapByText(target: String, expectedPackage: String? = null): Boolean {
        val clean = target.trim().take(120)
        if (clean.isBlank()) return false
        val root = allowedRoot(expectedPackage) ?: return false
        val node = findByText(root, normalize(clean), 0, intArrayOf(0)) ?: return false
        var clickable: AccessibilityNodeInfo? = node
        var depth = 0
        while (clickable != null && !clickable.isClickable && depth++ < 16) {
            clickable = clickable.parent
        }
        val actionTarget = clickable ?: node
        val performed = actionTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        SafetyCenter.record(this, if (performed) "ACCESSIBILITY_TAP_PERFORMED" else "ACCESSIBILITY_TAP_FAILED")
        return performed
    }

    /** Performs an exact-label long press only inside an app explicitly allowed by AppControlStore. */
    fun longPressByText(target: String, expectedPackage: String? = null): Boolean {
        val clean = target.trim().take(120)
        if (clean.isBlank()) return false
        val root = allowedRoot(expectedPackage) ?: return false
        val node = findByText(root, normalize(clean), 0, intArrayOf(0)) ?: return false
        var actionTarget: AccessibilityNodeInfo? = node
        var depth = 0
        while (actionTarget != null && !actionTarget.isLongClickable && depth++ < 16) {
            actionTarget = actionTarget.parent
        }
        val longClickable = actionTarget?.takeIf { it.isLongClickable } ?: return false
        val performed = longClickable.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
        SafetyCenter.record(this, if (performed) "ACCESSIBILITY_LONG_PRESS_PERFORMED" else "ACCESSIBILITY_LONG_PRESS_FAILED")
        return performed
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    private fun findByText(
        node: AccessibilityNodeInfo,
        target: String,
        depth: Int,
        visited: IntArray
    ): AccessibilityNodeInfo? {
        val match = arrayOfNulls<AccessibilityNodeInfo>(1)
        val count = intArrayOf(0)
        collectExactMatches(node, target, depth, visited, match, count)
        // Ambiguous labels are rejected rather than tapping/holding the first matching control.
        return match[0].takeIf { count[0] == 1 }
    }

    private fun collectExactMatches(
        node: AccessibilityNodeInfo,
        target: String,
        depth: Int,
        visited: IntArray,
        match: Array<AccessibilityNodeInfo?>,
        count: IntArray
    ) {
        if (depth > 24 || visited[0]++ > 500 || count[0] > 1) return
        val text = node.text?.toString()?.let(::normalize)
        val desc = node.contentDescription?.toString()?.let(::normalize)
        if (text == target || desc == target) {
            count[0]++
            if (count[0] == 1) match[0] = node
            if (count[0] > 1) return
        }
        for (i in 0 until node.childCount) {
            if (count[0] > 1) return
            val child = node.getChild(i) ?: continue
            collectExactMatches(child, target, depth + 1, visited, match, count)
        }
    }
}
