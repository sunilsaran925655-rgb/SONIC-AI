package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(
    val code: String,
    val shortLabel: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocale: String,
) {
    AUTO("AUTO", "AUTO", "Auto (EN / हिं)", "English + हिंदी", "en-IN"),
    EN("EN", "EN", "English", "English", "en-US"),
    HI("HI", "हिं", "Hindi", "हिंदी", "hi-IN");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw || it.code == raw } ?: AUTO
    }
}

enum class ResponseStyle(
    val label: String,
    val labelHi: String,
    val description: String,
) {
    CONCISE("Concise", "संक्षिप्त", "Fast, crisp, direct answers"),
    BALANCED("Balanced", "संतुलित", "Smart depth with clear structure"),
    CREATIVE("Creative", "रचनात्मक", "Expressive, vivid, imaginative replies");

    companion object {
        fun fromCode(raw: String?): ResponseStyle =
            entries.firstOrNull { it.name == raw } ?: BALANCED
    }
}

enum class PersonalityMode(
    val label: String,
    val labelHi: String,
    val shortTag: String,
    val description: String,
    val descriptionHi: String,
) {
    FRIENDLY(
        "Friendly",
        "दोस्ताना",
        "Warm",
        "Kind, encouraging & approachable",
        "सहायक और मिलनसार अंदाज़",
    ),
    FUNNY(
        "Funny",
        "मज़ाकिया",
        "Witty",
        "Playful jokes, puns & clever humor",
        "हल्का-फुल्का हास्य और चुटकुले",
    ),
    PROFESSIONAL(
        "Professional",
        "प्रोफेशनल",
        "Sharp",
        "Executive, structured & precise",
        "स्पष्ट, सटीक और पेशेवर उत्तर",
    ),
    SAVAGE(
        "Full Savage",
        "फुल सैवेज",
        "Bold",
        "Witty, fearless roasts & tough love",
        "बेबाक, तेज़ और मज़ेदार अंदाज़",
    ),
    SAD(
        "Comfort",
        "सहानुभूति",
        "Warm",
        "Gentle, empathetic & comforting support",
        "सुकून देने वाला और समझदार साथ",
    ),
    SERIOUS(
        "Serious",
        "गंभीर",
        "Calm",
        "Calm, grounded & clear in critical moments",
        "शांत, संतुलित और सटीक मार्गदर्शन",
    );

    companion object {
        fun fromCode(raw: String?): PersonalityMode =
            entries.firstOrNull { it.name == raw } ?: FRIENDLY
    }
}

enum class AiProviderId(
    val displayName: String,
    val displayNameHi: String,
    val shortLabel: String,
    val subtitle: String,
    val subtitleHi: String,
    val isPaid: Boolean = false,
) {
    GEMINI(
        displayName = "Google Gemini",
        displayNameHi = "Google Gemini",
        shortLabel = "Gemini",
        subtitle = "Keyless Firebase AI Logic (Built-in free)",
        subtitleHi = "इनबिल्ट Firebase AI Logic (बिना API कुंजी)",
        isPaid = false,
    ),
    GROQ(
        displayName = "Groq Cloud",
        displayNameHi = "Groq क्लाउड",
        shortLabel = "Groq",
        subtitle = "Official fast free-tier API (optional key)",
        subtitleHi = "तेज़ फ्री-टियर आधिकारिक API (वैकल्पिक कुंजी)",
        isPaid = false,
    ),
    COMPATIBLE(
        displayName = "OpenRouter / Compatible",
        displayNameHi = "OpenRouter / कम्पैटिबल",
        shortLabel = "Compat",
        subtitle = "OpenRouter :free or HTTPS OpenAI-compatible API",
        subtitleHi = "OpenRouter :free या HTTPS OpenAI-कम्पैटिबल API",
        isPaid = false,
    ),
    OPENAI(
        displayName = "OpenAI (ChatGPT API)",
        displayNameHi = "OpenAI (ChatGPT API)",
        shortLabel = "OpenAI",
        subtitle = "Official paid GPT REST API — requires owner approval",
        subtitleHi = "पेड GPT REST API — केवल मालिक की अनुमति पर",
        isPaid = true,
    );

    companion object {
        fun fromCode(raw: String?): AiProviderId =
            entries.firstOrNull { it.name == raw } ?: GEMINI
    }
}

