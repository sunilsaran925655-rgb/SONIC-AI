package com.example

import com.example.ai.AiBillingTier
import com.example.ai.AiProviderStatus
import com.example.ai.AiRoutingPolicy
import com.example.data.AiProviderId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRoutingPolicyTest {

    @Test
    fun paidProviderIsNeverIncludedInFallbackWhenApprovalIsOff() {
        val chain = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = AiProviderId.GEMINI,
            autoFallback = true,
            allowPaidFallback = false,
            isConfigured = { true },
            statusOf = { id ->
                if (id == AiProviderId.GEMINI) AiProviderStatus.QUOTA_EXHAUSTED
                else AiProviderStatus.CONNECTED
            },
            tierOf = { id ->
                if (id == AiProviderId.OPENAI) AiBillingTier.PAID_API else AiBillingTier.FREE_TIER_KEY
            },
        )
        assertFalse("Paid provider must NEVER appear when allowPaidFallback=false", AiProviderId.OPENAI in chain)
        assertTrue(AiProviderId.GROQ in chain)
        assertTrue(AiProviderId.COMPATIBLE in chain)
        // Healthy free providers should precede the quota-exhausted primary
        assertEquals(AiProviderId.GROQ, chain.first())
    }

    @Test
    fun selectingPaidProviderWithoutApprovalReturnsEmptyChain() {
        val chain = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = AiProviderId.OPENAI,
            autoFallback = false,
            allowPaidFallback = false,
            isConfigured = { true },
            statusOf = { AiProviderStatus.CONNECTED },
            tierOf = { id -> if (id == AiProviderId.OPENAI) AiBillingTier.PAID_API else AiBillingTier.FREE_BUILTIN },
        )
        assertTrue("Direct paid call must be blocked without explicit approval", chain.isEmpty())
    }

    @Test
    fun paidProviderIsLastResortWhenExplicitlyApproved() {
        val chain = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = AiProviderId.GEMINI,
            autoFallback = true,
            allowPaidFallback = true,
            isConfigured = { true },
            statusOf = { AiProviderStatus.CONNECTED },
            tierOf = { id ->
                when (id) {
                    AiProviderId.GEMINI -> AiBillingTier.FREE_BUILTIN
                    AiProviderId.OPENAI -> AiBillingTier.PAID_API
                    else -> AiBillingTier.FREE_TIER_KEY
                }
            },
        )
        assertEquals(listOf(AiProviderId.GEMINI, AiProviderId.GROQ, AiProviderId.COMPATIBLE, AiProviderId.OPENAI), chain)
    }

    @Test
    fun authErrorProviderIsSkippedInAutoFallback() {
        val chain = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = AiProviderId.GROQ,
            autoFallback = true,
            allowPaidFallback = false,
            isConfigured = { it != AiProviderId.COMPATIBLE },
            statusOf = { id ->
                when (id) {
                    AiProviderId.GROQ -> AiProviderStatus.AUTH_ERROR
                    else -> AiProviderStatus.CONNECTED
                }
            },
            tierOf = { id ->
                if (id == AiProviderId.OPENAI) AiBillingTier.PAID_API else AiBillingTier.FREE_TIER_KEY
            },
        )
        assertEquals(listOf(AiProviderId.GEMINI), chain)
    }

    @Test
    fun unconfiguredProvidersAreExcludedAndNeverFaked() {
        val chain = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = AiProviderId.GROQ,
            autoFallback = true,
            allowPaidFallback = true,
            isConfigured = { it == AiProviderId.GEMINI },
            statusOf = { id -> if (id == AiProviderId.GEMINI) AiProviderStatus.CONNECTED else AiProviderStatus.NOT_CONFIGURED },
            tierOf = { AiBillingTier.FREE_BUILTIN },
        )
        assertEquals(listOf(AiProviderId.GEMINI), chain)
    }

    @Test
    fun classifiesQuotaAuthAndUnavailableErrorsHonestly() {
        val quota = AiRoutingPolicy.classifyProviderError(429, "Rate limit exceeded: insufficient_quota")
        assertEquals(AiProviderStatus.QUOTA_EXHAUSTED, quota.status)

        val geminiQuota = AiRoutingPolicy.classifyProviderError(null, "RESOURCE_EXHAUSTED: free quota exceeded")
        assertEquals(AiProviderStatus.QUOTA_EXHAUSTED, geminiQuota.status)

        val auth = AiRoutingPolicy.classifyProviderError(401, "Invalid API key provided")
        assertEquals(AiProviderStatus.AUTH_ERROR, auth.status)

        val down = AiRoutingPolicy.classifyProviderError(503, "Service temporarily overloaded")
        assertEquals(AiProviderStatus.UNAVAILABLE, down.status)

        val timeout = AiRoutingPolicy.classifyProviderError(null, "Read timed out")
        assertEquals(AiProviderStatus.UNAVAILABLE, timeout.status)
    }

    @Test
    fun openRouterNonFreeModelIsMarkedPaidApi() {
        assertEquals(
            AiBillingTier.FREE_TIER_KEY,
            AiRoutingPolicy.billingTierFor(
                AiProviderId.COMPATIBLE,
                compatibleBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
                compatibleModel = "meta-llama/llama-3.1-8b-instruct:free",
            ),
        )
        assertEquals(
            AiBillingTier.PAID_API,
            AiRoutingPolicy.billingTierFor(
                AiProviderId.COMPATIBLE,
                compatibleBaseUrl = "https://openrouter.ai/api/v1/chat/completions",
                compatibleModel = "openai/gpt-4o",
            ),
        )
    }

    @Test
    fun redactsAccidentalSecretsFromErrorMessages() {
        val scrubbed = AiRoutingPolicy.redactSecrets("Auth failed for Bearer sk-abc1234567890XYZ99 and gsk_1234567890abcdef")
        assertFalse(scrubbed.contains("sk-abc1234567890XYZ99"))
        assertFalse(scrubbed.contains("gsk_1234567890abcdef"))
        assertTrue(scrubbed.contains("[REDACTED]"))
    }
}
