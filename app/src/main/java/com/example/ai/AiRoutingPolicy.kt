package com.example.ai

import com.example.data.AiProviderId

enum class AiBillingTier(
    val label: String,
    val labelHi: String,
) {
    FREE_BUILTIN("Free Built-in", "फ्री इनबिल्ट"),
    FREE_TIER_KEY("Free Tier Key", "फ्री टियर कुंजी"),
    PAID_API("Paid API", "पेड API"),
}

enum class AiProviderStatus(
    val label: String,
    val labelHi: String,
) {
    CONNECTED("Connected", "कनेक्टेड"),
    NOT_CONFIGURED("Not configured", "सेट नहीं"),
    QUOTA_EXHAUSTED("Quota hit", "कोटा समाप्त"),
    AUTH_ERROR("Auth error", "कुंजी त्रुटि"),
    UNAVAILABLE("Unavailable", "अनुपलब्ध"),
    ERROR("Error", "त्रुटि"),
}

data class ClassifiedProviderError(
    val status: AiProviderStatus,
    val messageEn: String,
    val messageHi: String,
)

/**
 * Pure-Kotlin routing, cost-safety, and error-classification policy for SONIC AI's Multi-AI Brain.
 * Zero Android dependencies so every invariant can be verified directly on the JVM.
 */
object AiRoutingPolicy {

    private val secretTokenRegex = Regex("""(Bearer\s+[A-Za-z0-9._\-]+|sk-[A-Za-z0-9_\-]{12,}|gsk_[A-Za-z0-9_\-]{12,}|AIza[A-Za-z0-9_\-]{12,})""")

    fun isKeyPresent(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.isNotEmpty() &&
            !clean.startsWith("your_", ignoreCase = true) &&
            !clean.startsWith("MY_", ignoreCase = true)
    }

    /**
     * Infers honest billing tier for OpenAI-compatible endpoints.
     * OpenRouter models ending in ":free" are labeled Free Tier; non-free OpenRouter models
     * are honestly treated as Paid API so SONIC never silently spends credits without approval.
     */
    fun billingTierFor(
        provider: AiProviderId,
        compatibleBaseUrl: String = "",
        compatibleModel: String = "",
    ): AiBillingTier = when (provider) {
        AiProviderId.GEMINI -> AiBillingTier.FREE_BUILTIN
        AiProviderId.GROQ -> AiBillingTier.FREE_TIER_KEY
        AiProviderId.OPENAI -> AiBillingTier.PAID_API
        AiProviderId.COMPATIBLE -> {
            val url = compatibleBaseUrl.lowercase()
            val model = compatibleModel.trim().lowercase()
            when {
                url.contains("openrouter.ai") && model.endsWith(":free") -> AiBillingTier.FREE_TIER_KEY
                url.contains("openrouter.ai") && model.isNotBlank() -> AiBillingTier.PAID_API
                else -> AiBillingTier.FREE_TIER_KEY
            }
        }
    }

    fun redactSecrets(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return ""
        return secretTokenRegex.replace(text, "[REDACTED]")
    }

    fun classifyProviderError(
        httpCode: Int?,
        rawMessage: String?,
    ): ClassifiedProviderError {
        val safeMsg = redactSecrets(rawMessage).take(160)
        val lower = safeMsg.lowercase()

        if (httpCode == 429 ||
            lower.contains("quota") ||
            lower.contains("rate limit") ||
            lower.contains("rate_limit") ||
            lower.contains("resource_exhausted") ||
            lower.contains("too many requests") ||
            lower.contains("insufficient_quota")
        ) {
            return ClassifiedProviderError(
                status = AiProviderStatus.QUOTA_EXHAUSTED,
                messageEn = if (safeMsg.isNotBlank()) "Quota or rate limit reached: $safeMsg" else "Free quota or rate limit reached (HTTP 429).",
                messageHi = "फ्री कोटा या रेट लिमिट समाप्त हो गई है (HTTP 429)।",
            )
        }

        if (httpCode == 401 || httpCode == 403 ||
            lower.contains("invalid_api_key") ||
            lower.contains("incorrect api key") ||
            lower.contains("unauthorized") ||
            lower.contains("permission denied") ||
            lower.contains("app check") ||
            lower.contains("authentication")
        ) {
            return ClassifiedProviderError(
                status = AiProviderStatus.AUTH_ERROR,
                messageEn = if (safeMsg.isNotBlank()) "Authentication error: $safeMsg" else "API key invalid or unauthorized (HTTP ${httpCode ?: 401}).",
                messageHi = "API कुंजी अमान्य है या अनुमति नहीं है।",
            )
        }

        if (httpCode in 500..599 ||
            httpCode == 408 ||
            httpCode == 503 ||
            lower.contains("overloaded") ||
            lower.contains("unavailable") ||
            lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.contains("unable to resolve host") ||
            lower.contains("failed to connect") ||
            lower.contains("network")
        ) {
            return ClassifiedProviderError(
                status = AiProviderStatus.UNAVAILABLE,
                messageEn = if (safeMsg.isNotBlank()) "Provider unavailable: $safeMsg" else "Provider temporarily unavailable.",
                messageHi = "यह AI प्रदाता अभी अनुपलब्ध है।",
            )
        }

        return ClassifiedProviderError(
            status = AiProviderStatus.ERROR,
            messageEn = safeMsg.ifBlank {
                if (httpCode != null) "Provider error (HTTP $httpCode)." else "Provider request failed."
            },
            messageHi = if (httpCode != null) "प्रदाता त्रुटि (HTTP $httpCode)।" else "AI प्रदाता से उत्तर नहीं मिला।",
        )
    }