enum class AutoReplyMode(
    val label: String,
    val labelHi: String,
    val description: String,
) {
    OFF("Off", "बंद", "Manual replies only"),
    BUSY("Busy Template", "व्यस्त संदेश", "Safe pre-written reply without AI"),
    SMART_SAFE("AI Safe Draft", "AI सुरक्षित", "Privacy-scrubbed AI reply with zero memory leaks");

    companion object {
        fun fromCode(raw: String?): AutoReplyMode =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

enum class MemoryCategory(
    val label: String,
    val labelHi: String,
) {
    FACT("Fact", "तथ्य"),
    PREFERENCE("Preference", "पसंद"),
    GOAL("Goal", "लक्ष्य"),
    NOTE("Note", "नोट");

    companion object {
        fun fromCode(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: FACT
    }
}

enum class SecurityEventType(val label: String) {
    SPEAKER_VERIFIED("Voice Verified"),
    SPEAKER_REJECTED("Voice Rejected"),
    PIN_VERIFIED("PIN Confirmed"),
    PIN_FAILED("PIN Failed"),
    COMMAND_BLOCKED("Command Blocked"),
    AUTO_REPLY_FILTERED("Privacy Redacted"),
    WAKE_TRIGGERED("Wake Triggered"),
    PHONE_ACTION_EXECUTED("Phone Action"),
    PHONE_ACTION_BLOCKED("Action Blocked"),
    AI_FALLBACK_USED("AI Fallback");

    companion object {
        fun fromCode(raw: String?): SecurityEventType =
            entries.firstOrNull { it.name == raw } ?: COMMAND_BLOCKED
    }
}

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorer",
    val email: String = "",
    val photoUrl: String = "",
    val preferredLanguage: String = AppLanguage.AUTO.name,
    val responseStyle: String = ResponseStyle.BALANCED.name,
    val personalityMode: String = PersonalityMode.FRIENDLY.name,
    val autoSpeak: Boolean = false,
    val continuousVoiceMode: Boolean = false,
    val speechRate: Double = 1.0,
    val orbPulseEnabled: Boolean = true,
    val speakerLockEnabled: Boolean = false,
    val guestPublicAllowed: Boolean = true,
    val voiceEnrolled: Boolean = false,
    val voiceSampleCount: Long = 0L,
    val voiceThreshold: Double = 0.72,
    val pinEnabled: Boolean = false,
    val autoReplyMode: String = AutoReplyMode.OFF.name,
    val autoReplyPrivacyStrict: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val wakePhrase: String = "Hello SONIC",
    val antiSpoofEnabled: Boolean = true,
    val adultProfanityEnabled: Boolean = false,
    val preferredAiProvider: String = AiProviderId.GEMINI.name,
    val autoFallbackEnabled: Boolean = true,
    val compareModeEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val languageEnum: AppLanguage
        get() = AppLanguage.fromCode(preferredLanguage)

    val styleEnum: ResponseStyle
        get() = ResponseStyle.fromCode(responseStyle)

    val personalityEnum: PersonalityMode
        get() = PersonalityMode.fromCode(personalityMode)

    val autoReplyEnum: AutoReplyMode
        get() = AutoReplyMode.fromCode(autoReplyMode)

    val aiProviderEnum: AiProviderId
        get() = AiProviderId.fromCode(preferredAiProvider)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val preview: String = "",
    val language: String = AppLanguage.AUTO.name,
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val languageEnum: AppLanguage
        get() = AppLanguage.fromCode(language)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val text: String = "",
    val language: String = AppLanguage.AUTO.name,
    val voiceInput: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val fromUser: Boolean
        get() = role == "user"

    val languageEnum: AppLanguage
        get() = AppLanguage.fromCode(language)
}

@Keep
@IgnoreExtraProperties
data class AiMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val content: String = "",
    val category: String = MemoryCategory.FACT.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: MemoryCategory
        get() = MemoryCategory.fromCode(category)
}

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = SecurityEventType.COMMAND_BLOCKED.name,
    val summary: String = "",
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val typeEnum: SecurityEventType
        get() = SecurityEventType.fromCode(eventType)
}
