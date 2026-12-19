package com.example.ai

import com.example.data.PersonalityMode
import kotlin.math.abs

enum class DetectedTone(
    val labelEn: String,
    val labelHi: String,
) {
    EMERGENCY("Urgent / Emergency", "आपातकालीन / ज़रूरी"),
    INSULT_DEFENSE("Disrespect / Roast", "अपमान / जवाब"),
    SAD("Sad / Low mood", "उदासी / भावुक"),
    FRUSTRATED("Frustrated / Tense", "तनाव / नाराज़गी"),
    LAUGHTER_PLAYFUL("Laughter / Playful", "हँसी / मज़ाक"),
    SERIOUS_WORK("Serious / Professional", "गंभीर / कार्य"),
    CASUAL("Casual chat", "सामान्य बातचीत"),
    UNCLEAR("Unclear cues", "अस्पष्ट स्थिति"),
}

/**
 * Real acoustic energy & pacing metrics captured ONLY during an explicitly user-initiated
 * SpeechRecognizer turn (never recorded in background or persisted to disk).
 */
data class VoiceTurnMetrics(
    val durationMs: Long,
    val avgRms: Float,
    val peakRms: Float,
    val wordCount: Int,
) {
    val wordsPerSecond: Float
        get() = if (durationMs > 250L) wordCount / (durationMs / 1000f) else 0f

    val isHighEnergy: Boolean
        get() = peakRms >= 0.72f || wordsPerSecond >= 3.2f

    val isSoftSlow: Boolean
        get() = avgRms in 0.05f..0.34f && wordsPerSecond in 0.1f..1.5f
}

/**
 * Transparent estimate of the current conversation's situation and optimal personality mode.
 * Always framed as an estimate (never a confirmed fact about the user's emotions).
 */
data class SituationAssessment(
    val recommendedMode: PersonalityMode,
    val tone: DetectedTone,
    val confidence: Float,
    val evidenceEn: String,
    val evidenceHi: String,
    val shouldAskOwner: Boolean,
    val usedVoiceCues: Boolean,
    val defenseTriggered: Boolean,
    val emergencyCalmMode: Boolean,
    val detectedScriptHint: String = "EN",
)

/**
 * Pure-Kotlin, zero-Android-dependency situation awareness & automatic personality engine.
 * Supports English, Hindi (Devanagari), and Hinglish (Latin script).
 */
object SituationAwarenessEngine {

    private val emergencyKeywords = listOf(
        "emergency", "accident", "hospital", "ambulance", "fire", "bleeding", "help me now",
        "panic", "heart attack", "sos", "danger", "police", "urgent help", "cant breathe", "can't breathe",
        "call ambulance", "hurt badly", "died", "passed away", "crisis",
        "इमरजेंसी", "एक्सीडेंट", "अस्पताल", "एम्बुलेंस", "आग", "खून", "तुरंत मदद", "बचाओ", "पुलिस", "खतरा",
        "aag lag", "accident ho", "turant madad", "bachao", "hospital le",
    )

    private val insultDefenseKeywords = listOf(
        "you are stupid", "you're stupid", "idiot", "loser", "useless", "worthless", "dumb",
        "shut up", "trash", "clown", "fool", "hate you", "pathetic", "roast him", "roast her",
        "roast them", "insulted me", "making fun of me", "disrespected me", "badmouth",
        "savage reply", "comeback for", "be savage",
        "बेवकूफ", "नालायक", "बकवास", "मूर्ख", "गधा", "औकात", "मुंह बंद", "बदतमीज़", "बेइज्जती", "रोस्ट",
        "bewakoof", "nalayak", "bakwas", "gadh", "aukaat", "beizzati", "roast kar", "kamina",
    )

