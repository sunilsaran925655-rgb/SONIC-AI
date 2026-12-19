package com.example.security

import com.example.data.AppLanguage
import java.security.SecureRandom
import java.util.UUID

data class VoiceChallenge(
    val nonce: String,
    val phrase: String,
    val confirmCue: String,
    val expectedTokens: List<String>,
    val expectedDigits: List<String>,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val consumed: Boolean = false,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs > expiresAtMs
    fun secondsRemaining(nowMs: Long = System.currentTimeMillis()): Long =
        ((expiresAtMs - nowMs + 999L) / 1000L).coerceAtLeast(0L)
}

data class ChallengeEvalResult(
    val matched: Boolean,
    val tokenScore: Float,
    val digitsMatched: Boolean,
    val expired: Boolean,
    val alreadyUsed: Boolean,
    val reason: String,
)

/**
 * Generates cryptographically randomized, single-use, time-bounded liveness challenge phrases
 * in English and Hindi so pre-recorded wake clips cannot satisfy the live prompt.
 *
 * NOTE: Phrase matching verifies freshness ONLY and MUST be combined with owner speaker
 * verification and DSP anti-replay analysis before unlocking owner mode.
 */
class LivenessChallengeManager(
    private val challengeTtlMs: Long = 35_000L,
) {
    private val secureRandom = SecureRandom()

    private val enAdjectives = listOf(
        "neon", "cobalt", "silver", "cosmic", "violet", "amber", "lunar", "crimson", "crystal", "velvet",
    )
    private val enNouns = listOf(
        "falcon", "river", "orbit", "beacon", "prism", "horizon", "lotus", "comet", "shield", "canyon",
    )

    private val hiWords = listOf(
        "नीला", "तारा", "किरण", "सागर", "पर्वत", "चाँद", "बादल", "ज्योति", "सूरज", "हवा",
    )

    private val digitWordsEn = mapOf(
        "zero" to "0", "oh" to "0", "one" to "1", "won" to "1", "two" to "2", "to" to "2", "too" to "2",
        "three" to "3", "four" to "4", "for" to "4", "five" to "5", "six" to "6",
        "seven" to "7", "eight" to "8", "ate" to "8", "nine" to "9",
    )

    private val digitWordsHi = mapOf(
        "शून्य" to "0", "जीरो" to "0", "एक" to "1", "दो" to "2", "तीन" to "3", "चार" to "4",
        "पांच" to "5", "पाँच" to "5", "छह" to "6", "छः" to "6", "सात" to "7", "आठ" to "8", "नौ" to "9",
        "०" to "0", "१" to "1", "२" to "2", "३" to "3", "४" to "4",
        "५" to "5", "६" to "6", "७" to "7", "८" to "8", "९" to "9",
    )

    private var activeChallenge: VoiceChallenge? = null

    fun issueChallenge(language: AppLanguage, nowMs: Long = System.currentTimeMillis()): VoiceChallenge {
        val d1 = secureRandom.nextInt(9) + 1 // 1..9
        val d2 = secureRandom.nextInt(9) + 1 // 1..9
        val digits = listOf(d1.toString(), d2.toString())

        val (phrase, confirmCue, tokens) = if (language == AppLanguage.HI) {
            val w1 = hiWords[secureRandom.nextInt(hiWords.size)]
            var w2 = hiWords[secureRandom.nextInt(hiWords.size)]
            if (w2 == w1) w2 = hiWords[(hiWords.indexOf(w1) + 1) % hiWords.size]
            Triple(
                "$w1 $w2 $d1 $d2",
                "$w1 $d1 $d2",
                listOf(w1, w2, d1.toString(), d2.toString()),
            )
        } else {
            val adj = enAdjectives[secureRandom.nextInt(enAdjectives.size)]
            val noun = enNouns[secureRandom.nextInt(enNouns.size)]
            Triple(
                "$adj $noun $d1 $d2",
                "$noun $d1 $d2",
                listOf(adj, noun, d1.toString(), d2.toString()),
            )
        }

        val challenge = VoiceChallenge(
            nonce = UUID.randomUUID().toString(),
            phrase = phrase,
            confirmCue = confirmCue,
            expectedTokens = tokens,
            expectedDigits = digits,
            issuedAtMs = nowMs,
            expiresAtMs = nowMs + challengeTtlMs,
            consumed = false,
        )
        activeChallenge = challenge
        return challenge
    }

    fun getActiveChallenge(): VoiceChallenge? = activeChallenge

    fun clearActiveChallenge() {
        activeChallenge = null
    }

    fun consumeActiveChallenge() {
        activeChallenge = activeChallenge?.copy(consumed = true)
    }

    /**
     * Evaluates a live STT transcript strictly against the currently active single-use challenge.
     * Both spoken words and spoken digits must match within the expiration window.
     */
    fun evaluateTranscript(
        transcript: String,
        challenge: VoiceChallenge? = activeChallenge,
        nowMs: Long = System.currentTimeMillis(),
    ): ChallengeEvalResult {
        if (challenge == null) {
            return ChallengeEvalResult(
                matched = false,
                tokenScore = 0f,
                digitsMatched = false,
                expired = false,
                alreadyUsed = false,
                reason = "No active liveness challenge. Generate a new phrase.",
            )
        }
        if (challenge.consumed) {
            return ChallengeEvalResult(
                matched = false,
                tokenScore = 0f,
                digitsMatched = false,
                expired = false,
                alreadyUsed = true,
                reason = "Challenge already used. Request a fresh phrase.",
            )
        }
        if (challenge.isExpired(nowMs)) {
            return ChallengeEvalResult(
                matched = false,
                tokenScore = 0f,
                digitsMatched = false,
                expired = true,
                alreadyUsed = false,
                reason = "Challenge expired. Speak a fresh phrase live.",
            )
        }

        val spokenTokens = normalizeTokens(transcript)
        if (spokenTokens.isEmpty()) {
            return ChallengeEvalResult(
                matched = false,
                tokenScore = 0f,
                digitsMatched = false,
                expired = false,
                alreadyUsed = false,
                reason = "No spoken challenge words detected.",
            )
        }

        val expectedNormalized = challenge.expectedTokens.map { normalizeSingleToken(it) }
        val spokenSet = spokenTokens.toSet()

        // Match individual digits (also split multi-digit STT output like "47" -> ["4", "7"])
        val spokenDigits = buildList {
            for (tok in spokenTokens) {
                if (tok.all { it.isDigit() }) {
                    tok.forEach { add(it.toString()) }
                }
            }
        }
        val expectedDigitCopy = challenge.expectedDigits.toMutableList()
        for (d in spokenDigits) {
            expectedDigitCopy.remove(d)
        }
        val digitsMatched = expectedDigitCopy.isEmpty()

        val matchedCount = expectedNormalized.count { tok ->
            if (tok.all { it.isDigit() }) {
                spokenDigits.contains(tok)
            } else {
                spokenSet.contains(tok) || spokenTokens.any { s -> levenshteinDistance(s, tok) <= 1 && tok.length >= 4 }
            }
        }
        val score = (matchedCount.toFloat() / expectedNormalized.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val matched = digitsMatched && score >= 0.75f

        val reason = when {
            matched -> "Live challenge phrase matched (${(score * 100).toInt()}%). Proceeding to voiceprint & anti-replay check."
            !digitsMatched -> "Spoken digits did not match the requested live code."
            else -> "Challenge phrase did not match closely enough (${(score * 100).toInt()}%)."
        }

        return ChallengeEvalResult(
            matched = matched,
            tokenScore = score,
            digitsMatched = digitsMatched,
            expired = false,
            alreadyUsed = false,
            reason = reason,
        )
    }

    private fun normalizeTokens(raw: String): List<String> =
        raw.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .flatMap { token ->
                val mapped = normalizeSingleToken(token)
                // Expand combined digits like "47" when verifying codes
                if (mapped.length > 1 && mapped.all { it.isDigit() }) {
                    listOf(mapped) + mapped.map { it.toString() }
                } else {
                    listOf(mapped)
                }
            }

    private fun normalizeSingleToken(token: String): String {
        val lower = token.trim().lowercase()
        return digitWordsEn[lower] ?: digitWordsHi[lower] ?: lower
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
