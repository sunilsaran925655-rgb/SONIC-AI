package com.example.assistant

import com.example.data.AppLanguage
import com.example.data.AutoReplyMode
import com.example.data.PersonalityMode
import com.example.data.SonicAiService

data class AutoReplyPreview(
    val sanitizedInput: String,
    val replyText: String,
    val redactedItems: List<String>,
    val blockedPrivateInfo: Boolean,
)

/**
 * Privacy-first auto-reply engine.
 * Strips OTPs, passwords, emails, phone numbers, card/account digits, and never injects owner AI memory.
 */
class AutoReplyEngine(
    private val aiService: SonicAiService,
) {
    private val otpRegex = Regex("\\b(?:otp|code|pin|verification|ओटीपी)\\D{0,10}(\\d{4,8})\\b", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")
    private val phoneRegex = Regex("(?:\\+?\\d{1,3}[\\s\\-]?)?(?:\\d[\\s\\-]?){8,12}\\d")
    private val passwordRegex = Regex("\\b(?:password|passcode|pwd|पासवर्ड)\\s*[:=]?\\s*\\S+", RegexOption.IGNORE_CASE)

    fun redactSensitiveText(raw: String): Pair<String, List<String>> {
        var result = raw
        val redacted = mutableListOf<String>()

        if (otpRegex.containsMatchIn(result)) {
            result = otpRegex.replace(result, "[OTP REDACTED]")
            redacted.add("OTP / Code")
        }
        if (passwordRegex.containsMatchIn(result)) {
            result = passwordRegex.replace(result, "[PASSWORD REDACTED]")
            redacted.add("Password")
        }
        if (emailRegex.containsMatchIn(result)) {
            result = emailRegex.replace(result, "[EMAIL REDACTED]")
            redacted.add("Email address")
        }
        if (phoneRegex.containsMatchIn(result)) {
            result = phoneRegex.replace(result, "[PHONE REDACTED]")
            redacted.add("Phone number")
        }

        return result to redacted
    }

    suspend fun generateProtectedReply(
        incomingMessage: String,
        mode: AutoReplyMode,
        privacyStrict: Boolean,
        language: AppLanguage,
        personality: PersonalityMode,
    ): Result<AutoReplyPreview> {
        val (sanitized, redactedItems) = if (privacyStrict) {
            redactSensitiveText(incomingMessage)
        } else {
            incomingMessage to emptyList()
        }

        return when (mode) {
            AutoReplyMode.OFF -> Result.success(
                AutoReplyPreview(
                    sanitizedInput = sanitized,
                    replyText = if (language == AppLanguage.HI) {
                        "ऑटो-रिप्लाई अभी बंद है।"
                    } else {
                        "Auto-reply is currently turned off."
                    },
                    redactedItems = redactedItems,
                    blockedPrivateInfo = redactedItems.isNotEmpty(),
                )
            )

            AutoReplyMode.BUSY -> {
                val reply = if (language == AppLanguage.HI) {
                    "नमस्ते! मैं अभी व्यस्त हूँ। मैं थोड़ी देर में खुद आपसे संपर्क करूँगा।"
                } else {
                    "Hi! I'm currently unavailable right now. I'll get back to you personally as soon as I'm free."
                }
                Result.success(
                    AutoReplyPreview(
                        sanitizedInput = sanitized,
                        replyText = reply,
                        redactedItems = redactedItems,
                        blockedPrivateInfo = redactedItems.isNotEmpty(),
                    )
                )
            }

            AutoReplyMode.SMART_SAFE -> {
                val aiReply = aiService.generatePrivacySafeAutoReply(
                    sanitizedIncoming = sanitized,
                    language = language,
                    personality = personality,
                    privacyStrict = privacyStrict,
                )
                aiReply.map { reply ->
                    val (cleanReply, replyRedactions) = if (privacyStrict) {
                        redactSensitiveText(reply)
                    } else {
                        reply to emptyList()
                    }
                    AutoReplyPreview(
                        sanitizedInput = sanitized,
                        replyText = cleanReply,
                        redactedItems = (redactedItems + replyRedactions).distinct(),
                        blockedPrivateInfo = redactedItems.isNotEmpty() || replyRedactions.isNotEmpty(),
                    )
                }
            }
        }
    }
}
