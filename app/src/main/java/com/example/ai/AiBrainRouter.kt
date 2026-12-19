package com.example.ai

import com.example.BuildConfig
import com.example.data.AiMemory
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.data.ChatMessage
import com.example.data.PersonalityMode
import com.example.data.ResponseStyle
import com.example.data.SonicAiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiProviderInfo(
    val id: AiProviderId,
    val status: AiProviderStatus,
    val billingTier: AiBillingTier,
    val modelLabel: String,
    val note: String,
    val noteHi: String,
    val isConfigured: Boolean,
    val lastError: String? = null,
    val lastLatencyMs: Long = 0L,
    val requestCount: Int = 0,
    val quotaHitCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
)

data class RoutedAiReply(
    val text: String,
    val usedProvider: AiProviderId,
    val modelLabel: String,
    val billingTier: AiBillingTier,
    val fallbackUsedFrom: AiProviderId? = null,
    val fallbackReason: String? = null,
    val latencyMs: Long = 0L,
)

data class ProviderComparisonResult(
    val providerId: AiProviderId,
    val status: AiProviderStatus,
    val billingTier: AiBillingTier,
    val modelLabel: String,
    val responseText: String,
    val latencyMs: Long,
)

private class ProviderCallException(
    val status: AiProviderStatus,
    val httpCode: Int?,
    val userMessage: String,
    val userMessageHi: String,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

/**
 * Quota-aware, paid-safe Multi-AI Brain router.
 * - Google Gemini runs through keyless Firebase AI Logic (built-in free, App Check attested).
 * - Groq Cloud and OpenRouter/Compatible run through official HTTPS OpenAI-compatible APIs
 *   ONLY when configured via .env / AI Studio Secrets panel.
 * - OpenAI (ChatGPT API) is explicitly tagged [AiBillingTier.PAID_API] and is NEVER called or
 *   used as a fallback unless the owner explicitly enables paid API approval.
 */
class AiBrainRouter(
    private val geminiService: SonicAiService,
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val _providerStates = MutableStateFlow(buildInitialStatuses())
    val providerStates: StateFlow<List<AiProviderInfo>> = _providerStates.asStateFlow()

    fun isProviderConfigured(provider: AiProviderId): Boolean = when (provider) {
        AiProviderId.GEMINI -> true
        AiProviderId.GROQ -> AiRoutingPolicy.isKeyPresent(BuildConfig.GROQ_API_KEY)
        AiProviderId.COMPATIBLE -> AiRoutingPolicy.isKeyPresent(BuildConfig.COMPATIBLE_AI_API_KEY) &&
            BuildConfig.COMPATIBLE_AI_BASE_URL.startsWith("https://")
        AiProviderId.OPENAI -> AiRoutingPolicy.isKeyPresent(BuildConfig.OPENAI_API_KEY)
    }

    fun billingTierFor(provider: AiProviderId): AiBillingTier = AiRoutingPolicy.billingTierFor(
        provider = provider,
        compatibleBaseUrl = BuildConfig.COMPATIBLE_AI_BASE_URL,
        compatibleModel = BuildConfig.COMPATIBLE_AI_MODEL,
    )

    fun isPaidProvider(provider: AiProviderId): Boolean = billingTierFor(provider) == AiBillingTier.PAID_API

    fun listProviderStatuses(): List<AiProviderInfo> = _providerStates.value

    private fun statusFor(provider: AiProviderId): AiProviderStatus =
        _providerStates.value.firstOrNull { it.id == provider }?.status
            ?: if (isProviderConfigured(provider)) AiProviderStatus.CONNECTED else AiProviderStatus.NOT_CONFIGURED

    private fun modelLabelFor(provider: AiProviderId): String = when (provider) {
        AiProviderId.GEMINI -> "gemini-4-hydrogen"
        AiProviderId.GROQ -> BuildConfig.GROQ_MODEL.ifBlank { "llama-3.1-8b-instant" }
        AiProviderId.COMPATIBLE -> BuildConfig.COMPATIBLE_AI_MODEL.ifBlank { "meta-llama/llama-3.1-8b-instruct:free" }
        AiProviderId.OPENAI -> "gpt-4o-mini"
    }

    private fun buildInitialStatuses(): List<AiProviderInfo> = listOf(
        AiProviderInfo(
            id = AiProviderId.GEMINI,
            status = AiProviderStatus.CONNECTED,
            billingTier = billingTierFor(AiProviderId.GEMINI),
            modelLabel = "gemini-4-hydrogen (fallback: flash-lite)",
            note = "Built-in via keyless Firebase AI Logic (no API key required).",
            noteHi = "इनबिल्ट कीलेस Firebase AI Logic (कोई API कुंजी नहीं चाहिए)।",
            isConfigured = true,
        ),
        buildOptionalInfo(
            id = AiProviderId.GROQ,
            secretName = "GROQ_API_KEY",
            connectedNote = "Official Groq API configured via GROQ_API_KEY secret.",
            connectedNoteHi = "GROQ_API_KEY सीक्रेट से आधिकारिक Groq API कनेक्टेड है।",
            unconfiguredNote = "Not configured. Add optional GROQ_API_KEY in AI Studio Secrets for free-tier speed.",
            unconfiguredNoteHi = "सेट नहीं है। फ्री-टियर Groq जोड़ने के लिए AI Studio Secrets में GROQ_API_KEY सेट करें।",
        ),
        buildOptionalInfo(
            id = AiProviderId.COMPATIBLE,
            secretName = "COMPATIBLE_AI_API_KEY",
            connectedNote = "Connected to ${BuildConfig.COMPATIBLE_AI_BASE_URL.substringAfter("https://").substringBefore("/")}",
            connectedNoteHi = "${BuildConfig.COMPATIBLE_AI_BASE_URL.substringAfter("https://").substringBefore("/")} से कनेक्टेड।",
            unconfiguredNote = "Not configured. Add optional COMPATIBLE_AI_API_KEY (e.g., OpenRouter :free models).",
            unconfiguredNoteHi = "सेट नहीं है। OpenRouter :free के लिए COMPATIBLE_AI_API_KEY सेट करें।",
        ),
        buildOptionalInfo(
            id = AiProviderId.OPENAI,
            secretName = "OPENAI_API_KEY",
            connectedNote = "Paid API configured via OPENAI_API_KEY. Requires owner approval before use.",
            connectedNoteHi = "पेड OPENAI_API_KEY सेट है। उपयोग से पहले मालिक की अनुमति आवश्यक है।",
            unconfiguredNote = "Not connected. Official ChatGPT API is paid — add OPENAI_API_KEY only if you want it.",
            unconfiguredNoteHi = "कनेक्ट नहीं है। आधिकारिक ChatGPT API पेड है — केवल चाहने पर OPENAI_API_KEY जोड़ें।",
        ),
    )

    private fun buildOptionalInfo(
        id: AiProviderId,
        secretName: String,
        connectedNote: String,
        connectedNoteHi: String,
        unconfiguredNote: String,
        unconfiguredNoteHi: String,
    ): AiProviderInfo {
        val configured = isProviderConfigured(id)
        return AiProviderInfo(
            id = id,
            status = if (configured) AiProviderStatus.CONNECTED else AiProviderStatus.NOT_CONFIGURED,
            billingTier = billingTierFor(id),
            modelLabel = modelLabelFor(id),
            note = if (configured) connectedNote else unconfiguredNote,
            noteHi = if (configured) connectedNoteHi else unconfiguredNoteHi,
            isConfigured = configured,
        )
    }

    private fun recordProviderSuccess(provider: AiProviderId, latencyMs: Long) {
        val now = System.currentTimeMillis()
        _providerStates.value = _providerStates.value.map { info ->
            if (info.id != provider) info
            else info.copy(
                status = AiProviderStatus.CONNECTED,
                lastError = null,
                lastLatencyMs = latencyMs,
                requestCount = info.requestCount + 1,
                lastUpdatedMs = now,
            )
        }
    }

    private fun recordProviderFailure(
        provider: AiProviderId,
        classified: ClassifiedProviderError,
        latencyMs: Long,
    ) {
        val now = System.currentTimeMillis()
        _providerStates.value = _providerStates.value.map { info ->
            if (info.id != provider) info
            else info.copy(
                status = if (info.isConfigured) classified.status else AiProviderStatus.NOT_CONFIGURED,
                lastError = classified.messageEn,
                lastLatencyMs = latencyMs,
                requestCount = info.requestCount + 1,
                quotaHitCount = if (classified.status == AiProviderStatus.QUOTA_EXHAUSTED) {
                    info.quotaHitCount + 1
                } else {
                    info.quotaHitCount
                },
                lastUpdatedMs = now,
            )
        }
    }

    suspend fun streamOrRouteReply(
        preferredProvider: AiProviderId,
        autoFallback: Boolean,
        allowPaidFallback: Boolean,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        language: AppLanguage,
        style: ResponseStyle,
        personality: PersonalityMode,
        adultProfanityEnabled: Boolean,
        userName: String,
        memories: List<AiMemory>,
        allowPrivateMemory: Boolean,
        situationContext: String? = null,
        onChunk: (accumulatedText: String) -> Unit,
    ): Result<RoutedAiReply> {
        val candidates = AiRoutingPolicy.buildFallbackChain(
            preferredProvider = preferredProvider,
            autoFallback = autoFallback,
            allowPaidFallback = allowPaidFallback,
            isConfigured = ::isProviderConfigured,
            statusOf = ::statusFor,
            tierOf = ::billingTierFor,
        )

        if (candidates.isEmpty()) {
            val isHi = language == AppLanguage.HI
            val reason = when {
                isPaidProvider(preferredProvider) && !allowPaidFallback -> if (isHi) {
                    "${preferredProvider.displayNameHi} एक पेड API है। उपयोग से पहले सेटिंग्स में 'पेड API अनुमति' चालू करें या फ्री प्रदाता चुनें।"
                } else {
                    "${preferredProvider.displayName} is a paid API. Enable Paid API approval in Settings or pick a free provider."
                }
                !isProviderConfigured(preferredProvider) && !autoFallback -> if (isHi) {
                    "${preferredProvider.displayNameHi} सेट नहीं है। AI Studio Secrets में कुंजी जोड़ें या ऑटो-फ़ॉलबैक चालू करें।"
                } else {
                    "${preferredProvider.displayName} is not configured. Add its API key in AI Studio Secrets or enable Auto-Fallback."
                }
                else -> if (isHi) "कोई भी फ्री AI प्रदाता उपलब्ध नहीं है।" else "No eligible AI provider is configured."
            }
            return Result.failure(IllegalStateException(reason))
        }

        var lastError: Throwable? = null
        var firstFailureReason: String? = null

        for (provider in candidates) {
            val startedAt = System.currentTimeMillis()
            val result = invokeSingleProvider(
                provider = provider,
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                language = language,
                style = style,
                personality = personality,
                adultProfanityEnabled = adultProfanityEnabled,
                userName = userName,
                memories = memories,
                allowPrivateMemory = allowPrivateMemory,
                situationContext = situationContext,
                onChunk = onChunk,
            )
            val latency = System.currentTimeMillis() - startedAt
            if (result.isSuccess) {
                val reply = result.getOrThrow()
                recordProviderSuccess(provider, latency)
                return Result.success(
                    RoutedAiReply(
                        text = reply,
                        usedProvider = provider,
                        modelLabel = modelLabelFor(provider),
                        billingTier = billingTierFor(provider),
                        fallbackUsedFrom = if (provider != preferredProvider) preferredProvider else null,
                        fallbackReason = if (provider != preferredProvider) {
                            firstFailureReason ?: when {
                                !isProviderConfigured(preferredProvider) -> "not configured"
                                isPaidProvider(preferredProvider) && !allowPaidFallback -> "paid API blocked"
                                else -> "unavailable"
                            }
                        } else null,
                        latencyMs = latency,
                    )
                )
            } else {
                val err = result.exceptionOrNull()
                val classified = classifyThrowable(err)
                recordProviderFailure(provider, classified, latency)
                if (firstFailureReason == null) {
                    firstFailureReason = classified.status.label
                }
                lastError = err
                if (!autoFallback) break
            }
        }

        val errMsg = lastError?.localizedMessage?.let { AiRoutingPolicy.redactSecrets(it) }
            ?: "All eligible free AI providers failed to respond."
        return Result.failure(Exception(errMsg, lastError))
    }

    /**
     * Sends a real lightweight ping to verify whether a configured provider is live right now.
     * Never fakes success, and refuses to bill a paid API unless [allowPaidFallback] is true.
     */
    suspend fun testProviderConnection(
        provider: AiProviderId,
        allowPaidFallback: Boolean,
        language: AppLanguage,
    ): AiProviderInfo {
        if (!isProviderConfigured(provider)) {
            return _providerStates.value.first { it.id == provider }
        }
        if (isPaidProvider(provider) && !allowPaidFallback) {
            return _providerStates.value.first { it.id == provider }
        }
        val startedAt = System.currentTimeMillis()
        val result = invokeSingleProvider(
            provider = provider,
            historyMessages = emptyList(),
            userPrompt = "Reply with only: OK",
            language = language,
            style = ResponseStyle.CONCISE,
            personality = PersonalityMode.PROFESSIONAL,
            adultProfanityEnabled = false,
            userName = "Owner",
            memories = emptyList(),
            allowPrivateMemory = false,
            onChunk = {},
            maxTokensOverride = 16,
        )
        val latency = System.currentTimeMillis() - startedAt
        result.onSuccess {
            recordProviderSuccess(provider, latency)
        }.onFailure { err ->
            recordProviderFailure(provider, classifyThrowable(err), latency)
        }
        return _providerStates.value.first { it.id == provider }
    }

    suspend fun compareResponses(
        allowPaidFallback: Boolean,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        language: AppLanguage,
        style: ResponseStyle,
        personality: PersonalityMode,
        adultProfanityEnabled: Boolean,
        userName: String,
        memories: List<AiMemory>,
        allowPrivateMemory: Boolean,
    ): List<ProviderComparisonResult> = coroutineScope {
        val isHi = language == AppLanguage.HI
        AiProviderId.entries.map { provider ->
            async(Dispatchers.IO) {
                val tier = billingTierFor(provider)
                when {
                    !isProviderConfigured(provider) -> ProviderComparisonResult(
                        providerId = provider,
                        status = AiProviderStatus.NOT_CONFIGURED,
                        billingTier = tier,
                        modelLabel = modelLabelFor(provider),
                        responseText = if (isHi) {
                            "सेट नहीं है — तुलना के लिए AI Studio Secrets में वैकल्पिक API कुंजी जोड़ें।"
                        } else {
                            "Not configured — add the optional API key in AI Studio Secrets to compare."
                        },
                        latencyMs = 0L,
                    )
                    tier == AiBillingTier.PAID_API && !allowPaidFallback -> ProviderComparisonResult(
                        providerId = provider,
                        status = AiProviderStatus.UNAVAILABLE,
                        billingTier = tier,
                        modelLabel = modelLabelFor(provider),
                        responseText = if (isHi) {
                            "पेड API सुरक्षित है — तुलना करने के लिए सेटिंग्स में 'पेड API अनुमति' चालू करें।"
                        } else {
                            "Paid API blocked for safety — enable Paid API approval in Settings to query this provider."
                        },
                        latencyMs = 0L,
                    )
                    else -> {
                        val start = System.currentTimeMillis()
                        val result = invokeSingleProvider(
                            provider = provider,
                            historyMessages = historyMessages,
                            userPrompt = userPrompt,
                            language = language,
                            style = style,
                            personality = personality,
                            adultProfanityEnabled = adultProfanityEnabled,
                            userName = userName,
                            memories = memories,
                            allowPrivateMemory = allowPrivateMemory,
                            onChunk = {},
                        )
                        val latency = System.currentTimeMillis() - start
                        result.fold(
                            onSuccess = { text ->
                                recordProviderSuccess(provider, latency)
                                ProviderComparisonResult(
                                    providerId = provider,
                                    status = AiProviderStatus.CONNECTED,
                                    billingTier = tier,
                                    modelLabel = modelLabelFor(provider),
                                    responseText = text,
                                    latencyMs = latency,
                                )
                            },
                            onFailure = { err ->
                                val classified = classifyThrowable(err)
                                recordProviderFailure(provider, classified, latency)
                                ProviderComparisonResult(
                                    providerId = provider,
                                    status = classified.status,
                                    billingTier = tier,
                                    modelLabel = modelLabelFor(provider),
                                    responseText = if (isHi) classified.messageHi else classified.messageEn,
                                    latencyMs = latency,
                                )
                            },
                        )
                    }
                }
            }
        }.awaitAll()
    }

    private fun classifyThrowable(error: Throwable?): ClassifiedProviderError {
        if (error is ProviderCallException) {
            return ClassifiedProviderError(
                status = error.status,
                messageEn = error.userMessage,
                messageHi = error.userMessageHi,
            )
        }
        return AiRoutingPolicy.classifyProviderError(
            httpCode = null,
            rawMessage = error?.localizedMessage ?: error?.message,
        )
    }

    private suspend fun invokeSingleProvider(
        provider: AiProviderId,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        language: AppLanguage,
        style: ResponseStyle,
        personality: PersonalityMode,
        adultProfanityEnabled: Boolean,
        userName: String,
        memories: List<AiMemory>,
        allowPrivateMemory: Boolean,
        situationContext: String? = null,
        onChunk: (String) -> Unit,
        maxTokensOverride: Int? = null,
    ): Result<String> {
        return when (provider) {
            AiProviderId.GEMINI -> geminiService.streamReply(
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                language = language,
                style = style,
                personality = personality,
                adultProfanityEnabled = adultProfanityEnabled,
                userName = userName,
                memories = memories,
                allowPrivateMemory = allowPrivateMemory,
                situationContext = situationContext,
                onChunk = onChunk,
            )

            AiProviderId.GROQ -> callOpenAiCompatible(
                endpointUrl = "https://api.groq.com/openai/v1/chat/completions",
                apiKey = BuildConfig.GROQ_API_KEY,
                model = modelLabelFor(AiProviderId.GROQ),
                systemPrompt = geminiService.buildSystemPrompt(
                    language = language,
                    style = style,
                    personality = personality,
                    adultProfanityEnabled = adultProfanityEnabled,
                    userName = userName,
                    memories = memories,
                    allowPrivateMemory = allowPrivateMemory,
                    situationContext = situationContext,
                ),
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                onChunk = onChunk,
                maxTokens = maxTokensOverride ?: 1024,
            )

            AiProviderId.COMPATIBLE -> callOpenAiCompatible(
                endpointUrl = BuildConfig.COMPATIBLE_AI_BASE_URL,
                apiKey = BuildConfig.COMPATIBLE_AI_API_KEY,
                model = modelLabelFor(AiProviderId.COMPATIBLE),
                systemPrompt = geminiService.buildSystemPrompt(
                    language = language,
                    style = style,
                    personality = personality,
                    adultProfanityEnabled = adultProfanityEnabled,
                    userName = userName,
                    memories = memories,
                    allowPrivateMemory = allowPrivateMemory,
                    situationContext = situationContext,
                ),
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                onChunk = onChunk,
                maxTokens = maxTokensOverride ?: 1024,
            )

            AiProviderId.OPENAI -> callOpenAiCompatible(
                endpointUrl = "https://api.openai.com/v1/chat/completions",
                apiKey = BuildConfig.OPENAI_API_KEY,
                model = "gpt-4o-mini",
                systemPrompt = geminiService.buildSystemPrompt(
                    language = language,
                    style = style,
                    personality = personality,
                    adultProfanityEnabled = adultProfanityEnabled,
                    userName = userName,
                    memories = memories,
                    allowPrivateMemory = allowPrivateMemory,
                    situationContext = situationContext,
                ),
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                onChunk = onChunk,
                maxTokens = maxTokensOverride ?: 1024,
            )
        }
    }

    private suspend fun callOpenAiCompatible(
        endpointUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        onChunk: (String) -> Unit,
        maxTokens: Int = 1024,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!AiRoutingPolicy.isKeyPresent(apiKey)) {
                return@withContext Result.failure(
                    ProviderCallException(
                        status = AiProviderStatus.NOT_CONFIGURED,
                        httpCode = null,
                        userMessage = "API key is not configured.",
                        userMessageHi = "API कुंजी सेट नहीं है।",
                    )
                )
            }
            if (!endpointUrl.startsWith("https://")) {
                return@withContext Result.failure(
                    ProviderCallException(
                        status = AiProviderStatus.ERROR,
                        httpCode = null,
                        userMessage = "Provider endpoint must use HTTPS.",
                        userMessageHi = "प्रदाता एंडपॉइंट HTTPS होना चाहिए।",
                    )
                )
            }

            val messagesArray = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                historyMessages.takeLast(12).forEach { msg ->
                    put(
                        JSONObject()
                            .put("role", if (msg.fromUser) "user" else "assistant")
                            .put("content", msg.text)
                    )
                }
                put(JSONObject().put("role", "user").put("content", userPrompt))
            }

            val bodyJson = JSONObject()
                .put("model", model)
                .put("messages", messagesArray)
                .put("temperature", 0.7)
                .put("max_tokens", maxTokens)
                .toString()

            val request = Request.Builder()
                .url(endpointUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message")
                            ?: JSONObject(rawBody).optString("message")
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                    val classified = AiRoutingPolicy.classifyProviderError(response.code, errorDetail)
                    return@withContext Result.failure(
                        ProviderCallException(
                            status = classified.status,
                            httpCode = response.code,
                            userMessage = classified.messageEn,
                            userMessageHi = classified.messageHi,
                        )
                    )
                }
                val parsed = JSONObject(rawBody)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()

                if (parsed.isBlank()) {
                    Result.failure(
                        ProviderCallException(
                            status = AiProviderStatus.ERROR,
                            httpCode = response.code,
                            userMessage = "Provider returned an empty response.",
                            userMessageHi = "प्रदाता ने खाली उत्तर भेजा।",
                        )
                    )
                } else {
                    onChunk(parsed)
                    Result.success(parsed)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val classified = AiRoutingPolicy.classifyProviderError(
                httpCode = null,
                rawMessage = e.localizedMessage ?: "Network error contacting AI provider.",
            )
            Result.failure(
                ProviderCallException(
                    status = classified.status,
                    httpCode = null,
                    userMessage = classified.messageEn,
                    userMessageHi = classified.messageHi,
                    cause = e,
                )
            )
        }
    }
}
