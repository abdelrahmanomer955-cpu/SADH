package com.sada.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class CallAccessibilityService : AccessibilityService() {

    private var isCallSessionActive: Boolean = false
    private var activePhoneNumber: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkgName = event.packageName?.toString().orEmpty()
        if (!isDialerOrCallPackage(pkgName)) return

        val settings = SadaStore.loadSettings(this)
        if (!settings.autoRecordEnabled || settings.recordingMode == RecordingMode.MANUAL) {
            return
        }

        val extractedText = collectWindowTexts(rootInActiveWindow)
        val combinedText = (extractedText + event.text.mapNotNull { it?.toString() }).joinToString(" ")

        val looksLikeActiveCall = hasActiveCallIndicators(combinedText)
        val looksLikeEndedCall = hasEndedCallIndicators(combinedText)

        if (looksLikeActiveCall && !isCallSessionActive) {
            val detectedNumber = extractPhoneOrLabel(combinedText)
            val shouldRecord = when (settings.recordingMode) {
                RecordingMode.AUTO_ALL -> true
                RecordingMode.SELECTED_CONTACTS -> {
                    settings.selectedContacts.any { contact ->
                        contact.isNotBlank() && combinedText.contains(contact, ignoreCase = true)
                    }
                }
                RecordingMode.MANUAL -> false
            }

            if (shouldRecord) {
                isCallSessionActive = true
                activePhoneNumber = detectedNumber
                RecorderService.startService(
                    context = this,
                    phoneNumber = detectedNumber,
                    contactName = ""
                )
            }
        } else if (looksLikeEndedCall && isCallSessionActive) {
            isCallSessionActive = false
            activePhoneNumber = ""
            RecorderService.stopService(this)
        }
    }

    private fun isDialerOrCallPackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val lower = pkg.lowercase()
        return lower.contains("dialer") ||
            lower.contains("incallui") ||
            lower.contains("telecom") ||
            lower.contains("phone") ||
            lower.contains("contacts")
    }

    private fun collectWindowTexts(root: AccessibilityNodeInfo?): List<String> {
        val result = mutableListOf<String>()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { result.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { result.add(it) }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i))
            }
        }
        runCatching { walk(root) }
        return result
    }

    private fun hasActiveCallIndicators(text: String): Boolean {
        val lower = text.lowercase()
        val activeKeywords = listOf(
            "mute", "speaker", "keypad", "hold", "add call", "end call",
            "كتم", "مكبر الصوت", "لوحة المفاتيح", "انتظار", "إنهاء", "جاري الاتصال", "مكالمة"
        )
        return activeKeywords.any { lower.contains(it) }
    }

    private fun hasEndedCallIndicators(text: String): Boolean {
        val lower = text.lowercase()
        val endedKeywords = listOf(
            "call ended", "disconnected", "ended",
            "انتهت المكالمة", "تم إنهاء المكالمة", "انقطع الاتصال"
        )
        return endedKeywords.any { lower.contains(it) }
    }

    private fun extractPhoneOrLabel(text: String): String {
        val match = Regex("""\+?\d[\d\s\-]{5,16}\d""").find(text)
        return match?.value?.trim().orEmpty()
    }

    override fun onInterrupt() {
        if (isCallSessionActive) {
            isCallSessionActive = false
            activePhoneNumber = ""
            RecorderService.stopService(this)
        }
    }

    override fun onDestroy() {
        if (instance == this) {
            instance = null
        }
        super.onDestroy()
    }

    companion object {
        var instance: CallAccessibilityService? = null
            private set
    }
}
