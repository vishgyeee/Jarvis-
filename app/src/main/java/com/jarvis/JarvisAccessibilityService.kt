package com.jarvis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Reads and acts on the screen only when the user explicitly asks. It never listens to
 * screen content in the background (onAccessibilityEvent is intentionally empty).
 */
class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
        private const val MAX_NODES = 400
        private const val MAX_DEPTH = 30
        private const val MAX_CLICKABLE_HOPS = 6
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // Keep the XML-declared capabilities; only narrow the events to window changes.
        val info = serviceInfo ?: AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.notificationTimeout = 250
        serviceInfo = info
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun showRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    /** Package of the window currently in front, used to bind an approval to one app. */
    fun activePackage(): String? = rootInActiveWindow?.packageName?.toString()

    fun scroll(down: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findScrollable(root, 0) ?: return false
        return node.performAction(
            if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        )
    }

    private fun findScrollable(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > MAX_DEPTH) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollable(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    /** Visible text only: password fields are skipped and size is bounded so TTS never overflows. */
    fun readScreen(maxChars: Int = 3500): String {
        val root = rootInActiveWindow ?: return "Screen par kuch nahi mil raha."
        val sb = StringBuilder()
        collectText(root, sb, 0, intArrayOf(0), maxChars)
        val result = sb.toString().trim().take(maxChars)
        return if (result.isEmpty()) "Is screen par koi text nahi mila." else result
    }

    private fun collectText(
        node: AccessibilityNodeInfo, sb: StringBuilder, depth: Int, counter: IntArray, maxChars: Int
    ) {
        if (depth > MAX_DEPTH || counter[0] >= MAX_NODES || sb.length >= maxChars) return
        counter[0]++
        if (node.isPassword) return
        if (node.isVisibleToUser) {
            val text = node.text
            if (!text.isNullOrBlank()) sb.append(text).append(". ")
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, sb, depth + 1, counter, maxChars)
        }
    }

    /**
     * Taps a visible control by its label. Returns false when nothing matches, when the match is
     * ambiguous (several controls share the label) or when the foreground app is not
     * [expectedPackage]. The node is looked up again at tap time, so stale screens are never used.
     */
    fun tapByText(target: String, expectedPackage: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        if (expectedPackage != null && root.packageName?.toString() != expectedPackage) return false
        val wanted = target.trim().lowercase(Locale.ROOT)
        if (wanted.isEmpty()) return false
        val exact = mutableListOf<AccessibilityNodeInfo>()
        val partial = mutableListOf<AccessibilityNodeInfo>()
        collectMatches(root, wanted, exact, partial, 0, intArrayOf(0))
        val chosen = when {
            exact.size == 1 -> exact[0]
            exact.isEmpty() && partial.size == 1 -> partial[0]
            else -> return false
        }
        var clickable: AccessibilityNodeInfo? = chosen
        var hops = 0
        while (clickable != null && !clickable.isClickable && hops < MAX_CLICKABLE_HOPS) {
            clickable = clickable.parent
            hops++
        }
        val node = clickable?.takeIf { it.isClickable } ?: return false
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun collectMatches(
        node: AccessibilityNodeInfo, wanted: String,
        exact: MutableList<AccessibilityNodeInfo>, partial: MutableList<AccessibilityNodeInfo>,
        depth: Int, counter: IntArray
    ) {
        if (depth > MAX_DEPTH || counter[0] >= MAX_NODES) return
        counter[0]++
        if (node.isPassword) return
        if (node.isVisibleToUser) {
            val text = node.text?.toString()?.trim()?.lowercase(Locale.ROOT)
            val desc = node.contentDescription?.toString()?.trim()?.lowercase(Locale.ROOT)
            if (text == wanted || desc == wanted) exact.add(node)
            else if ((text != null && text.contains(wanted)) || (desc != null && desc.contains(wanted))) partial.add(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectMatches(child, wanted, exact, partial, depth + 1, counter)
        }
    }
}