    private val sadKeywords = listOf(
        "sad", "depressed", "crying", "cry", "heartbroken", "broken", "lonely", "alone",
        "miss him", "miss her", "miss them", "tired of life", "feeling low", "feeling down",
        "hurt", "empty", "hopeless", "stressed out", "exhausted", "overwhelmed", "anxious",
        "sorry for myself", "failed", "disappointed", "grief", "upset", "😔", "😢", "😭", "💔",
        "दुखी", "उदास", "रो रहा", "रो रही", "अकेला", "अकेली", "टूट गया", "मन खराब", "थक गया",
        "परेशान हूँ", "दर्द", "निराश", "बहुत बुरा",
        "dukhi", "udaas", "akela", "ro raha", "ro rahi", "mann kharab", "toot gaya", "thak gaya", "dil toot",
    )

    private val frustratedKeywords = listOf(
        "frustrated", "angry", "furious", "annoyed", "annoying", "fed up", "sick of",
        "not working", "wtf", "ugh", "hate this", "so bad", "terrible", "ruined", "screwed",
        "stupid bug", "irritated", "pissed", "😠", "😡", "😤", "🤬",
        "गुस्सा", "चिढ़", "दिमाग खराब", "तंग आ गया", "काम नहीं कर रहा", "झल्ला", "बेकार",
        "gussa", "dimag kharab", "tang aa", "chidh", "kaam nahi kar",
    )

    private val playfulKeywords = listOf(
        "haha", "hahaha", "lmao", "lol", "rofl", "hehe", "funny", "joke", "jokes", "meme",
        "kidding", "just joking", "banter", "prank", "fun", "cheer me up", "tell a joke",
        "laugh", "hilarious", "😂", "🤣", "😆", "😜", "😄",
        "मज़ाक", "मजाक", "हंसी", "हँसी", "चुटकुला", "फनी", "कॉमेडी", "हंसाओ", "मस्ती",
        "mazaak", "majak", "hansi", "chutkula", "masti", "hasao",
    )

    private val professionalKeywords = listOf(
        "meeting", "interview", "resume", "cv", "email", "proposal", "contract", "budget",
        "invoice", "tax", "salary", "deadline", "project", "client", "business", "legal",
        "law", "report", "presentation", "schedule", "strategy", "code", "architecture",
        "exam", "study", "plan", "career", "finance", "investment", "medical", "doctor",
        "official", "formal", "summary", "analysis",
        "मीटिंग", "इंटरव्यू", "रिज्यूमे", "ईमेल", "बजट", "टैक्स", "ऑफिस", "प्रोजेक्ट", "रिपोर्ट",
        "योजना", "परीक्षा", "कानूनी", "डॉक्टर", "व्यवसाय", "नौकरी", "औपचारिक",
        "naukri", "exam ki", "pariksha", "paisa", "office", "meeting hai",
    )

    private val hingesHinglishWords = listOf(
        "hai", "nahi", "kya", "kaise", "bhai", "yaar", "acha", "accha", "theek", "thik",
        "mujhe", "mera", "meri", "tum", "aap", "bahut", "thoda", "abhi", "karo", "batao",
    )

    fun detectScriptHint(text: String): String {
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        if (hasDevanagari) return "HI"
        val lower = text.lowercase()
        val tokens = lower.split(Regex("[^a-zA-Z]+")).filter { it.isNotBlank() }
        val hinglishHits = tokens.count { it in hingesHinglishWords }
        return if (hinglishHits >= 2) "HINGLISH" else "EN"
    }

    private fun countHits(text: String, keywords: List<String>): Int {
        var hits = 0
        for (kw in keywords) {
            if (kw.any { it in '\u0900'..'\u097F' } || kw.contains(' ') || kw.any { !it.isLetterOrDigit() }) {
                if (text.contains(kw)) hits++
            } else {
                val regex = Regex("\\b${Regex.escape(kw)}\\b")
                if (regex.containsMatchIn(text)) hits++
            }
        }
        return hits
    }

