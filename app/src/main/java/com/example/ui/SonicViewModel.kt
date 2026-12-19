package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AdaptivePersonaSnapshot
import com.example.ai.AdaptivePersonaStore
import com.example.ai.AiBrainRouter
import com.example.ai.AiPolicyStore
import com.example.ai.AiProviderInfo
import com.example.ai.AiProviderStatus
import com.example.ai.AmbientRecordingItem
import com.example.ai.AmbientRecordingStore
import com.example.ai.AmbientSettingsState
import com.example.ai.InterruptionPolicy
import com.example.ai.ProviderComparisonResult
import com.example.ai.SituationAssessment
import com.example.ai.SituationAwarenessEngine
import com.example.ai.VoiceTurnMetrics
import com.example.service.SonicServiceState
import com.example.assistant.AutoReplyEngine
import com.example.assistant.AutoReplyPreview
import com.example.assistant.ContactMatch
import com.example.assistant.PhoneAction
import com.example.assistant.PhoneActionController
import com.example.assistant.PhoneActionSensitivity
import com.example.data.AiMemory
import com.example.data.AiProviderId
import com.example.data.AppLanguage
import com.example.data.AutoReplyMode
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.MemoryCategory
import com.example.data.OrbState
import com.example.data.PersonalityMode
import com.example.data.ResponseStyle
import com.example.data.SecurityEvent
import com.example.data.SecurityEventType
import com.example.data.SonicRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.security.AntiSpoofVerdict
import com.example.security.CommandGuard
import com.example.security.CommandSensitivity
import com.example.security.LivenessChallengeManager
import com.example.security.PinManager
import com.example.security.PinVerifyResult
import com.example.security.SpeakerVerifier
import com.example.security.VerificationResult
import com.example.ui.components.LivenessDialogState
import com.example.ui.components.LivenessStage
import com.example.ui.components.PinDialogMode
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SonicViewModel"
private const val STOP_TIMEOUT_MS = 5000L
private const val OWNER_SESSION_TTL_MS = 5 * 60_000L