    /**
     * Computes the ordered routing candidate list.
     *
     * CRITICAL SAFETY INVARIANT:
     * Providers with [AiBillingTier.PAID_API] are NEVER included in automatic fallback unless
     * [allowPaidFallback] is explicitly true.
     */
    fun buildFallbackChain(
        preferredProvider: AiProviderId,
        autoFallback: Boolean,
        allowPaidFallback: Boolean,
        isConfigured: (AiProviderId) -> Boolean,
        statusOf: (AiProviderId) -> AiProviderStatus,
        tierOf: (AiProviderId) -> AiBillingTier,
    ): List<AiProviderId> {
        fun isAllowedByBilling(id: AiProviderId): Boolean =
            tierOf(id) != AiBillingTier.PAID_API || allowPaidFallback

        val preferredAllowed = isConfigured(preferredProvider) && isAllowedByBilling(preferredProvider)

        if (!autoFallback) {
            return if (preferredAllowed) listOf(preferredProvider) else emptyList()
        }

        val defaultOrder = listOf(
            AiProviderId.GEMINI,
            AiProviderId.GROQ,
            AiProviderId.COMPATIBLE,
            AiProviderId.OPENAI,
        )

        val candidates = mutableListOf<AiProviderId>()
        val preferredStatus = statusOf(preferredProvider)
        if (preferredAllowed && preferredStatus == AiProviderStatus.CONNECTED) {
            candidates.add(preferredProvider)
        }

        val others = defaultOrder.filter { id ->
            id !in candidates && isConfigured(id) && isAllowedByBilling(id)
        }

        fun healthPriority(id: AiProviderId): Int = when (statusOf(id)) {
            AiProviderStatus.CONNECTED -> 0
            AiProviderStatus.UNAVAILABLE -> 1
            AiProviderStatus.ERROR -> 1
            AiProviderStatus.QUOTA_EXHAUSTED -> 2
            AiProviderStatus.NOT_CONFIGURED -> 99
            AiProviderStatus.AUTH_ERROR -> 99
        }

        val healthyFree = others
            .filter { tierOf(it) != AiBillingTier.PAID_API && statusOf(it) != AiProviderStatus.AUTH_ERROR }
            .sortedWith(
                compareBy<AiProviderId> { healthPriority(it) }
                    .thenBy { if (it == preferredProvider) 0 else 1 }
            )

        val paidApproved = if (allowPaidFallback) {
            others
                .filter { tierOf(it) == AiBillingTier.PAID_API && statusOf(it) != AiProviderStatus.AUTH_ERROR }
                .sortedWith(
                    compareBy<AiProviderId> { healthPriority(it) }
                        .thenBy { if (it == preferredProvider) 0 else 1 }
                )
        } else {
            emptyList()
        }

        candidates.addAll(healthyFree)
        candidates.addAll(paidApproved)

        // If preferred was allowed & configured (even if previously marked AUTH_ERROR), try it only as solo fallback if nothing else exists.
        if (candidates.isEmpty() && preferredAllowed) {
            candidates.add(preferredProvider)
        }

        return candidates.distinct()
    }
}
