package com.jarvis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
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
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        info.notificationTimeout = 250
        info.canRetrieveWindowContent = true
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        tts?.shutdown()
        super.onDestroy()
    }

    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun showRecents() = performGlobalAction(GLOBAL_ACTION_RECENTS)

    /** All screen access is scoped to the user's per-app allow-list. */
    private fun allowedRoot(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val activePackage = root.packageName?.toString().orEmpty()
        if (activePackage.isBlank() || !AppControlStore.isControlAllowed(this, activePackage)) {
            SafetyCenter.record(this, "ACCESSIBILITY_APP_BLOCKED")
            return null
        }
        return root
    }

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

    fun tapByText(target: String): Boolean {
        val clean = target.trim().take(120)
        if (clean.isBlank()) return false
        val root = allowedRoot() ?: return false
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

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()

    private fun findByText(
        node: AccessibilityNodeInfo,
        target: String,
        depth: Int,
        visited: IntArray
    ): AccessibilityNodeInfo? {
        if (depth > 24 || visited[0]++ > 500) return null
        val text = node.text?.toString()?.let(::normalize)
        val desc = node.contentDescription?.toString()?.let(::normalize)
        // Exact label matching prevents a short command from matching a different control.
        if (text == target || desc == target) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findByText(child, target, depth + 1, visited)
            if (found != null) return found
        }
        return null
    }
}
