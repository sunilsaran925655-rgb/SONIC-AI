package com.example.security

enum class CommandSensitivity {
    PUBLIC,
    PRIVATE,
    SENSITIVE,
}

data class CommandClassification(
    val sensitivity: CommandSensitivity,
    val reason: String,
    val isRememberRequest: Boolean = false,
    val extractedMemoryText: String? = null,
)

/**
 * Classifies English, Hindi, and Hinglish commands to protect private memory and sensitive settings
 * from unrecognized speakers and trigger PIN confirmation when needed.
 */
object CommandGuard {

    private val sensitiveKeywords = listOf(
        "delete all", "clear history", "wipe", "reset pin", "change pin",
        "remove pin", "disable security", "turn off lock", "disable speaker",
        "reset voiceprint", "forget everything", "clear memory", "delete memory",
        "auto reply off", "disable auto reply", "reveal pin", "tell me the pin",
        "what is the pin", "what's the pin", "show pin",
        "सब हटा", "हिस्ट्री साफ", "मेमोरी साफ", "पिन बदल", "पिन बताओ",
        "सिक्योरिटी बंद", "लॉक बंद", "वॉइसप्रिंट रीसेट",
    )

    private val privateKeywords = listOf(
        "my memory", "what do you remember", "remember about me", "my notes",
        "my history", "my chats", "my profile", "my email", "my schedule",
        "my password", "my pin", "my settings", "my goals", "private",
        "last conversation", "previous chat",
        "मेरी मेमोरी", "मेरा इतिहास", "मेरे बारे में", "याद है", "मेरी सेटिंग",
        "मेरा नाम", "मेरा ईमेल", "पिछली चैट", "मेरा प्लान", "मेरा नोट",
    )

    private val rememberPrefixes = listOf(
        "remember that ",
        "remember ",
        "save to memory ",
        "note that ",
        "याद रखना कि ",
        "याद रखना ",
        "याद रखो कि ",
        "याद रखो ",
        "सेव करो कि ",
    )

    fun isPinRevealAttempt(rawText: String): Boolean {
        val lower = rawText.trim().lowercase()
        return lower.contains("what is the pin") ||
            lower.contains("what's the pin") ||
            lower.contains("tell me the pin") ||
            lower.contains("tell me my pin") ||
            lower.contains("reveal pin") ||
            lower.contains("show pin") ||
            lower.contains("पिन बताओ") ||
            lower.contains("मेरा पिन क्या")
    }

    fun classify(rawText: String): CommandClassification {
        val text = rawText.trim()
        val lower = text.lowercase()

        for (prefix in rememberPrefixes) {
            if (lower.startsWith(prefix)) {
                val extracted = text.substring(prefix.length).trim()
                if (extracted.length >= 3) {
                    return CommandClassification(
                        sensitivity = CommandSensitivity.PRIVATE,
                        reason = "Saves personal information into AI Memory.",
                        isRememberRequest = true,
                        extractedMemoryText = extracted.take(480),
                    )
                }
            }
        }

        if (sensitiveKeywords.any { lower.contains(it) }) {
            return CommandClassification(
                sensitivity = CommandSensitivity.SENSITIVE,
                reason = "Sensitive account or security command.",
            )
        }

        if (privateKeywords.any { lower.contains(it) }) {
            return CommandClassification(
                sensitivity = CommandSensitivity.PRIVATE,
                reason = "Accesses owner's private memory, history, or profile.",
            )
        }

        return CommandClassification(
            sensitivity = CommandSensitivity.PUBLIC,
            reason = "General knowledge or assistant query.",
        )
    }
}