    fun analyze(
        currentMessage: String,
        recentUserMessages: List<String> = emptyList(),
        voiceMetrics: VoiceTurnMetrics? = null,
        ownerModeWeights: Map<PersonalityMode, Int> = emptyMap(),
        speakerIsUnverified: Boolean = false,
        useContext: Boolean = true,
    ): SituationAssessment {
        val clean = currentMessage.trim()
        val lower = clean.lowercase()
        val scriptHint = detectScriptHint(clean)

        val contextText = if (useContext && recentUserMessages.isNotEmpty()) {
            recentUserMessages.takeLast(5).joinToString(" ").lowercase()
        } else {
            ""
        }

        // Current message carries full weight (1.0); recent surrounding context carries gentle weight (0.45)
        fun score(keywords: List<String>): Float {
            val current = countHits(lower, keywords).toFloat()
            val ctx = if (contextText.isNotBlank()) countHits(contextText, keywords) * 0.45f else 0f
            return current + ctx
        }

        var emergencyScore = score(emergencyKeywords)
        var insultScore = score(insultDefenseKeywords)
        var sadScore = score(sadKeywords)
        var frustratedScore = score(frustratedKeywords)
        var playfulScore = score(playfulKeywords)
        var professionalScore = score(professionalKeywords)

        val exclamations = clean.count { it == '!' }
        val isAllCapsShout = clean.length >= 8 && clean.any { it.isLetter() } &&
            clean.filter { it.isLetter() }.all { it.isUpperCase() }

        if (exclamations >= 2 || isAllCapsShout) {
            if (emergencyScore > 0f) emergencyScore += 0.8f
            if (frustratedScore > 0f) frustratedScore += 0.6f
            if (playfulScore > 0f) playfulScore += 0.4f
        }

        // Incorporate ONLY explicit active-mic acoustic energy / speaking pace metrics
        var usedVoiceCues = false
        if (voiceMetrics != null && voiceMetrics.durationMs >= 400L) {
            usedVoiceCues = true
            if (voiceMetrics.isHighEnergy) {
                if (emergencyScore > 0f) emergencyScore += 0.6f
                if (frustratedScore > 0f) frustratedScore += 0.5f
                if (playfulScore > 0f) playfulScore += 0.35f
            } else if (voiceMetrics.isSoftSlow) {
                if (sadScore > 0f) sadScore += 0.6f
            }
        }

        // If an unverified speaker is insulting/hostile, raise defense priority slightly
        if (speakerIsUnverified && insultScore > 0f) {
            insultScore += 0.75f
        }

        // Apply subtle learned owner bias ONLY for non-emergency, non-sad moods
        fun bias(mode: PersonalityMode): Float =
            (ownerModeWeights[mode] ?: 0).coerceIn(-5, 10) * 0.08f

        // Safety first: Emergency ALWAYS overrides humor, savage wit, and learned bias
        if (emergencyScore >= 1.0f) {
            val conf = (0.72f + (emergencyScore - 1f) * 0.1f).coerceIn(0.72f, 0.96f)
            return SituationAssessment(
                recommendedMode = PersonalityMode.SERIOUS,
                tone = DetectedTone.EMERGENCY,
                confidence = conf,
                evidenceEn = "Urgent or emergency cues detected — switching to calm, grounded guidance.",
                evidenceHi = "आपातकालीन संकेत मिले — शांत और स्पष्ट मार्गदर्शन मोड चालू।",
                shouldAskOwner = false,
                usedVoiceCues = usedVoiceCues,
                defenseTriggered = false,
                emergencyCalmMode = true,
                detectedScriptHint = scriptHint,
            )
        }

        // Owner defense / Savage comeback
        if (insultScore >= 1.0f) {
            val conf = (0.68f + (insultScore - 1f) * 0.1f).coerceIn(0.68f, 0.94f)
            return SituationAssessment(
                recommendedMode = PersonalityMode.SAVAGE,
                tone = DetectedTone.INSULT_DEFENSE,
                confidence = conf,
                evidenceEn = if (speakerIsUnverified) {
                    "Disrespectful tone from unverified speaker — activating witty owner defense."
                } else {
                    "Roast or insult cues detected — switching to sharp Savage comeback mode."
                },
                evidenceHi = "अपमान या रोस्ट संकेत मिले — तेज़ और समझदार सैवेज जवाब मोड।",
                shouldAskOwner = false,
                usedVoiceCues = usedVoiceCues,
                defenseTriggered = true,
                emergencyCalmMode = false,
                detectedScriptHint = scriptHint,
            )
        }

        // Emotional intelligence: Sadness takes precedence over jokes unless strongly conflicting
        val isMixedSadPlayful = sadScore >= 1.0f && playfulScore >= 1.0f
        if (isMixedSadPlayful) {
            return SituationAssessment(
                recommendedMode = PersonalityMode.FRIENDLY,
                tone = DetectedTone.UNCLEAR,
                confidence = 0.42f,
                evidenceEn = "Mixed sad and playful cues — asking before assuming how you feel.",
                evidenceHi = "मिश्रित संकेत (उदासी और मज़ाक) — अंदाज़ा लगाने के बजाय आपसे पूछूँगा।",
                shouldAskOwner = true,
                usedVoiceCues = usedVoiceCues,
                defenseTriggered = false,
                emergencyCalmMode = false,
                detectedScriptHint = scriptHint,
            )
        }

        val candidates = listOf(
            Triple(DetectedTone.SAD, PersonalityMode.SAD, sadScore),
            Triple(DetectedTone.FRUSTRATED, PersonalityMode.SERIOUS, frustratedScore),
            Triple(
                DetectedTone.LAUGHTER_PLAYFUL,
                if ((ownerModeWeights[PersonalityMode.SAVAGE] ?: 0) >= (ownerModeWeights[PersonalityMode.FUNNY] ?: 0) + 3) {
                    PersonalityMode.SAVAGE
                } else {
                    PersonalityMode.FUNNY
                },
                playfulScore + bias(PersonalityMode.FUNNY).coerceAtLeast(0f),
            ),
            Triple(
                DetectedTone.SERIOUS_WORK,
                PersonalityMode.PROFESSIONAL,
                professionalScore + bias(PersonalityMode.PROFESSIONAL).coerceAtLeast(0f),
            ),
        ).sortedByDescending { it.third }

        val top = candidates.first()
        val second = candidates.getOrNull(1)?.third ?: 0f

        if (top.third >= 0.9f) {
            val margin = abs(top.third - second)
            val isAmbiguous = top.third < 1.3f && second >= 0.9f && margin < 0.35f
            val confidence = (0.58f + top.third * 0.12f - second * 0.08f).coerceIn(0.42f, 0.92f)

            val (en, hi) = when (top.first) {
                DetectedTone.SAD ->
                    "Possible low or sad cues (est.) — responding warmly and gently." to
                        "उदासी के संकेत (अनुमान) — कोमल और सहानुभूतिपूर्ण अंदाज़।"
                DetectedTone.FRUSTRATED ->
                    "Possible frustration cues (est.) — staying calm, clear, and helpful." to
                        "तनाव या नाराज़गी के संकेत (अनुमान) — शांत और स्पष्ट मदद।"
                DetectedTone.LAUGHTER_PLAYFUL ->
                    "Playful/laughter cues (est.) — matching the fun vibe." to
                        "हँसी-मज़ाक का माहौल (अनुमान) — मज़ेदार अंदाज़ में उत्तर।"
                DetectedTone.SERIOUS_WORK ->
                    "Serious/work context (est.) — switching to Professional mode." to
                        "गंभीर / कार्य संदर्भ (अनुमान) — प्रोफेशनल मोड सक्रिय।"
                else -> "Conversational context estimate." to "बातचीत के संदर्भ का अनुमान।"
            }

            return SituationAssessment(
                recommendedMode = if (isAmbiguous) PersonalityMode.FRIENDLY else top.second,
                tone = if (isAmbiguous) DetectedTone.UNCLEAR else top.first,
                confidence = confidence,
                evidenceEn = if (isAmbiguous) "Mixed conversational cues — I'll check in before assuming the tone." else en,
                evidenceHi = if (isAmbiguous) "स्थिति स्पष्ट नहीं है — अंदाज़ा लगाने के बजाय पूछूँगा।" else hi,
                shouldAskOwner = isAmbiguous,
                usedVoiceCues = usedVoiceCues,
                defenseTriggered = false,
                emergencyCalmMode = false,
                detectedScriptHint = scriptHint,
            )
        }

        // Very short / vague messages where situation is genuinely unclear
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        val isVague = words.size <= 2 && !clean.contains('?') &&
            lower in setOf("ok", "okay", "hmm", "hm", "hmm.", "sun", "suno", "listen", "acha", "accha", "hey", "yo", "k", "yes", "no", "हां", "हाँ", "सुनो", "अच्छा", "ठीक")

        if (isVague) {
            return SituationAssessment(
                recommendedMode = PersonalityMode.FRIENDLY,
                tone = DetectedTone.UNCLEAR,
                confidence = 0.35f,
                evidenceEn = "Situation unclear from short cue — asking you instead of guessing.",
                evidenceHi = "छोटे संदेश से स्थिति स्पष्ट नहीं — अंदाज़ा लगाने के बजाय पूछूँगा।",
                shouldAskOwner = true,
                usedVoiceCues = usedVoiceCues,
                defenseTriggered = false,
                emergencyCalmMode = false,
                detectedScriptHint = scriptHint,
            )
        }

        // Neutral casual chat: gently favor owner's highest approved positive mode (within Friendly/Funny/Pro/Savage)
        val favoredCasual = listOf(
            PersonalityMode.FRIENDLY,
            PersonalityMode.FUNNY,
            PersonalityMode.PROFESSIONAL,
            PersonalityMode.SAVAGE,
        ).maxByOrNull { ownerModeWeights[it] ?: 0 }?.takeIf { (ownerModeWeights[it] ?: 0) >= 2 }
            ?: PersonalityMode.FRIENDLY

        return SituationAssessment(
            recommendedMode = favoredCasual,
            tone = DetectedTone.CASUAL,
            confidence = 0.56f,
            evidenceEn = if (favoredCasual != PersonalityMode.FRIENDLY) {
                "Casual chat — leaning toward your preferred ${favoredCasual.label} style."
            } else {
                "Casual chat — responding naturally in Friendly mode."
            },
            evidenceHi = "सामान्य बातचीत — आपके पसंदीदा अंदाज़ में सहज उत्तर।",
            shouldAskOwner = false,
            usedVoiceCues = usedVoiceCues,
            defenseTriggered = false,
            emergencyCalmMode = false,
            detectedScriptHint = scriptHint,
        )
    }

