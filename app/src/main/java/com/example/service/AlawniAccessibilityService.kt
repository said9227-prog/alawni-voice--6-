package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AlawniAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AlawniAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val protectedPackageKeywords = listOf(
            "wallet", "pay", "bank", "keyguard", "biometric", "lockscreen", "credential"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally passive: actions run only when explicitly triggered by spoken user commands.
    }

    override fun onInterrupt() {
        // No continuous background state to tear down
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
            _isConnected.value = false
        }
    }

    fun currentForegroundPackage(): String? {
        return rootInActiveWindow?.packageName?.toString()
    }

    fun isProtectedScreen(): Boolean {
        val root = rootInActiveWindow ?: return false
        val pkg = root.packageName?.toString()?.lowercase().orEmpty()
        if (protectedPackageKeywords.any { pkg.contains(it) }) return true
        return containsPasswordField(root)
    }

    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    fun performRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)

    fun performNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    fun performQuickSettings(): Boolean = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)

    fun performScreenshot(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    fun performScroll(down: Boolean): Boolean {
        val root = rootInActiveWindow
        if (root != null) {
            val action = if (down) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            val scrollable = findNodeBreadthFirst(root) { node ->
                node.isScrollable && node.actionList.any { it.id == action }
            }
            if (scrollable != null && scrollable.performAction(action)) {
                return true
            }
        }
        return performSwipeGesture(down)
    }

    fun clickControlByLabel(label: String): Result<String> {
        if (isProtectedScreen()) {
            return Result.failure(
                SecurityException("Refused: Protected login, security, or payment screen detected.")
            )
        }
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active window accessible."))

        val query = label.lowercase().trim()
        val match = findNodeBreadthFirst(root) { node ->
            if (node.isPassword) return@findNodeBreadthFirst false
            val text = node.text?.toString()?.lowercase()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase()?.trim().orEmpty()
            val matches = text == query || desc == query || text.contains(query) || desc.contains(query)
            matches && (node.isClickable || findClickableParent(node) != null)
        } ?: return Result.failure(IllegalStateException("Control '$label' not found on current screen."))

        val clickableTarget = if (match.isClickable) match else findClickableParent(match)
        val clicked = clickableTarget?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        return if (clicked) {
            Result.success("Tapped '$label'")
        } else {
            Result.failure(IllegalStateException("Unable to tap '$label'."))
        }
    }

    fun typeTextIntoFocusedField(text: String): Result<String> {
        if (isProtectedScreen()) {
            return Result.failure(
                SecurityException("Refused: Cannot enter text on password, security, or payment screens.")
            )
        }
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active window accessible."))

        val target = findNodeBreadthFirst(root) { node ->
            node.isEditable && !node.isPassword && (node.isFocused || node.isEnabled)
        } ?: return Result.failure(IllegalStateException("No editable non-password text field found."))

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            Result.success("Typed \"$text\"")
        } else {
            Result.failure(IllegalStateException("Failed to set text in target field."))
        }
    }

    fun readVisibleLabels(limit: Int = 12): Result<List<String>> {
        if (isProtectedScreen()) {
            return Result.failure(
                SecurityException("Refused: Screen contains password or protected payment content.")
            )
        }
        val root = rootInActiveWindow
            ?: return Result.failure(IllegalStateException("No active window accessible."))

        val labels = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && labels.size < limit) {
            val node = queue.removeFirst()
            if (!node.isPassword && node.isVisibleToUser) {
                val txt = node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }
                if (txt != null && txt !in labels) {
                    labels.add(txt)
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return Result.success(labels)
    }

    private fun performSwipeGesture(scrollDown: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (scrollDown) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.28f
        val endY = if (scrollDown) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f

        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 260L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun containsPasswordField(root: AccessibilityNodeInfo): Boolean {
        return findNodeBreadthFirst(root) { it.isPassword } != null
    }

    private fun findClickableParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current = node.parent
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun findNodeBreadthFirst(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (predicate(node)) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }
}
