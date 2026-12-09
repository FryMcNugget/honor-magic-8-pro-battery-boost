package dev.batteryboost

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * Drives Honor's Battery page: open the "Battery mode" chooser, pick the requested mode, then leave.
 * Everything that depends on how Honor lays the screen out lives in [Screen].
 */
class ModeSwitchService : AccessibilityService() {

    private object Screen {
        const val MODE_ROW_ID = "${HonorPower.SYSTEM_MANAGER}:id/power_mode_layout"
        const val MODE_ROW_TEXT = "Battery mode"
        const val OPTION_ID = "${HonorPower.SYSTEM_MANAGER}:id/use_mode_title"
        fun optionText(mode: Int) = HonorPower.modeName(mode)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var nextActionAt = 0L
    private var clicks = 0
    private var closing = 0

    private val tick = object : Runnable {
        override fun run() {
            step()
            if (Boost.pending != null || closing > 0) handler.postDelayed(this, 250)
        }
    }

    override fun onServiceConnected() {
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (Boost.pending == null && closing == 0) return
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onInterrupt() = Unit

    private fun step() {
        val now = SystemClock.uptimeMillis()
        if (now < nextActionAt) return
        if (closing > 0) {
            closeBatteryPage()
            return
        }
        val request = Boost.pending ?: return
        if (HonorPower.mode(this) == request.mode) {
            finish(success = true)
            return
        }
        if (now > request.deadline) {
            fail(request, "Timed out")
            return
        }
        val root = rootInActiveWindow ?: return
        if (root.packageName != HonorPower.SYSTEM_MANAGER) return

        val target = findOption(root, request.mode) ?: findModeRow(root)
        if (target == null) return
        if (++clicks > 6) {
            fail(request, "Clicked $clicks times without the mode changing")
            return
        }
        clickableAncestor(target)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        nextActionAt = now + 600
    }

    private fun findOption(root: AccessibilityNodeInfo, mode: Int): AccessibilityNodeInfo? {
        val label = Screen.optionText(mode)
        root.findAccessibilityNodeInfosByViewId(Screen.OPTION_ID)
            .firstOrNull { it.text?.toString() == label }?.let { return it }
        // Fallback for a renamed layout: a dialog without the main page's mode row that lists the label.
        if (findModeRow(root) != null) return null
        return root.findAccessibilityNodeInfosByText(label).firstOrNull { it.text?.toString() == label }
    }

    private fun findModeRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByViewId(Screen.MODE_ROW_ID).firstOrNull()
            ?: root.findAccessibilityNodeInfosByText(Screen.MODE_ROW_TEXT)
                .firstOrNull { it.text?.toString() == Screen.MODE_ROW_TEXT && clickableAncestor(it) != null }

    private fun clickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        while (current != null && !current.isClickable) current = current.parent
        return current
    }

    private fun finish(success: Boolean) {
        Boost.clear()
        clicks = 0
        if (success) Boost.clearFailure(this)
        Boost.refreshTile(this)
        closing = 6
        nextActionAt = SystemClock.uptimeMillis() + 300
    }

    private fun closeBatteryPage() {
        val root = rootInActiveWindow
        if (root != null && root.packageName != HonorPower.SYSTEM_MANAGER) {
            closing = 0
            return
        }
        if (root != null) performGlobalAction(GLOBAL_ACTION_BACK)
        closing--
        nextActionAt = SystemClock.uptimeMillis() + 350
    }

    private fun fail(request: Boost.Request, reason: String) {
        val report = buildString {
            appendLine("Wanted: ${HonorPower.modeName(request.mode)}")
            appendLine("Mode now: ${HonorPower.modeName(HonorPower.mode(this@ModeSwitchService))}")
            appendLine("Reason: $reason")
            appendLine("Screen:")
            rootInActiveWindow?.let { dump(it, 0, this) } ?: appendLine("(no window)")
        }
        Log.w(TAG, report)
        Boost.recordFailure(this, report)
        Toast.makeText(this, "Battery Boost couldn't switch the mode. Open the app for details.", Toast.LENGTH_LONG).show()
        finish(success = false)
    }

    private fun dump(node: AccessibilityNodeInfo, depth: Int, out: StringBuilder) {
        if (depth > 40) return
        val id = node.viewIdResourceName
        val text = node.text?.toString()?.replace('\n', ' ')
        if (id != null || !text.isNullOrBlank()) {
            out.append("  ".repeat(depth.coerceAtMost(12)))
            id?.let { out.append(it.substringAfter(":id/")).append(' ') }
            text?.let { out.append('"').append(it.take(60)).append('"') }
            if (node.isClickable) out.append(" [click]")
            out.appendLine()
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { dump(it, depth + 1, out) }
    }

    private companion object {
        const val TAG = "BatteryBoost"
    }
}