    /**
     * Generates concise, privacy-safe system-prompt guidance reflecting the estimated situation
     * and the owner's approved adaptive preferences.
     */
    fun buildPromptAddendum(
        assessment: SituationAssessment,
        learnedSummaryEn: String,
        autoAdapted: Boolean,
    ): String = buildString {
        if (autoAdapted) {
            appendLine(
                "SITUATION AWARENESS (ESTIMATE — confidence ${(assessment.confidence * 100).toInt()}%): " +
                    "Detected tone appears to be ${assessment.tone.labelEn}."
            )
            appendLine(
                "IMPORTANT: Treat emotional/situational estimates as gentle context guesses, NEVER as confirmed facts. " +
                    "Do not assert \"I know you are sad/angry\"."
            )
        }
        if (assessment.emergencyCalmMode) {
            appendLine(
                "EMERGENCY CALM OVERRIDE: Be extremely calm, steady, reassuring, and give concise practical next steps " +
                    "(e.g., contacting local emergency services or a trusted person). Disable humor, sarcasm, and profanity completely."
            )
        } else if (assessment.shouldAskOwner) {
            appendLine(
                "UNCLEAR SITUATION: Gently check in or briefly ask how the owner would like you to help or what tone they want right now " +
                    "instead of making assumptions."
            )
        } else if (assessment.defenseTriggered) {
            appendLine(
                "OWNER DEFENSE ACTIVE: Deliver a clever, bold, sarcastic comeback defending the owner. " +
                    "Keep it sharp and witty—NEVER use threats, slurs, hate speech, or discriminatory abuse."
            )
        }
        if (learnedSummaryEn.isNotBlank()) {
            appendLine("Owner's approved learned style preferences: $learnedSummaryEn")
        }
    }.trim()
}