data class PendingPinRequest(
    val mode: PinDialogMode,
    val reason: String,
    val onConfirmed: () -> Unit,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SonicViewModel(
    private val repository: SonicRepository,
    private val aiBrainRouter: AiBrainRouter,
    private val aiPolicyStore: AiPolicyStore,
    private val adaptivePersonaStore: AdaptivePersonaStore,
    private val ambientRecordingStore: AmbientRecordingStore,
    private val pinManager: PinManager,
    private val speakerVerifier: SpeakerVerifier,
    private val autoReplyEngine: AutoReplyEngine,
    private val currentUserId: String,
    initialUser: FirebaseUser?,
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _memorySearchQuery = MutableStateFlow("")
    val memorySearchQuery: StateFlow<String> = _memorySearchQuery.asStateFlow()

    private val _activeLanguageOverride = MutableStateFlow<AppLanguage?>(null)

    // Security & speaker verification state
    private val _lastVerification = MutableStateFlow<VerificationResult?>(null)
    val lastVerification: StateFlow<VerificationResult?> = _lastVerification.asStateFlow()

    private val _isVerifyingSpeaker = MutableStateFlow(false)
    val isVerifyingSpeaker: StateFlow<Boolean> = _isVerifyingSpeaker.asStateFlow()

    private val _isEnrollingSpeaker = MutableStateFlow(false)
    val isEnrollingSpeaker: StateFlow<Boolean> = _isEnrollingSpeaker.asStateFlow()

    private val _enrollmentProgress = MutableStateFlow(0)
    val enrollmentProgress: StateFlow<Int> = _enrollmentProgress.asStateFlow()

    private val _enrollmentMessage = MutableStateFlow<String?>(null)
    val enrollmentMessage: StateFlow<String?> = _enrollmentMessage.asStateFlow()

    private val _blockedCommandBanner = MutableStateFlow<String?>(null)
    val blockedCommandBanner: StateFlow<String?> = _blockedCommandBanner.asStateFlow()

    private val _pendingPinRequest = MutableStateFlow<PendingPinRequest?>(null)
    val pendingPinRequest: StateFlow<PendingPinRequest?> = _pendingPinRequest.asStateFlow()

    private val _pendingPhoneAction = MutableStateFlow<PhoneAction?>(null)
    val pendingPhoneAction: StateFlow<PhoneAction?> = _pendingPhoneAction.asStateFlow()

    private val _pendingContactCandidates = MutableStateFlow<List<ContactMatch>>(emptyList())
    val pendingContactCandidates: StateFlow<List<ContactMatch>> = _pendingContactCandidates.asStateFlow()

    private val _localPinSet = MutableStateFlow(pinManager.isPinSet())
    val localPinSet: StateFlow<Boolean> = _localPinSet.asStateFlow()

    private val _localVoiceEnrolled = MutableStateFlow(speakerVerifier.isEnrolled())
    val localVoiceEnrolled: StateFlow<Boolean> = _localVoiceEnrolled.asStateFlow()

    val supportsUnprocessedMic: Boolean = speakerVerifier.supportsUnprocessedAudioSource()

    private val challengeManager = LivenessChallengeManager()

    private val _livenessDialogState = MutableStateFlow<LivenessDialogState?>(null)
    val livenessDialogState: StateFlow<LivenessDialogState?> = _livenessDialogState.asStateFlow()

    private val _ownerSessionExpiresAtMs = MutableStateFlow(0L)
    val ownerSessionExpiresAtMs: StateFlow<Long> = _ownerSessionExpiresAtMs.asStateFlow()

    private val _ownerUnlockMethod = MutableStateFlow<String?>(null)
    val ownerUnlockMethod: StateFlow<String?> = _ownerUnlockMethod.asStateFlow()

    private val _isReEnrollAuthorized = MutableStateFlow(false)
    private var pendingAfterLivenessAction: (() -> Unit)? = null

    // Multi-AI Brain & Comparison state
    val providerStatuses: StateFlow<List<AiProviderInfo>> = aiBrainRouter.providerStates
    val allowPaidFallback: StateFlow<Boolean> = aiPolicyStore.allowPaidFallback

    // Adaptive Personality & Situation Awareness state (device-only)
    val adaptiveState: StateFlow<AdaptivePersonaSnapshot> = adaptivePersonaStore.state

    // Ambient Listening & Consent-Gated Local Recording state (device-only, zero cloud upload)
    val ambientSettings: StateFlow<AmbientSettingsState> = ambientRecordingStore.settings
    val ambientRecordings: StateFlow<List<AmbientRecordingItem>> = ambientRecordingStore.recordings

    private val _lastAssessment = MutableStateFlow<SituationAssessment?>(null)
    val lastAssessment: StateFlow<SituationAssessment?> = _lastAssessment.asStateFlow()

    private val _lastEffectiveMode = MutableStateFlow(PersonalityMode.FRIENDLY)
    val lastEffectiveMode: StateFlow<PersonalityMode> = _lastEffectiveMode.asStateFlow()

    private val _feedbackGivenForLastTurn = MutableStateFlow(false)
    val feedbackGivenForLastTurn: StateFlow<Boolean> = _feedbackGivenForLastTurn.asStateFlow()

    private val _testingProviderId = MutableStateFlow<AiProviderId?>(null)
    val testingProviderId: StateFlow<AiProviderId?> = _testingProviderId.asStateFlow()

    private val _lastUsedProvider = MutableStateFlow(AiProviderId.GEMINI)
    val lastUsedProvider: StateFlow<AiProviderId> = _lastUsedProvider.asStateFlow()

    private val _showCompareDialog = MutableStateFlow(false)
    val showCompareDialog: StateFlow<Boolean> = _showCompareDialog.asStateFlow()

    private val _comparePrompt = MutableStateFlow("")
    val comparePrompt: StateFlow<String> = _comparePrompt.asStateFlow()

    private val _isComparing = MutableStateFlow(false)
    val isComparing: StateFlow<Boolean> = _isComparing.asStateFlow()

    private val _comparisonResults = MutableStateFlow<List<ProviderComparisonResult>>(emptyList())
    val comparisonResults: StateFlow<List<ProviderComparisonResult>> = _comparisonResults.asStateFlow()

    // Auto-reply privacy shield preview state
    private val _autoReplyPreview = MutableStateFlow<AutoReplyPreview?>(null)
    val autoReplyPreview: StateFlow<AutoReplyPreview?> = _autoReplyPreview.asStateFlow()

    private val _isAutoReplyLoading = MutableStateFlow(false)
    val isAutoReplyLoading: StateFlow<Boolean> = _isAutoReplyLoading.asStateFlow()

    private var generationJob: Job? = null

    val userProfile: StateFlow<UserProfile> = repository.observeProfile(currentUserId)
        .map { profile ->
            profile ?: UserProfile(
                userId = currentUserId,
                displayName = initialUser?.displayName?.takeIf { it.isNotBlank() } ?: "Explorer",
                email = initialUser?.email.orEmpty(),
                photoUrl = initialUser?.photoUrl?.toString().orEmpty(),
            )
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observation error", fsError ?: error)
            emit(
                UserProfile(
                    userId = currentUserId,
                    displayName = initialUser?.displayName?.takeIf { it.isNotBlank() } ?: "Explorer",
                    email = initialUser?.email.orEmpty(),
                    photoUrl = initialUser?.photoUrl?.toString().orEmpty(),
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserProfile(
                userId = currentUserId,
                displayName = initialUser?.displayName?.takeIf { it.isNotBlank() } ?: "Explorer",
                email = initialUser?.email.orEmpty(),
                photoUrl = initialUser?.photoUrl?.toString().orEmpty(),
            ),
        )

    val activeLanguage: StateFlow<AppLanguage> = combine(
        userProfile,
        _activeLanguageOverride,
    ) { profile, override ->
        override ?: profile.languageEnum
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AppLanguage.AUTO,
    )

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load chat history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val filteredConversations: StateFlow<UiState<List<Conversation>>> = combine(
        conversationsState,
        _searchQuery,
    ) { state, query ->
        when (state) {
            is UiState.Success -> {
                val trimmed = query.trim().lowercase()
                if (trimmed.isEmpty()) state
                else UiState.Success(
                    state.data.filter {
                        it.title.lowercase().contains(trimmed) ||
                            it.preview.lowercase().contains(trimmed)
                    }
                )
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
    )

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(currentUserId, convId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Messages observation error", fsError ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList(),
        )

    val memoriesState: StateFlow<UiState<List<AiMemory>>> =
        repository.observeMemories(currentUserId)
            .map<List<AiMemory>, UiState<List<AiMemory>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).localizedMessage ?: "Failed to load AI memories."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val filteredMemories: StateFlow<UiState<List<AiMemory>>> = combine(
        memoriesState,
        _memorySearchQuery,
    ) { state, query ->
        when (state) {
            is UiState.Success -> {
                val trimmed = query.trim().lowercase()
                if (trimmed.isEmpty()) state
                else UiState.Success(
                    state.data.filter {
                        it.content.lowercase().contains(trimmed) ||
                            it.category.lowercase().contains(trimmed)
                    }
                )
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
    )

    val securityEvents: StateFlow<List<SecurityEvent>> =
        repository.observeSecurityEvents(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Security events observation error", fsError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList(),
            )

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(
                displayName = initialUser?.displayName,
                email = initialUser?.email,
                photoUrl = initialUser?.photoUrl?.toString(),
            ).onFailure { e ->
                Log.w(TAG, "Profile initialization warning: ${e.message}")
            }
            repository.updateProfilePreferences(
                pinEnabled = pinManager.isPinSet(),
                voiceEnrolled = speakerVerifier.isEnrolled(),
                voiceSampleCount = speakerVerifier.getEnrolledSampleCount().toLong(),
            )
        }
    }

    fun clearChatError() { _chatError.value = null }
    fun clearToast() { _statusToast.value = null }
    fun clearBlockedBanner() { _blockedCommandBanner.value = null }
    fun showToast(message: String) { _statusToast.value = message }
    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun updateMemorySearchQuery(query: String) { _memorySearchQuery.value = query }
    fun dismissPhoneActionDialog() {
        _pendingPhoneAction.value = null
        _pendingContactCandidates.value = emptyList()
    }
    fun dismissCompareDialog() { _showCompareDialog.value = false }

    fun startNewChat() {
        generationJob?.cancel()
        _isGenerating.value = false
        _streamingReply.value = null
        _chatError.value = null
        _blockedCommandBanner.value = null
        _activeConversationId.value = null
    }

    fun openConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        generationJob?.cancel()
        _isGenerating.value = false
        _streamingReply.value = null
        _chatError.value = null
        _activeConversationId.value = conversationId
    }

    // --- Language, Style, Personality, Voice Preferences ---

    fun cycleLanguage() {
        val next = when (activeLanguage.value) {
            AppLanguage.AUTO -> AppLanguage.EN
            AppLanguage.EN -> AppLanguage.HI
            AppLanguage.HI -> AppLanguage.AUTO
        }
        setLanguage(next)
    }

    fun setLanguage(language: AppLanguage) {
        _activeLanguageOverride.value = language
        viewModelScope.launch {
            repository.updateProfilePreferences(preferredLanguage = language)
                .onFailure { _statusToast.value = "Could not sync language preference." }
        }
    }

    fun updateDisplayName(name: String) {
        val trimmed = name.trim().take(60)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateProfilePreferences(displayName = trimmed)
                .onSuccess { _statusToast.value = "Profile updated" }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Failed to update name." }
        }
    }

    fun updateResponseStyle(style: ResponseStyle) {
        viewModelScope.launch {
            repository.updateProfilePreferences(responseStyle = style)
        }
    }

    fun updatePersonalityMode(personality: PersonalityMode) {
        // Manual selection sets explicit override and turns auto-adapt off so owner always has final control.
        adaptivePersonaStore.setAutoAdaptEnabled(false)
        _lastEffectiveMode.value = personality
        viewModelScope.launch {
            repository.updateProfilePreferences(personalityMode = personality)
                .onSuccess {
                    _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
                        "मैनुअल मोड: ${personality.labelHi}"
                    } else {
                        "Manual mode: ${personality.label}"
                    }
                }
        }
    }

    // --- Adaptive Personality & Situation Awareness Controls ---

    fun setAutoAdaptEnabled(enabled: Boolean) {
        adaptivePersonaStore.setAutoAdaptEnabled(enabled)
        _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
            if (enabled) "ऑटो पर्सनैलिटी और स्थिति समझ चालू" else "मैनुअल पर्सनैलिटी मोड"
        } else {
            if (enabled) "Auto personality & situation awareness ON" else "Manual personality mode"
        }
    }

    fun setUseRecentContext(enabled: Boolean) {
        adaptivePersonaStore.setUseRecentContext(enabled)
    }

    fun setUseActiveVoiceCues(enabled: Boolean) {
        adaptivePersonaStore.setUseActiveVoiceCues(enabled)
    }

    fun approveLastPersonaDecision() {
        val assessment = _lastAssessment.value ?: return
        val mode = _lastEffectiveMode.value
        adaptivePersonaStore.approveModeDecision(mode, assessment.tone)
        _feedbackGivenForLastTurn.value = true
        _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
            "सीखा गया: ${mode.labelHi} पसंद आया"
        } else {
            "Learned: Liked ${mode.label} for this moment"
        }
    }

    fun correctLastPersonaDecision(preferredMode: PersonalityMode) {
        val assessment = _lastAssessment.value ?: return
        val previous = _lastEffectiveMode.value
        adaptivePersonaStore.correctModeDecision(previous, preferredMode, assessment.tone)
        _lastEffectiveMode.value = preferredMode
        _feedbackGivenForLastTurn.value = true
        _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
            "अपडेट: आगे से ${preferredMode.labelHi} को प्राथमिकता"
        } else {
            "Learned: Will favor ${preferredMode.label} in similar moments"
        }
    }

    fun resetAdaptiveLearning() {
        adaptivePersonaStore.resetLearnedData()
        _lastAssessment.value = null
        _feedbackGivenForLastTurn.value = false
        _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
            "सीखी गई पर्सनैलिटी प्राथमिकताएँ रीसेट हो गईं"
        } else {
            "Adaptive personality preferences cleared"
        }
    }

    // --- Ambient Listening & Consent-Gated Local Recording Controls ---

    fun setInterruptionPolicy(policy: InterruptionPolicy) {
        ambientRecordingStore.setInterruptionPolicy(policy)
        _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
            "सूचना नीति: ${policy.labelHi}"
        } else {
            "Interruption policy: ${policy.labelEn}"
        }
    }

    fun setAutoAdaptFromAmbient(enabled: Boolean) {
        ambientRecordingStore.setAutoAdaptFromAmbient(enabled)
    }

    fun confirmRecordingConsent(confirmed: Boolean) {
        ambientRecordingStore.setRecordingConsentConfirmed(confirmed)
    }

    fun refreshAmbientRecordings() {
        ambientRecordingStore.refreshRecordings()
    }

    fun deleteAmbientRecordingGuarded(fileName: String) {
        val doDelete = {
            val ok = ambientRecordingStore.deleteRecording(fileName)
            _statusToast.value = if (ok) {
                if (activeLanguage.value == AppLanguage.HI) "रिकॉर्डिंग हटाई गई" else "Local recording deleted"
            } else {
                if (activeLanguage.value == AppLanguage.HI) "रिकॉर्डिंग नहीं मिल सकी" else "Could not delete recording"
            }
        }
        if (pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Confirm owner PIN to delete this local recording.",
                onConfirmed = doDelete,
            )
        } else {
            doDelete()
        }
    }

    fun deleteAllAmbientRecordingsGuarded() {
        val doDeleteAll = {
            val count = ambientRecordingStore.deleteAllRecordings()
            _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
                "$count रिकॉर्डिंग हटाई गईं"
            } else {
                "Deleted $count local recording(s)"
            }
        }
        if (pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Confirm owner PIN to delete all local ambient recordings.",
                onConfirmed = doDeleteAll,
            )
        } else {
            doDeleteAll()
        }
    }

    fun updateAdultProfanityEnabled(enabled: Boolean) {
        if (enabled && pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Confirm owner PIN to enable optional adult wit in Full Savage mode.",
                onConfirmed = {
                    viewModelScope.launch {
                        repository.updateProfilePreferences(adultProfanityEnabled = true)
                    }
                },
            )
            return
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(adultProfanityEnabled = enabled)
        }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(autoSpeak = enabled)
        }
    }

    fun updateContinuousVoiceMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                continuousVoiceMode = enabled,
                autoSpeak = if (enabled) true else null,
            )
            _statusToast.value = if (enabled) "Hands-free voice loop enabled" else "Hands-free voice loop disabled"
        }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch {
            repository.updateProfilePreferences(speechRate = rate.toDouble().coerceIn(0.5, 2.0))
        }
    }

    fun updateOrbPulse(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(orbPulseEnabled = enabled)
        }
    }

    // --- Multi-AI Brain Preferences, Paid Consent & Comparison ---

    fun updatePreferredAiProvider(provider: AiProviderId) {
        val isHi = activeLanguage.value == AppLanguage.HI
        if (aiBrainRouter.isPaidProvider(provider) && !aiPolicyStore.isPaidFallbackAllowed()) {
            _statusToast.value = if (isHi) {
                "${provider.displayNameHi} पेड API है। पहले 'पेड API अनुमति' चालू करें।"
            } else {
                "${provider.displayName} is a Paid API. Enable Paid API approval in Settings first."
            }
            return
        }
        if (!aiBrainRouter.isProviderConfigured(provider)) {
            _statusToast.value = if (isHi) {
                "${provider.displayNameHi} सेट नहीं है। AI Studio Secrets में इसकी कुंजी जोड़ें।"
            } else {
                "${provider.displayName} is not configured yet. Add its key in AI Studio Secrets."
            }
        } else {
            _statusToast.value = if (isHi) {
                "प्राथमिक AI: ${provider.displayNameHi}"
            } else {
                "Primary AI: ${provider.displayName}"
            }
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(preferredAiProvider = provider)
        }
    }

    fun setAllowPaidFallback(allowed: Boolean) {
        val isHi = activeLanguage.value == AppLanguage.HI
        if (allowed && pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = if (isHi) {
                    "पेड API (जैसे OpenAI) के उपयोग की अनुमति देने के लिए ओनर PIN दर्ज करें।"
                } else {
                    "Confirm Owner PIN to allow Paid API providers (such as OpenAI)."
                },
                onConfirmed = {
                    aiPolicyStore.setPaidFallbackAllowed(true)
                    _statusToast.value = if (isHi) {
                        "पेड API अनुमति चालू की गई"
                    } else {
                        "Paid API access approved on this device"
                    }
                },
            )
            return
        }
        aiPolicyStore.setPaidFallbackAllowed(allowed)
        // If turning OFF paid approval while a paid provider is selected, safely fall back to free Gemini.
        if (!allowed && aiBrainRouter.isPaidProvider(userProfile.value.aiProviderEnum)) {
            viewModelScope.launch {
                repository.updateProfilePreferences(preferredAiProvider = AiProviderId.GEMINI)
            }
        }
        _statusToast.value = if (allowed) {
            if (isHi) "पेड API अनुमति चालू की गई" else "Paid API access approved on this device"
        } else {
            if (isHi) "पेड API सुरक्षित रूप से लॉक — केवल फ्री प्रदाता" else "Paid API locked — free providers only"
        }
    }

    fun testProviderConnection(provider: AiProviderId) {
        if (_testingProviderId.value != null) return
        val isHi = activeLanguage.value == AppLanguage.HI
        if (aiBrainRouter.isPaidProvider(provider) && !aiPolicyStore.isPaidFallbackAllowed()) {
            _statusToast.value = if (isHi) {
                "पेड API परीक्षण रोका गया — पहले अनुमति चालू करें।"
            } else {
                "Paid API test blocked — approve Paid API access first."
            }
            return
        }
        viewModelScope.launch {
            _testingProviderId.value = provider
            val updated = aiBrainRouter.testProviderConnection(
                provider = provider,
                allowPaidFallback = aiPolicyStore.isPaidFallbackAllowed(),
                language = activeLanguage.value,
            )
            _testingProviderId.value = null
            _statusToast.value = when (updated.status) {
                AiProviderStatus.CONNECTED -> if (isHi) {
                    "${provider.shortLabel} लाइव है (${updated.lastLatencyMs}ms)"
                } else {
                    "${provider.shortLabel} is live (${updated.lastLatencyMs}ms)"
                }
                else -> "${provider.shortLabel}: ${updated.status.label}${updated.lastError?.let { " — ${it.take(60)}" }.orEmpty()}"
            }
        }
    }

    fun updateAutoFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(autoFallbackEnabled = enabled)
        }
    }

    fun updateCompareModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(compareModeEnabled = enabled)
        }
    }

    fun comparePromptAcrossProviders(rawPrompt: String) {
        val clean = rawPrompt.trim().ifBlank {
            activeMessages.value.lastOrNull { it.fromUser }?.text.orEmpty()
        }
        if (clean.isBlank()) {
            _statusToast.value = if (activeLanguage.value == AppLanguage.HI) {
                "तुलना के लिए पहले कोई संदेश लिखें या भेजें।"
            } else {
                "Send or type a prompt first to compare AI providers."
            }
            return
        }
        val profile = userProfile.value
        val language = activeLanguage.value
        val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val speakerLockActive = profile.speakerLockEnabled && _localVoiceEnrolled.value
        val allowMemory = !speakerLockActive || isOwnerSessionUnlocked()

        _comparePrompt.value = clean
        _showCompareDialog.value = true
        _isComparing.value = true
        _comparisonResults.value = emptyList()

        viewModelScope.launch {
            val results = aiBrainRouter.compareResponses(
                allowPaidFallback = aiPolicyStore.isPaidFallbackAllowed(),
                historyMessages = activeMessages.value,
                userPrompt = clean,
                language = language,
                style = profile.styleEnum,
                personality = profile.personalityEnum,
                adultProfanityEnabled = profile.adultProfanityEnabled,
                userName = profile.displayName,
                memories = memories,
                allowPrivateMemory = allowMemory,
            )
            _comparisonResults.value = results
            _isComparing.value = false
        }
    }

    // --- PIN Management ---

    fun getPinLockoutSecondsRemaining(): Long = pinManager.getLockoutSecondsRemaining()

    fun requestPinAction(mode: PinDialogMode, reason: String, onConfirmed: () -> Unit) {
        _pendingPinRequest.value = PendingPinRequest(mode, reason, onConfirmed)
    }

    fun dismissPinDialog() {
        _pendingPinRequest.value = null
    }

    fun verifyPin(candidate: String): PinVerifyResult {
        val result = pinManager.verifyPin(candidate)
        viewModelScope.launch {
            when (result) {
                is PinVerifyResult.Verified -> repository.logSecurityEvent(
                    SecurityEventType.PIN_VERIFIED,
                    "PIN confirmed for protected action",
                    blocked = false,
                )
                is PinVerifyResult.Invalid -> repository.logSecurityEvent(
                    SecurityEventType.PIN_FAILED,
                    "Incorrect PIN attempt (${result.attemptsRemaining} left)",
                    blocked = true,
                )
                is PinVerifyResult.LockedOut -> repository.logSecurityEvent(
                    SecurityEventType.PIN_FAILED,
                    "PIN locked out (${result.secondsRemaining}s cooldown)",
                    blocked = true,
                )
            }
        }
        return result
    }

    fun setupPin(pin: String): Boolean {
        val ok = pinManager.setPin(pin)
        if (ok) {
            _localPinSet.value = true
            viewModelScope.launch {
                repository.updateProfilePreferences(pinEnabled = true)
                repository.logSecurityEvent(
                    SecurityEventType.PIN_VERIFIED,
                    "Security PIN enabled on this device",
                    blocked = false,
                )
            }
            _statusToast.value = "Security PIN enabled"
        }
        return ok
    }

    fun disablePinAfterVerification() {
        pinManager.clearPin()
        _localPinSet.value = false
        viewModelScope.launch {
            repository.updateProfilePreferences(pinEnabled = false)
            _statusToast.value = "Security PIN disabled"
        }
    }

    private fun runWithPinGuard(reason: String, action: () -> Unit) {
        if (pinManager.isPinSet()) {
            requestPinAction(PinDialogMode.VERIFY, reason, action)
        } else {
            action()
        }
    }

    // --- Owner Session, Speaker Verification & Anti-Spoofing ---

    fun isOwnerSessionUnlocked(nowMs: Long = System.currentTimeMillis()): Boolean {
        return nowMs < _ownerSessionExpiresAtMs.value
    }

    fun getOwnerSessionSecondsRemaining(nowMs: Long = System.currentTimeMillis()): Long {
        val left = _ownerSessionExpiresAtMs.value - nowMs
        return if (left > 0L) (left + 999L) / 1000L else 0L
    }

    private fun grantOwnerSession(method: String) {
        _ownerSessionExpiresAtMs.value = System.currentTimeMillis() + OWNER_SESSION_TTL_MS
        _ownerUnlockMethod.value = method
        _blockedCommandBanner.value = null
    }

    fun lockOwnerSession(reason: String? = null) {
        _ownerSessionExpiresAtMs.value = 0L
        _ownerUnlockMethod.value = null
        _isReEnrollAuthorized.value = false
        if (!reason.isNullOrBlank()) {
            _statusToast.value = reason
        }
    }

    fun updateSpeakerLockEnabled(enabled: Boolean) {
        if (!enabled) {
            if (pinManager.isPinSet()) {
                requestPinAction(
                    mode = PinDialogMode.VERIFY,
                    reason = "Enter Owner PIN to turn off Speaker Verification Lock",
                    onConfirmed = {
                        viewModelScope.launch {
                            repository.updateProfilePreferences(speakerLockEnabled = false)
                        }
                    },
                )
            } else if (_localVoiceEnrolled.value && !isOwnerSessionUnlocked()) {
                startLivenessVerification(
                    onPassed = {
                        viewModelScope.launch {
                            repository.updateProfilePreferences(speakerLockEnabled = false)
                        }
                    }
                )
            } else {
                viewModelScope.launch {
                    repository.updateProfilePreferences(speakerLockEnabled = false)
                }
            }
            return
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(speakerLockEnabled = enabled)
        }
    }

    fun updateAntiSpoofEnabled(enabled: Boolean) {
        if (!enabled && pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Enter Owner PIN to disable anti-spoofing protection",
                onConfirmed = {
                    viewModelScope.launch {
                        repository.updateProfilePreferences(antiSpoofEnabled = false)
                    }
                },
            )
            return
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(antiSpoofEnabled = enabled)
        }
    }

    fun updateGuestPublicAllowed(allowed: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(guestPublicAllowed = allowed)
        }
    }

    fun updateVoiceThreshold(threshold: Float) {
        viewModelScope.launch {
            repository.updateProfilePreferences(voiceThreshold = threshold.toDouble().coerceIn(0.65, 0.95))
        }
    }

    fun captureEnrollmentSample() {
        if (_isEnrollingSpeaker.value) return

        // Never let an unknown speaker overwrite or replace an already-enrolled owner voiceprint!
        if (speakerVerifier.isEnrolled() && !_isReEnrollAuthorized.value) {
            if (pinManager.isPinSet()) {
                requestPinAction(
                    mode = PinDialogMode.VERIFY,
                    reason = "Verify Owner PIN before replacing the enrolled voiceprint",
                    onConfirmed = {
                        _isReEnrollAuthorized.value = true
                        speakerVerifier.resetPendingEnrollment()
                        _enrollmentProgress.value = 0
                        _enrollmentMessage.value = "PIN verified. Record 3 fresh live owner samples."
                        _statusToast.value = "Re-enrollment unlocked for this session"
                    },
                )
            } else if (isOwnerSessionUnlocked()) {
                _isReEnrollAuthorized.value = true
                speakerVerifier.resetPendingEnrollment()
                _enrollmentProgress.value = 0
                _enrollmentMessage.value = "Owner verified. Record 3 fresh live samples (set a PIN as backup!)."
            } else {
                startLivenessVerification(
                    onPassed = {
                        _isReEnrollAuthorized.value = true
                        speakerVerifier.resetPendingEnrollment()
                        _enrollmentProgress.value = 0
                        _enrollmentMessage.value = "Owner verified. Record 3 fresh live samples (set a PIN as backup!)."
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _isEnrollingSpeaker.value = true
            _enrollmentMessage.value = "Recording live sample (~3s)... speak clearly away from speakers"
            val result = speakerVerifier.recordAndAddEnrollmentSample()
            _isEnrollingSpeaker.value = false
            if (result.success) {
                val nowEnrolled = speakerVerifier.isEnrolled()
                _localVoiceEnrolled.value = nowEnrolled
                _enrollmentProgress.value = if (nowEnrolled) 3 else result.sampleCount
                if (nowEnrolled) {
                    _isReEnrollAuthorized.value = false
                    val note = result.qualityNote?.let { " ($it)" }.orEmpty()
                    _enrollmentMessage.value = "Owner voiceprint enrolled locally$note."
                    repository.updateProfilePreferences(
                        voiceEnrolled = true,
                        voiceSampleCount = result.sampleCount.toLong(),
                        speakerLockEnabled = true,
                        antiSpoofEnabled = true,
                    )
                    repository.logSecurityEvent(
                        SecurityEventType.SPEAKER_VERIFIED,
                        "Owner voiceprint enrolled (${result.sampleCount} live samples)",
                        blocked = false,
                    )
                    grantOwnerSession("Enrolled Live")
                    _statusToast.value = if (pinManager.isPinSet()) {
                        "Voiceprint enrolled"
                    } else {
                        "Voiceprint enrolled — set an Owner PIN as backup"
                    }
                } else {
                    val note = result.qualityNote?.let { " • $it" }.orEmpty()
                    _enrollmentMessage.value = "Sample ${result.sampleCount}/3 saved$note. Record next sample."
                }
            } else {
                _enrollmentMessage.value = result.errorMessage ?: "Sample could not be captured."
            }
        }
    }

    // --- Two-Factor Live Voice Liveness Challenge Flow ---

    fun startLivenessVerification(onPassed: (() -> Unit)? = null) {
        if (!speakerVerifier.isEnrolled()) {
            _statusToast.value = "Enroll your owner voiceprint first."
            return
        }
        pendingAfterLivenessAction = onPassed
        val challenge = challengeManager.issueChallenge(activeLanguage.value)
        _livenessDialogState.value = LivenessDialogState(
            challenge = challenge,
            stage = LivenessStage.SPEAK_CHALLENGE,
            statusMessage = null,
            result = null,
        )
    }

    fun refreshLivenessChallenge() {
        val challenge = challengeManager.issueChallenge(activeLanguage.value)
        _livenessDialogState.value = LivenessDialogState(
            challenge = challenge,
            stage = LivenessStage.SPEAK_CHALLENGE,
            transcript = "",
            statusMessage = null,
            result = null,
        )
    }

    fun onChallengeSpeechStarted() {
        val cur = _livenessDialogState.value ?: return
        _livenessDialogState.value = cur.copy(
            stage = LivenessStage.LISTENING_STT,
            transcript = "",
            statusMessage = null,
        )
    }

    fun onChallengeSpeechError(message: String) {
        val cur = _livenessDialogState.value ?: return
        _livenessDialogState.value = cur.copy(
            stage = LivenessStage.SPEAK_CHALLENGE,
            statusMessage = message,
        )
    }

    fun onChallengeTranscriptReceived(transcript: String) {
        val cur = _livenessDialogState.value ?: return
        val eval = challengeManager.evaluateTranscript(transcript, cur.challenge)
        if (!eval.matched) {
            lockOwnerSession()
            val failResult = VerificationResult(
                verified = false,
                score = 0f,
                threshold = userProfile.value.voiceThreshold.toFloat().coerceIn(0.65f, 0.95f),
                voicedFrames = 0,
                verdict = AntiSpoofVerdict.REJECT_CHALLENGE_MISMATCH,
                usedUnprocessedMic = supportsUnprocessedMic,
                challengeMatched = false,
                spoofReason = eval.reason,
                flags = listOf(eval.reason),
            )
            _lastVerification.value = failResult
            _livenessDialogState.value = cur.copy(
                stage = LivenessStage.RESULT,
                transcript = transcript,
                statusMessage = eval.reason,
                result = failResult,
            )
            viewModelScope.launch {
                repository.logSecurityEvent(
                    SecurityEventType.SPEAKER_REJECTED,
                    "Challenge mismatch: ${eval.reason}",
                    blocked = true,
                )
            }
            return
        }

        // Single-use challenge matched — consume nonce immediately and run raw PCM voiceprint + anti-replay DSP
        challengeManager.consumeActiveChallenge()
        _livenessDialogState.value = cur.copy(
            stage = LivenessStage.CAPTURING_PCM,
            transcript = transcript,
            statusMessage = "Challenge matched! Now repeat \"${cur.challenge.confirmCue}\" live...",
        )
        runLivePcmVerification(challengeMatched = true)
    }

    private fun runLivePcmVerification(challengeMatched: Boolean) {
        if (_isVerifyingSpeaker.value) return
        viewModelScope.launch {
            _isVerifyingSpeaker.value = true
            val profile = userProfile.value
            val threshold = profile.voiceThreshold.toFloat().coerceIn(0.65f, 0.95f)
            val result = speakerVerifier.verifyLiveSpeaker(
                threshold = threshold,
                antiSpoofEnabled = profile.antiSpoofEnabled,
                challengeMatched = challengeMatched,
                requireChallengePass = true,
                durationMs = 2700,
            )
            _lastVerification.value = result
            _isVerifyingSpeaker.value = false

            val currentDialog = _livenessDialogState.value
            if (result.verified && result.verdict.isPass) {
                grantOwnerSession("Live Voice + Challenge")
                if (currentDialog != null) {
                    _livenessDialogState.value = currentDialog.copy(
                        stage = LivenessStage.RESULT,
                        statusMessage = "Owner mode unlocked for 5 minutes.",
                        result = result,
                    )
                }
                repository.logSecurityEvent(
                    SecurityEventType.SPEAKER_VERIFIED,
                    "Live voice + challenge verified (${(result.score * 100).toInt()}%, live ${(result.livenessScore * 100).toInt()}%)",
                    blocked = false,
                )
                pendingAfterLivenessAction?.invoke()
                pendingAfterLivenessAction = null
            } else {
                // Fail-closed: immediately lock owner mode on any rejection or uncertainty
                lockOwnerSession()
                if (currentDialog != null) {
                    _livenessDialogState.value = currentDialog.copy(
                        stage = LivenessStage.RESULT,
                        statusMessage = result.errorMessage ?: result.spoofReason ?: result.verdict.label,
                        result = result,
                    )
                }
                repository.logSecurityEvent(
                    SecurityEventType.SPEAKER_REJECTED,
                    "${result.verdict.label} (${(result.score * 100).toInt()}%, replay ${(result.replayRisk * 100).toInt()}%)",
                    blocked = true,
                )
            }
        }
    }

    fun dismissLivenessDialog() {
        challengeManager.clearActiveChallenge()
        _livenessDialogState.value = null
        pendingAfterLivenessAction = null
    }

    fun usePinFallbackFromLiveness() {
        val afterAction = pendingAfterLivenessAction
        challengeManager.clearActiveChallenge()
        _livenessDialogState.value = null
        pendingAfterLivenessAction = null
        requestPinAction(
            mode = PinDialogMode.VERIFY,
            reason = "Enter Owner PIN to unlock owner mode",
            onConfirmed = {
                grantOwnerSession("Owner PIN")
                afterAction?.invoke()
                _statusToast.value = "Owner mode unlocked via PIN (5 min)"
            },
        )
    }

    fun unlockOwnerWithPin() {
        if (!pinManager.isPinSet()) {
            _statusToast.value = "Set an Owner PIN first in Security."
            return
        }
        requestPinAction(
            mode = PinDialogMode.VERIFY,
            reason = "Enter Owner PIN to unlock owner mode",
            onConfirmed = {
                grantOwnerSession("Owner PIN")
                _statusToast.value = "Owner mode unlocked via PIN (5 min)"
            },
        )
    }

    fun verifyOwnerVoiceNow() {
        startLivenessVerification()
    }

    fun resetVoiceprintGuarded() {
        if (!speakerVerifier.isEnrolled()) return
        if (pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Enter Owner PIN to reset owner voiceprint",
                onConfirmed = { performClearVoiceprint() },
            )
        } else if (isOwnerSessionUnlocked()) {
            performClearVoiceprint()
        } else {
            startLivenessVerification(onPassed = { performClearVoiceprint() })
        }
    }

    private fun performClearVoiceprint() {
        speakerVerifier.clearVoiceprint()
        _localVoiceEnrolled.value = false
        _enrollmentProgress.value = 0
        _lastVerification.value = null
        _enrollmentMessage.value = null
        lockOwnerSession()
        viewModelScope.launch {
            repository.updateProfilePreferences(
                voiceEnrolled = false,
                voiceSampleCount = 0L,
                speakerLockEnabled = false,
            )
            _statusToast.value = "Voiceprint & replay history cleared"
        }
    }

    // --- Auto-Reply & Privacy Shield ---

    fun updateAutoReplyMode(mode: AutoReplyMode) {
        viewModelScope.launch { repository.updateProfilePreferences(autoReplyMode = mode) }
    }

    fun updateAutoReplyPrivacyStrict(enabled: Boolean) {
        viewModelScope.launch { repository.updateProfilePreferences(autoReplyPrivacyStrict = enabled) }
    }

    fun testAutoReply(incomingText: String) {
        val clean = incomingText.trim()
        if (clean.isEmpty() || _isAutoReplyLoading.value) return
        val profile = userProfile.value
        val lang = activeLanguage.value
        viewModelScope.launch {
            _isAutoReplyLoading.value = true
            val result = autoReplyEngine.generateProtectedReply(
                incomingMessage = clean,
                mode = profile.autoReplyEnum,
                privacyStrict = profile.autoReplyPrivacyStrict,
                language = lang,
                personality = profile.personalityEnum,
            )
            _isAutoReplyLoading.value = false
            result.onSuccess { preview ->
                _autoReplyPreview.value = preview
                if (preview.redactedItems.isNotEmpty()) {
                    repository.logSecurityEvent(
                        SecurityEventType.AUTO_REPLY_FILTERED,
                        "Redacted ${preview.redactedItems.joinToString(", ")} in auto-reply",
                        blocked = true,
                    )
                }
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Auto-reply test failed."
            }
        }
    }

    // --- Wake-Word Background Assistant ---

    fun updateWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateProfilePreferences(wakeWordEnabled = enabled) }
    }

    fun updateWakePhrase(phrase: String) {
        val clean = phrase.trim().take(40)
        if (clean.isEmpty()) return
        viewModelScope.launch { repository.updateProfilePreferences(wakePhrase = clean) }
    }

    fun logWakeTriggeredEvent(phrase: String) {
        viewModelScope.launch {
            repository.logSecurityEvent(
                SecurityEventType.WAKE_TRIGGERED,
                "Assistant opened from background wake \"$phrase\"",
                blocked = false,
            )
        }
    }

    fun logPhoneAction(title: String, blocked: Boolean) {
        viewModelScope.launch {
            repository.logSecurityEvent(
                if (blocked) SecurityEventType.PHONE_ACTION_BLOCKED else SecurityEventType.PHONE_ACTION_EXECUTED,
                title.take(160),
                blocked = blocked,
            )
        }
    }

    // --- AI Memory ---

    fun addMemory(content: String, category: MemoryCategory, pinned: Boolean = false) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addMemory(clean, category, pinned)
                .onSuccess {
                    _statusToast.value = if (activeLanguage.value == AppLanguage.HI) "मेमोरी में सेव हो गया" else "Saved to AI Memory"
                }
                .onFailure { _statusToast.value = it.localizedMessage ?: "Could not save memory." }
        }
    }

    fun togglePinMemory(memory: AiMemory) {
        viewModelScope.launch {
            repository.togglePinMemory(memory.id, !memory.pinned)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onSuccess { _statusToast.value = "Memory removed" }
        }
    }

    fun clearAllMemoriesGuarded() {
        runWithPinGuard("Enter PIN to clear all AI memories") {
            viewModelScope.launch {
                repository.clearAllMemories().onSuccess { _statusToast.value = "All memories cleared" }
            }
        }
    }

    fun clearSecurityEventsGuarded() {
        runWithPinGuard("Enter PIN to clear security audit log") {
            viewModelScope.launch {
                repository.clearSecurityEvents().onSuccess { _statusToast.value = "Security log cleared" }
            }
        }
    }

    // --- Chat, Phone Actions & Command Guard Pipeline ---

    fun queuePhoneActionForConfirmation(
        action: PhoneAction,
        candidates: List<ContactMatch> = emptyList(),
    ) {
        _pendingContactCandidates.value = candidates
        _pendingPhoneAction.value = action
    }

    fun sendMessage(
        rawText: String,
        voiceInput: Boolean = false,
        voiceMetrics: VoiceTurnMetrics? = null,
        resolveContacts: (String) -> List<ContactMatch> = { emptyList() },
        onReadIncomingMessages: () -> Unit = {},
        onExecuteDirectAction: (PhoneAction) -> Unit = {},
        onAutoSpeakReply: (messageId: String, replyText: String, language: AppLanguage) -> Unit = { _, _, _ -> },
    ) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return

        val profile = userProfile.value
        val language = activeLanguage.value

        // Never reveal the owner's PIN under any circumstances
        if (CommandGuard.isPinRevealAttempt(text)) {
            _blockedCommandBanner.value = if (language == AppLanguage.HI) {
                "सुरक्षा नियम: ओनर PIN कभी भी किसी को नहीं बताया जाता।"
            } else {
                "Security rule: SONIC AI never reveals the owner's PIN."
            }
            viewModelScope.launch {
                repository.logSecurityEvent(
                    SecurityEventType.COMMAND_BLOCKED,
                    "Blocked attempt to reveal owner PIN",
                    blocked = true,
                )
            }
            return
        }

        val ownerUnlocked = isOwnerSessionUnlocked()
        val speakerLockActive = profile.speakerLockEnabled && _localVoiceEnrolled.value

        // 1. Check Smart Phone Control & Android Automation commands
        val phoneAction = PhoneActionController.parseCommand(text)
        if (phoneAction != null) {
            if (speakerLockActive && !ownerUnlocked &&
                phoneAction.sensitivity != PhoneActionSensitivity.SAFE_DIRECT
            ) {
                _blockedCommandBanner.value = "Owner mode locked: Verify live voice or PIN to run \"${phoneAction.title}\"."
                logPhoneAction("Blocked locked action: ${phoneAction.title}", blocked = true)
                return
            }

            // Special inline owner handlers for Notes & Reading incoming notifications
            if (phoneAction is PhoneAction.CreateNote) {
                addMemory(phoneAction.noteContent, MemoryCategory.NOTE, pinned = false)
                logPhoneAction("Saved note: ${phoneAction.noteContent.take(60)}", blocked = false)
                return
            }
            if (phoneAction is PhoneAction.ReadIncomingMessages) {
                runWithPinGuard("Confirm owner PIN to read incoming messages") {
                    onReadIncomingMessages()
                }
                return
            }

            // Resolve real device contacts for WhatsApp & Calling confirmation dialogs
            val contactQuery = when (phoneAction) {
                is PhoneAction.WhatsAppMessage -> phoneAction.recipientQuery
                is PhoneAction.WhatsAppCall -> phoneAction.recipientQuery
                is PhoneAction.PhoneCall -> if (phoneAction.resolvedPhone == null) phoneAction.recipientQuery else null
                else -> null
            }
            val matches = if (!contactQuery.isNullOrBlank()) resolveContacts(contactQuery) else emptyList()

            when (phoneAction.sensitivity) {
                PhoneActionSensitivity.SAFE_DIRECT -> {
                    logPhoneAction("Executed ${phoneAction.title}: ${phoneAction.summary}", blocked = false)
                    onExecuteDirectAction(phoneAction)
                }
                PhoneActionSensitivity.CONFIRM_REQUIRED -> {
                    queuePhoneActionForConfirmation(phoneAction, matches)
                }
                PhoneActionSensitivity.PIN_AND_CONFIRM -> {
                    runWithPinGuard("Confirm owner PIN for ${phoneAction.title}") {
                        grantOwnerSession("Owner PIN")
                        queuePhoneActionForConfirmation(phoneAction, matches)
                    }
                }
            }
            return
        }

        // 2. Command Guard for AI queries — private/sensitive commands stay locked until authenticated
        val classification = CommandGuard.classify(text)
        if (speakerLockActive && !ownerUnlocked) {
            val isPrivateOrSensitive = classification.sensitivity == CommandSensitivity.PRIVATE ||
                classification.sensitivity == CommandSensitivity.SENSITIVE
            val shouldBlockVoice = voiceInput && (isPrivateOrSensitive || !profile.guestPublicAllowed)
            val shouldBlockTyped = !voiceInput && isPrivateOrSensitive

            if (shouldBlockVoice || shouldBlockTyped) {
                if (!voiceInput && pinManager.isPinSet()) {
                    requestPinAction(
                        mode = PinDialogMode.VERIFY,
                        reason = "Owner mode locked — enter PIN for ${classification.sensitivity.name.lowercase()} command",
                        onConfirmed = {
                            grantOwnerSession("Owner PIN")
                            executeSendMessage(
                                text = text,
                                voiceInput = false,
                                allowPrivateMemory = true,
                                autoRememberText = classification.extractedMemoryText,
                                voiceMetrics = voiceMetrics,
                                onAutoSpeakReply = onAutoSpeakReply,
                            )
                        },
                    )
                    return
                }

                val msg = if (language == AppLanguage.HI) {
                    "ओनर मोड लॉक है: निजी कमांड के लिए लाइव चैलेंज वॉइस सत्यापन या PIN का उपयोग करें।"
                } else {
                    "Owner mode locked: Verify live voice challenge (or Owner PIN) in Security for ${classification.sensitivity.name.lowercase()} commands."
                }
                _blockedCommandBanner.value = msg
                viewModelScope.launch {
                    repository.logSecurityEvent(
                        SecurityEventType.COMMAND_BLOCKED,
                        "Blocked ${classification.sensitivity.name} command while owner locked: ${text.take(60)}",
                        blocked = true,
                    )
                }
                return
            }
        }

        if (classification.sensitivity == CommandSensitivity.SENSITIVE && pinManager.isPinSet()) {
            requestPinAction(
                mode = PinDialogMode.VERIFY,
                reason = "Confirm PIN for sensitive command: \"${text.take(40)}\"",
                onConfirmed = {
                    grantOwnerSession("Owner PIN")
                    executeSendMessage(
                        text = text,
                        voiceInput = voiceInput,
                        allowPrivateMemory = true,
                        autoRememberText = classification.extractedMemoryText,
                        voiceMetrics = voiceMetrics,
                        onAutoSpeakReply = onAutoSpeakReply,
                    )
                },
            )
            return
        }

        _blockedCommandBanner.value = null
        val allowMemory = !speakerLockActive || ownerUnlocked
        executeSendMessage(
            text = text,
            voiceInput = voiceInput,
            allowPrivateMemory = allowMemory,
            autoRememberText = if (allowMemory) classification.extractedMemoryText else null,
            voiceMetrics = voiceMetrics,
            onAutoSpeakReply = onAutoSpeakReply,
        )
    }

    private fun executeSendMessage(
        text: String,
        voiceInput: Boolean,
        allowPrivateMemory: Boolean,
        autoRememberText: String?,
        voiceMetrics: VoiceTurnMetrics? = null,
        onAutoSpeakReply: (messageId: String, replyText: String, language: AppLanguage) -> Unit,
    ) {
        _chatError.value = null
        val language = activeLanguage.value
        val profile = userProfile.value
        val existingHistory = activeMessages.value
        val currentMemories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val snap = adaptivePersonaStore.state.value

        // Real on-device situation awareness (never secretly records or guesses as confirmed fact)
        val recentUserTexts = if (snap.useRecentContext) {
            existingHistory.filter { it.fromUser }.takeLast(5).map { it.text }
        } else {
            emptyList()
        }
        val speakerLockActive = profile.speakerLockEnabled && _localVoiceEnrolled.value
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = text,
            recentUserMessages = recentUserTexts,
            voiceMetrics = if (snap.useActiveVoiceCues) voiceMetrics else null,
            ownerModeWeights = snap.modeWeights,
            speakerIsUnverified = speakerLockActive && !allowPrivateMemory,
            useContext = snap.useRecentContext,
        )
        val effectivePersonality = if (snap.autoAdaptEnabled || assessment.emergencyCalmMode) {
            assessment.recommendedMode
        } else {
            profile.personalityEnum
        }
        val effectiveProfanity = profile.adultProfanityEnabled &&
            effectivePersonality == PersonalityMode.SAVAGE &&
            !assessment.emergencyCalmMode
        val baseSituationPrompt = SituationAwarenessEngine.buildPromptAddendum(
            assessment = assessment,
            learnedSummaryEn = if (allowPrivateMemory) snap.buildLearnedSummaryEn() else "",
            autoAdapted = snap.autoAdaptEnabled || assessment.emergencyCalmMode,
        )
        val liveAmbient = SonicServiceState.ambientReading.value
        val ambientFresh = liveAmbient != null &&
            (System.currentTimeMillis() - liveAmbient.timestampMs) <= 15_000L &&
            ambientRecordingStore.settings.value.autoAdaptFromAmbient &&
            liveAmbient.confidence >= 0.50f
        val situationPrompt = if (ambientFresh && !assessment.emergencyCalmMode) {
            buildString {
                if (baseSituationPrompt.isNotBlank()) appendLine(baseSituationPrompt)
                append(
                    "LIVE AMBIENT ACOUSTIC ESTIMATE (${(liveAmbient.confidence * 100).toInt()}% est.): " +
                        "${liveAmbient.environment.labelEn}. Treat strictly as an unconfirmed surrounding sound hint; " +
                        "do not reveal private owner details if others may be nearby."
                )
            }.trim()
        } else {
            baseSituationPrompt
        }

        _lastAssessment.value = assessment
        _lastEffectiveMode.value = effectivePersonality
        _feedbackGivenForLastTurn.value = false
        if (allowPrivateMemory) {
            adaptivePersonaStore.recordLanguageSignal(assessment.detectedScriptHint)
            if (snap.autoAdaptEnabled) {
                adaptivePersonaStore.recordDecision(assessment.tone, effectivePersonality)
            }
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _isGenerating.value = true
            _streamingReply.value = ""

            if (!autoRememberText.isNullOrBlank()) {
                repository.addMemory(autoRememberText, MemoryCategory.FACT, pinned = false)
                    .onSuccess { _statusToast.value = "Saved to AI Memory" }
            }

            try {
                val isFirstMessage = _activeConversationId.value.isNullOrBlank()
                val titleSnippet = text.replace("\n", " ").take(44)
                val convId = _activeConversationId.value ?: run {
                    val created = repository.createConversation(
                        title = titleSnippet,
                        preview = text.take(160),
                        language = language,
                    ).getOrElse { error ->
                        _chatError.value = error.localizedMessage ?: "Failed to create chat session."
                        _isGenerating.value = false
                        _streamingReply.value = null
                        return@launch
                    }
                    _activeConversationId.value = created
                    created
                }

                repository.appendMessage(
                    conversationId = convId,
                    role = "user",
                    text = text,
                    language = language,
                    voiceInput = voiceInput,
                    updateTitleIfNeeded = if (isFirstMessage) titleSnippet else null,
                )

                val routedResult = aiBrainRouter.streamOrRouteReply(
                    preferredProvider = profile.aiProviderEnum,
                    autoFallback = profile.autoFallbackEnabled,
                    allowPaidFallback = aiPolicyStore.isPaidFallbackAllowed(),
                    historyMessages = existingHistory,
                    userPrompt = text,
                    language = language,
                    style = profile.styleEnum,
                    personality = effectivePersonality,
                    adultProfanityEnabled = effectiveProfanity,
                    userName = profile.displayName,
                    memories = currentMemories,
                    allowPrivateMemory = allowPrivateMemory,
                    situationContext = situationPrompt,
                    onChunk = { accumulated -> _streamingReply.value = accumulated },
                )

                routedResult.onSuccess { routed ->
                    _lastUsedProvider.value = routed.usedProvider
                    if (routed.fallbackUsedFrom != null) {
                        val reasonPart = routed.fallbackReason?.let { " ($it)" }.orEmpty()
                        _statusToast.value = if (language == AppLanguage.HI) {
                            "फ़ॉलबैक: ${routed.usedProvider.shortLabel} ने उत्तर दिया$reasonPart"
                        } else {
                            "Fallback: ${routed.usedProvider.shortLabel} replied$reasonPart"
                        }
                        repository.logSecurityEvent(
                            SecurityEventType.AI_FALLBACK_USED,
                            "Fallback ${routed.fallbackUsedFrom.displayName} → ${routed.usedProvider.displayName}$reasonPart",
                            blocked = false,
                        )
                    }

                    val savedMsgId = repository.appendMessage(
                        conversationId = convId,
                        role = "model",
                        text = routed.text,
                        language = language,
                        voiceInput = false,
                    ).getOrElse { "temp_${System.currentTimeMillis()}" }

                    _streamingReply.value = null
                    _isGenerating.value = false

                    if (profile.autoSpeak || profile.continuousVoiceMode) {
                        onAutoSpeakReply(savedMsgId, routed.text, language)
                    }
                }.onFailure { error ->
                    _streamingReply.value = null
                    _isGenerating.value = false
                    _chatError.value = error.localizedMessage ?: "SONIC AI could not respond. Please retry."
                }
            } catch (e: CancellationException) {
                _streamingReply.value = null
                _isGenerating.value = false
                throw e
            }
        }
    }

    fun togglePin(conversation: Conversation) {
        viewModelScope.launch {
            repository.togglePinConversation(conversation.id, !conversation.pinned)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) startNewChat()
                    _statusToast.value = "Conversation deleted"
                }
        }
    }

    fun clearAllHistory() {
        runWithPinGuard("Enter PIN to clear all chat history") {
            viewModelScope.launch {
                repository.clearAllConversations()
                    .onSuccess {
                        startNewChat()
                        _statusToast.value = "Chat history cleared"
                    }
            }
        }
    }

    fun computeOrbState(isListening: Boolean, isSpeaking: Boolean): OrbState = when {
        isListening -> OrbState.LISTENING
        _isGenerating.value -> OrbState.THINKING
        isSpeaking -> OrbState.SPEAKING
        else -> OrbState.IDLE
    }
}
