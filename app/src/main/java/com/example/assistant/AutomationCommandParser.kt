package com.example.assistant

import android.accessibilityservice.AccessibilityService
import android.provider.Settings

enum class PhoneActionSensitivity {
    SAFE_DIRECT,
    CONFIRM_REQUIRED,
    PIN_AND_CONFIRM,
}

sealed class PhoneAction(
    open val title: String,
    open val summary: String,
    open val sensitivity: PhoneActionSensitivity,
) {
    data class OpenWebsite(
        val url: String,
        override val title: String,
        override val summary: String,
    ) : PhoneAction(title, summary, PhoneActionSensitivity.SAFE_DIRECT)

    data class WebSearch(
        val query: String,
        override val title: String = "Search the Web",
        override val summary: String = "Search for \"$query\"",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.SAFE_DIRECT)

    data class OpenApp(
        val appLabel: String,
        val packageCandidates: List<String>,
        override val title: String = "Open $appLabel",
        override val summary: String = "Launch $appLabel on your device",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class OpenSettings(
        val settingsAction: String,
        val label: String,
        override val title: String = "Open $label",
        override val summary: String = "Navigate to Android $label",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class CopyToClipboard(
        val text: String,
        override val title: String = "Copy to Clipboard",
        override val summary: String = "Copy \"${text.take(60)}\" to clipboard",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.SAFE_DIRECT)

    data class DraftMessage(
        val recipientHint: String,
        val messageBody: String,
        val viaSms: Boolean,
        override val title: String = if (viaSms) "Draft SMS Message" else "Draft Message / Share",
        override val summary: String = if (recipientHint.isNotBlank()) {
            "Draft to $recipientHint: \"${messageBody.take(70)}\""
        } else {
            "Draft: \"${messageBody.take(80)}\""
        },
    ) : PhoneAction(title, summary, PhoneActionSensitivity.PIN_AND_CONFIRM)

    data class WhatsAppMessage(
        val recipientQuery: String,
        val messageBody: String,
        val resolvedPhone: String? = null,
        val resolvedName: String? = null,
        override val title: String = "Send WhatsApp Message",
        override val summary: String = "To ${resolvedName ?: recipientQuery}: \"${messageBody.take(90)}\"",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.PIN_AND_CONFIRM)

    data class WhatsAppCall(
        val recipientQuery: String,
        val resolvedPhone: String? = null,
        val resolvedName: String? = null,
        val voipUriString: String? = null,
        override val title: String = "WhatsApp Voice Call",
        override val summary: String = "Start WhatsApp call to ${resolvedName ?: recipientQuery}",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.PIN_AND_CONFIRM)

    data class PhoneCall(
        val recipientQuery: String,
        val resolvedPhone: String? = null,
        val resolvedName: String? = null,
        override val title: String = "Phone Call",
        override val summary: String = "Call ${resolvedName ?: recipientQuery}${resolvedPhone?.let { " ($it)" }.orEmpty()}",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.PIN_AND_CONFIRM)

    data class DialNumber(
        val phoneNumber: String,
        override val title: String = "Dial Number",
        override val summary: String = "Open dialer with $phoneNumber",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class EndCall(
        override val title: String = "End Active Call",
        override val summary: String = "Hang up the active phone call (requires Android 9+ & permission)",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.PIN_AND_CONFIRM)

    data class AutoType(
        val text: String,
        override val title: String = "Type into Active Field",
        override val summary: String = "Insert \"${text.take(70)}\" using consented Accessibility Service",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class PasteText(
        override val title: String = "Paste Clipboard Text",
        override val summary: String = "Paste clipboard into the focused non-password field",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class CopySelected(
        override val title: String = "Copy Focused Text",
        override val summary: String = "Copy text from the focused non-password field",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class SelectAll(
        override val title: String = "Select All Text",
        override val summary: String = "Select all text in the focused non-password field",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class DeleteText(
        val lastWordOnly: Boolean,
        override val title: String = if (lastWordOnly) "Delete Last Word" else "Clear Text Field",
        override val summary: String = if (lastWordOnly) {
            "Remove the last word from the focused field"
        } else {
            "Clear all text from the focused non-password field"
        },
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class ReplaceText(
        val findText: String,
        val replacementText: String,
        override val title: String = "Replace Text",
        override val summary: String = "Replace \"$findText\" with \"$replacementText\" in focused field",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class SystemNavigate(
        val globalAction: Int,
        val label: String,
        override val title: String = "Navigate: $label",
        override val summary: String = "Perform Android $label action via Accessibility Service",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.SAFE_DIRECT)

    data class CreateReminder(
        val message: String,
        val hour24: Int? = null,
        val minute: Int? = null,
        override val title: String = "Create Reminder",
        override val summary: String = if (hour24 != null && minute != null) {
            "Set reminder for %02d:%02d — \"$message\"".format(hour24, minute)
        } else {
            "Create reminder: \"$message\""
        },
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class CreateNote(
        val noteContent: String,
        override val title: String = "Save Note",
        override val summary: String = "Save \"${noteContent.take(70)}\" to owner notes/memory",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)

    data class ReadIncomingMessages(
        override val title: String = "Read Incoming Messages",
        override val summary: String = "Read recent opt-in WhatsApp/SMS notifications aloud",
    ) : PhoneAction(title, summary, PhoneActionSensitivity.CONFIRM_REQUIRED)
}

/**
 * Pure-Kotlin EN / HI / Hinglish phone automation command parser.
 * Zero Android Context dependency so it can be exhaustively unit-tested on JVM.
 */
object AutomationCommandParser {

    internal val knownSites = mapOf(
        "youtube" to "https://www.youtube.com",
        "यूट्यूब" to "https://www.youtube.com",
        "google" to "https://www.google.com",
        "गूगल" to "https://www.google.com",
        "github" to "https://github.com",
        "gmail" to "https://mail.google.com",
        "instagram" to "https://www.instagram.com",
        "x" to "https://x.com",
        "twitter" to "https://x.com",
        "reddit" to "https://www.reddit.com",
        "wikipedia" to "https://www.wikipedia.org",
        "netflix" to "https://www.netflix.com",
        "linkedin" to "https://www.linkedin.com",
        "whatsapp" to "https://web.whatsapp.com",
        "spotify" to "https://open.spotify.com",
    )

    internal val knownApps = mapOf(
        "youtube" to ("YouTube" to listOf("com.google.android.youtube")),
        "यूट्यूब" to ("YouTube" to listOf("com.google.android.youtube")),
        "chrome" to ("Chrome" to listOf("com.android.chrome")),
        "क्रोम" to ("Chrome" to listOf("com.android.chrome")),
        "whatsapp" to ("WhatsApp" to listOf("com.whatsapp", "com.whatsapp.w4b")),
        "व्हाट्सएप" to ("WhatsApp" to listOf("com.whatsapp", "com.whatsapp.w4b")),
        "gmail" to ("Gmail" to listOf("com.google.android.gm")),
        "maps" to ("Google Maps" to listOf("com.google.android.apps.maps")),
        "spotify" to ("Spotify" to listOf("com.spotify.music")),
        "instagram" to ("Instagram" to listOf("com.instagram.android")),
        "telegram" to ("Telegram" to listOf("org.telegram.messenger")),
        "calculator" to ("Calculator" to listOf("com.google.android.calculator", "com.android.calculator2")),
        "कैलकुलेटर" to ("Calculator" to listOf("com.google.android.calculator", "com.android.calculator2")),
        "camera" to ("Camera" to listOf("com.google.android.GoogleCamera", "com.android.camera", "com.android.camera2")),
        "कैमरा" to ("Camera" to listOf("com.google.android.GoogleCamera", "com.android.camera", "com.android.camera2")),
        "clock" to ("Clock" to listOf("com.google.android.deskclock", "com.android.deskclock")),
        "calendar" to ("Calendar" to listOf("com.google.android.calendar", "com.android.calendar")),
    )

    private val urlRegex = Regex(
        "(https?://\\S+|\\b[a-zA-Z0-9-]+\\.(?:com|org|net|io|in|ai|dev|co)(?:/\\S*)?)",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String): PhoneAction? {
        val text = rawText.trim()
        val lower = text.lowercase()
        if (text.length < 4) return null

        // 1. End active phone call
        if (lower in setOf("end call", "hang up", "cut the call", "disconnect call", "कॉल काटो", "फोन काटो", "कॉल बंद करो")) {
            return PhoneAction.EndCall()
        }

        // 2. Read incoming notifications
        if (lower.contains("read my messages") ||
            lower.contains("read incoming messages") ||
            lower.contains("read whatsapp messages") ||
            lower.contains("check incoming messages") ||
            lower.contains("मैसेज पढ़ो") ||
            lower.contains("व्हाट्सएप मैसेज पढ़ो")
        ) {
            return PhoneAction.ReadIncomingMessages()
        }

        // 3. WhatsApp voice call (EN + HI)
        val waCallPatterns = listOf(
            Regex("^(?:whatsapp\\s+(?:voice\\s+)?call|voice\\s+call\\s+on\\s+whatsapp)\\s+(?:to\\s+)?(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:call)\\s+(.+?)\\s+on\\s+whatsapp$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+को\\s+व्हाट्सएप\\s+कॉल\\s+(?:करो|लगाओ)$", RegexOption.IGNORE_CASE),
        )
        for (regex in waCallPatterns) {
            val target = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!target.isNullOrBlank()) {
                return PhoneAction.WhatsAppCall(recipientQuery = target)
            }
        }

        // 4. WhatsApp message compose/send (EN + HI)
        val waMsgPatterns = listOf(
            Regex("^(?:send\\s+)?(?:a\\s+)?whatsapp\\s+(?:message\\s+)?(?:to\\s+)?([^:]+?)\\s+(?:saying|message|text|:)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^message\\s+([^:]+?)\\s+on\\s+whatsapp\\s+(?:saying|:)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+को\\s+व्हाट्सएप\\s+(?:करो|भेजो|मैसेज करो)\\s+(?:कि\\s+)?(.+)$", RegexOption.IGNORE_CASE),
        )
        for (regex in waMsgPatterns) {
            val match = regex.find(text) ?: continue
            val target = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val body = match.groupValues.getOrNull(2)?.trim().orEmpty()
            if (target.isNotBlank() && body.isNotBlank()) {
                return PhoneAction.WhatsAppMessage(recipientQuery = target, messageBody = body)
            }
        }

        // 5. Dial number / Phone call (EN + HI)
        val dialRegex = Regex("^(?:dial)\\s+([+\\d\\s-]{5,20})$", RegexOption.IGNORE_CASE)
        dialRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { num ->
            return PhoneAction.DialNumber(phoneNumber = num.replace(" ", ""))
        }
        val dialHiRegex = Regex("^([+\\d\\s-]{5,20})\\s+डायल\\s+(?:करो|करें)$", RegexOption.IGNORE_CASE)
        dialHiRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { num ->
            return PhoneAction.DialNumber(phoneNumber = num.replace(" ", ""))
        }

        val callPatterns = listOf(
            Regex("^(?:call|phone)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+को\\s+(?:कॉल|फोन)\\s+(?:करो|लगाओ)$", RegexOption.IGNORE_CASE),
        )
        for (regex in callPatterns) {
            val target = regex.find(text)?.groupValues?.getOrNull(1)?.trim() ?: continue
            if (target.equals("me", ignoreCase = true) || target.contains("whatsapp", ignoreCase = true)) continue
            val digitsOnly = target.filter { it.isDigit() || it == '+' }
            if (digitsOnly.length >= 7 && target.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
                return PhoneAction.PhoneCall(recipientQuery = digitsOnly, resolvedPhone = digitsOnly)
            }
            return PhoneAction.PhoneCall(recipientQuery = target)
        }

        // 6. Accessibility text typing & editing
        if (lower in setOf("paste", "paste text", "पेस्ट करो", "पेस्ट करें")) {
            return PhoneAction.PasteText()
        }
        if (lower in setOf("copy selected", "copy field", "कॉपी सिलेक्टेड")) {
            return PhoneAction.CopySelected()
        }
        if (lower in setOf("select all", "select all text", "सब सेलेक्ट करो")) {
            return PhoneAction.SelectAll()
        }
        if (lower in setOf("delete last word", "remove last word", "आखिरी शब्द हटाओ")) {
            return PhoneAction.DeleteText(lastWordOnly = true)
        }
        if (lower in setOf("delete text", "clear text", "clear field", "टेक्स्ट हटाओ", "सब हटाओ")) {
            return PhoneAction.DeleteText(lastWordOnly = false)
        }
        val replaceRegex = Regex("^replace\\s+(.+?)\\s+with\\s+(.+)$", RegexOption.IGNORE_CASE)
        replaceRegex.find(text)?.let { m ->
            val from = m.groupValues[1].trim()
            val to = m.groupValues[2].trim()
            if (from.isNotEmpty()) {
                return PhoneAction.ReplaceText(findText = from, replacementText = to)
            }
        }
        val replaceHiRegex = Regex("^(.+?)\\s+को\\s+(.+?)\\s+से\\s+बदलो$", RegexOption.IGNORE_CASE)
        replaceHiRegex.find(text)?.let { m ->
            val from = m.groupValues[1].trim()
            val to = m.groupValues[2].trim()
            if (from.isNotEmpty()) {
                return PhoneAction.ReplaceText(findText = from, replacementText = to)
            }
        }
        val typePrefixes = listOf("type ", "fill ", "write in box ", "टाइप करो ", "लिखो ")
        for (prefix in typePrefixes) {
            if (lower.startsWith(prefix)) {
                val payload = text.substring(prefix.length).trim().trim('"', '\'')
                if (payload.isNotEmpty()) {
                    return PhoneAction.AutoType(text = payload)
                }
            }
        }

        // 7. System navigation via Accessibility
        when (lower) {
            "go back", "navigate back", "पीछे जाओ", "वापस जाओ" ->
                return PhoneAction.SystemNavigate(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
            "go home", "home screen", "होम पर जाओ", "होम स्क्रीन" ->
                return PhoneAction.SystemNavigate(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
            "open recents", "recent apps", "रीसेंट ऐप्स" ->
                return PhoneAction.SystemNavigate(AccessibilityService.GLOBAL_ACTION_RECENTS, "Recents")
            "open notifications", "show notifications", "नोटिफिकेशन दिखाओ" ->
                return PhoneAction.SystemNavigate(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "Notifications")
        }

        // 8. Notes (saved into AI Memory)
        val notePatterns = listOf(
            Regex("^(?:create|take|add|save)\\s+(?:a\\s+)?note\\s*(?::|that)?\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^नोट\\s+(?:बनाओ|लिखो|सेव करो)\\s+(?:कि\\s+)?(.+)$", RegexOption.IGNORE_CASE),
        )
        for (regex in notePatterns) {
            val content = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!content.isNullOrBlank()) {
                return PhoneAction.CreateNote(noteContent = content)
            }
        }

        // 9. Reminders (AlarmClock / Calendar official intents)
        val reminderPatterns = listOf(
            Regex("^(?:remind me to|set(?:\\s+a)?\\s+reminder(?:\\s+to|\\s+for)?)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^रिमाइंडर\\s+(?:लगाओ|सेट करो)\\s+(.+)$", RegexOption.IGNORE_CASE),
        )
        for (regex in reminderPatterns) {
            val body = regex.find(text)?.groupValues?.getOrNull(1)?.trim() ?: continue
            val (hour, minute) = extractTime24h(body)
            return PhoneAction.CreateReminder(message = body, hour24 = hour, minute = minute)
        }

        // 10. Copy to clipboard
        val copyPrefixes = listOf("copy ", "कॉपी करो ", "कॉपी कर दो ")
        for (prefix in copyPrefixes) {
            if (lower.startsWith(prefix)) {
                val payload = text.substring(prefix.length).trim().trim('"', '\'')
                if (payload.isNotEmpty()) {
                    return PhoneAction.CopyToClipboard(text = payload)
                }
            }
        }

        // 11. Web search
        val searchPatterns = listOf(
            Regex("^(?:search(?:\\s+(?:google|chrome|web|the internet|for))?|google)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(?:गूगल पर|क्रोम में|इंटरनेट पर|वेब पर)\\s+(.+?)\\s*(?:खोजो|सर्च करो|ढूंढो)$", RegexOption.IGNORE_CASE),
        )
        for (regex in searchPatterns) {
            val query = regex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!query.isNullOrBlank()) {
                return PhoneAction.WebSearch(query = query)
            }
        }

        // 12. Draft SMS / Message
        val smsRegex = Regex(
            "^(?:draft|write|send)\\s+(?:an?\\s+)?(?:sms|text|message)\\s+(?:to\\s+([^:]+?)\\s*(?:saying|:)\\s*)?(.+)$",
            RegexOption.IGNORE_CASE,
        )
        smsRegex.find(text)?.let { m ->
            val recipient = m.groupValues.getOrNull(1)?.trim().orEmpty()
            val body = m.groupValues.getOrNull(2)?.trim().orEmpty()
            if (body.length >= 2) {
                val viaSms = lower.contains("sms") || lower.contains("text") || recipient.any { it.isDigit() }
                return PhoneAction.DraftMessage(
                    recipientHint = recipient,
                    messageBody = body,
                    viaSms = viaSms,
                )
            }
        }

        // 13. Android Settings navigation
        if (lower.contains("settings") || lower.contains("सेटिंग्स") || lower.contains("सेटिंग")) {
            return when {
                lower.contains("accessibility") || lower.contains("एक्सेसिबिलिटी") ->
                    PhoneAction.OpenSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Accessibility Settings")
                lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाईफाई") ->
                    PhoneAction.OpenSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
                lower.contains("bluetooth") || lower.contains("ब्लूटूथ") ->
                    PhoneAction.OpenSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
                lower.contains("battery") || lower.contains("बैटरी") ->
                    PhoneAction.OpenSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, "Battery Optimization")
                lower.contains("display") || lower.contains("brightness") || lower.contains("डिस्प्ले") ->
                    PhoneAction.OpenSettings(Settings.ACTION_DISPLAY_SETTINGS, "Display Settings")
                lower.contains("sound") || lower.contains("volume") || lower.contains("साउंड") ->
                    PhoneAction.OpenSettings(Settings.ACTION_SOUND_SETTINGS, "Sound Settings")
                lower.contains("notification") || lower.contains("नोटिफिकेशन") ->
                    PhoneAction.OpenSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS, "Notification Settings")
                lower.startsWith("open ") || lower.endsWith("खोलो") || lower.endsWith("खोलें") ->
                    PhoneAction.OpenSettings(Settings.ACTION_SETTINGS, "Android Settings")
                else -> null
            }
        }

        // 14. Open explicit URL, known site, or known app
        val isOpenCommand = lower.startsWith("open ") ||
            lower.startsWith("launch ") ||
            lower.startsWith("go to ") ||
            lower.endsWith("खोलो") ||
            lower.endsWith("खोलें")

        if (isOpenCommand) {
            val urlMatch = urlRegex.find(text)?.value
            if (urlMatch != null) {
                val normalized = if (urlMatch.startsWith("http://", ignoreCase = true) ||
                    urlMatch.startsWith("https://", ignoreCase = true)
                ) urlMatch else "https://$urlMatch"
                return PhoneAction.OpenWebsite(
                    url = normalized,
                    title = "Open Website",
                    summary = "Open $normalized in browser",
                )
            }

            val stripped = lower
                .removePrefix("open ")
                .removePrefix("launch ")
                .removePrefix("go to ")
                .removeSuffix(" खोलो")
                .removeSuffix(" खोलें")
                .trim()

            knownApps[stripped]?.let { (label, pkgs) ->
                return PhoneAction.OpenApp(appLabel = label, packageCandidates = pkgs)
            }

            knownSites[stripped]?.let { siteUrl ->
                return PhoneAction.OpenWebsite(
                    url = siteUrl,
                    title = "Open ${stripped.replaceFirstChar { it.uppercase() }}",
                    summary = "Open $siteUrl in browser",
                )
            }
        }

        return null
    }

    internal fun extractTime24h(text: String): Pair<Int?, Int?> {
        val enTime = Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b", RegexOption.IGNORE_CASE).find(text)
        if (enTime != null) {
            var h = enTime.groupValues[1].toIntOrNull() ?: return null to null
            val m = enTime.groupValues[2].toIntOrNull() ?: 0
            val ampm = enTime.groupValues[3].lowercase()
            if (ampm == "pm" && h < 12) h += 12
            if (ampm == "am" && h == 12) h = 0
            return h.coerceIn(0, 23) to m.coerceIn(0, 59)
        }
        val hiTime = Regex("(\\d{1,2})\\s*बजे").find(text)
        if (hiTime != null) {
            val h = hiTime.groupValues[1].toIntOrNull() ?: return null to null
            return h.coerceIn(0, 23) to 0
        }
        return null to null
    }
}
