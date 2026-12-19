package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccessibilityActionResult(
    val success: Boolean,
    val message: String,
)

/**
 * Explicit-consent Android Accessibility Service for user-triggered text editing and navigation.
 *
 * Security & privacy rules:
 *  - Strictly disabled until the user manually enables it in Android Accessibility Settings.
 *  - Never reads or modifies password fields (isPassword == true).
 *  - Never records keystrokes or monitors text passively in the background.
 *  - Executes actions ONLY when explicitly triggered by the authenticated owner.
 */
class SonicAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no passive keylogging or screen scraping in background.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        _isConnected.value = false
        super.onDestroy()
    }

    private fun findFocusedEditableNode(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.isEditable && !focused.isPassword) {
            return focused
        }
        return findEditableRecursive(root)
    }

    private fun findEditableRecursive(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused && !node.isPassword) return node
        for (i in 0 until node.childCount) {
            val found = findEditableRecursive(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun typeText(textToType: String, append: Boolean = true): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(
                false,
                "No editable non-password text field is currently focused.",
            )
        val existing = node.text?.toString().orEmpty()
        val finalText = if (append && existing.isNotEmpty()) "$existing $textToType" else textToType
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, finalText)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            AccessibilityActionResult(true, "Typed into focused field")
        } else {
            AccessibilityActionResult(false, "Target app blocked automated text insertion.")
        }
    }

    fun pasteFromClipboard(): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(false, "Focus a non-password text field first to paste.")
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        if (ok) return AccessibilityActionResult(true, "Pasted clipboard text")

        // Fallback via ClipboardManager -> ACTION_SET_TEXT when ACTION_PASTE isn't handled
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        if (clipText.isBlank()) {
            return AccessibilityActionResult(false, "Clipboard is empty.")
        }
        return typeText(clipText, append = true)
    }

    fun copyFocusedText(): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(false, "No focused text field to copy from.")
        val copiedAction = node.performAction(AccessibilityNodeInfo.ACTION_COPY)
        if (copiedAction) return AccessibilityActionResult(true, "Copied selected text")

        val text = node.text?.toString().orEmpty()
        if (text.isBlank()) {
            return AccessibilityActionResult(false, "Focused field is empty.")
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("SONIC AI", text))
        return AccessibilityActionResult(true, "Copied field text to clipboard")
    }

    fun selectAllText(): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(false, "Focus a non-password text field first.")
        val len = node.text?.length ?: 0
        if (len == 0) return AccessibilityActionResult(false, "Field is empty.")
        val args = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
        return if (ok) {
            AccessibilityActionResult(true, "Selected all text ($len chars)")
        } else {
            AccessibilityActionResult(false, "Target app does not support select-all via Accessibility.")
        }
    }

    fun deleteText(deleteLastWordOnly: Boolean): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(false, "Focus a non-password text field first.")
        val current = node.text?.toString().orEmpty()
        if (current.isEmpty()) return AccessibilityActionResult(false, "Field is already empty.")
        val updated = if (deleteLastWordOnly) {
            current.trimEnd().substringBeforeLast(' ', missingDelimiterValue = "")
        } else {
            ""
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            AccessibilityActionResult(true, if (deleteLastWordOnly) "Deleted last word" else "Cleared text field")
        } else {
            AccessibilityActionResult(false, "Target app blocked text deletion.")
        }
    }

    fun replaceText(findText: String, replacementText: String): AccessibilityActionResult {
        val node = findFocusedEditableNode()
            ?: return AccessibilityActionResult(false, "Focus a non-password text field first.")
        val current = node.text?.toString().orEmpty()
        if (!current.contains(findText, ignoreCase = true)) {
            return AccessibilityActionResult(false, "\"$findText\" was not found in the focused field.")
        }
        val updated = current.replace(findText, replacementText, ignoreCase = true)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            AccessibilityActionResult(true, "Replaced \"$findText\" with \"$replacementText\"")
        } else {
            AccessibilityActionResult(false, "Target app blocked text replacement.")
        }
    }

    fun performNavAction(globalAction: Int, label: String): AccessibilityActionResult {
        val ok = performGlobalAction(globalAction)
        return if (ok) {
            AccessibilityActionResult(true, "Navigated: $label")
        } else {
            AccessibilityActionResult(false, "Android could not perform $label.")
        }
    }

    companion object {
        @Volatile
        private var instance: SonicAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun active(): SonicAccessibilityService? = instance
    }
}
