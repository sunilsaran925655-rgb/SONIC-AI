package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AdaptivePersonaStore
import com.example.ai.AiBrainRouter
import com.example.ai.AiPolicyStore
import com.example.ai.AiProviderStatus
import com.example.ai.AmbientRecordingStore
import com.example.ai.VoiceTurnMetrics
import com.example.assistant.AutoReplyEngine
import com.example.assistant.ContactResolver
import com.example.assistant.PhoneAction
import com.example.assistant.PhoneActionController
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.MemoryCategory
import com.example.data.SonicAiService
import com.example.data.SonicRepository
import com.example.data.UiState
import com.example.security.PinManager
import com.example.security.SpeakerVerifier
import com.example.service.BackgroundServiceStatus
import com.example.service.EXTRA_WAKE_TRIGGERED
import com.example.service.SonicAccessibilityService
import com.example.service.SonicForegroundService
import com.example.service.SonicNotificationListenerService
import com.example.service.SonicServiceState
import com.example.ui.SonicViewModel
import com.example.ui.components.CompareResponsesDialog
import com.example.ui.components.CosmicBackdrop
import com.example.ui.components.GlassBottomNavBar
import com.example.ui.components.GlassNavRail
import com.example.ui.components.PhoneActionDialog
import com.example.ui.components.PinConfirmDialog
import com.example.ui.components.PinDialogMode
import com.example.ui.components.ProviderSwitcherDialog
import com.example.ui.components.SonicTab
import com.example.ui.components.VoiceLivenessDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SonicAiTheme
import com.example.ui.theme.SonicSurfaceElevated
import com.example.ui.theme.SonicTextPrimary
import com.example.voice.VoiceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var wakeTriggerCounter by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        if (intent?.getBooleanExtra(EXTRA_WAKE_TRIGGERED, false) == true) {
            wakeTriggerCounter++
        }

        setContent {
            SonicAiTheme {
                SonicAppRoot(wakeTriggerCounter = wakeTriggerCounter)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_WAKE_TRIGGERED, false)) {
            wakeTriggerCounter++
        }
    }
}

@Composable
private fun SonicAppRoot(wakeTriggerCounter: Int) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val auth = Firebase.auth
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            SonicAuthenticatedApp(
                user = user,
                wakeTriggerCounter = wakeTriggerCounter,
            )
        }
    }
}

@Composable
private fun SonicAuthenticatedApp(
    user: FirebaseUser,
    wakeTriggerCounter: Int,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val voiceManager = remember(context) { VoiceManager(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val viewModel: SonicViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val geminiService = SonicAiService()
                SonicViewModel(
                    repository = SonicRepository(db),
                    aiBrainRouter = AiBrainRouter(geminiService),
                    aiPolicyStore = AiPolicyStore(app),
                    adaptivePersonaStore = AdaptivePersonaStore(app),
                    ambientRecordingStore = AmbientRecordingStore(app),
                    pinManager = PinManager(app),
                    speakerVerifier = SpeakerVerifier(app),
                    autoReplyEngine = AutoReplyEngine(geminiService),
                    currentUserId = user.uid,
                    initialUser = user,
                )
            }
        },
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val activeLanguage by viewModel.activeLanguage.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val filteredConversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val filteredMemories by viewModel.filteredMemories.collectAsStateWithLifecycle()
    val memorySearchQuery by viewModel.memorySearchQuery.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val localPinSet by viewModel.localPinSet.collectAsStateWithLifecycle()
    val localVoiceEnrolled by viewModel.localVoiceEnrolled.collectAsStateWithLifecycle()
    val isEnrollingSpeaker by viewModel.isEnrollingSpeaker.collectAsStateWithLifecycle()
    val enrollmentProgress by viewModel.enrollmentProgress.collectAsStateWithLifecycle()
    val enrollmentMessage by viewModel.enrollmentMessage.collectAsStateWithLifecycle()
    val isVerifyingSpeaker by viewModel.isVerifyingSpeaker.collectAsStateWithLifecycle()
    val lastVerification by viewModel.lastVerification.collectAsStateWithLifecycle()
    val blockedCommandBanner by viewModel.blockedCommandBanner.collectAsStateWithLifecycle()
    val pendingPinRequest by viewModel.pendingPinRequest.collectAsStateWithLifecycle()
    val pendingPhoneAction by viewModel.pendingPhoneAction.collectAsStateWithLifecycle()
    val pendingContactCandidates by viewModel.pendingContactCandidates.collectAsStateWithLifecycle()
    val livenessDialogState by viewModel.livenessDialogState.collectAsStateWithLifecycle()
    val ownerSessionExpiresAtMs by viewModel.ownerSessionExpiresAtMs.collectAsStateWithLifecycle()
    val ownerUnlockMethod by viewModel.ownerUnlockMethod.collectAsStateWithLifecycle()
    val autoReplyPreview by viewModel.autoReplyPreview.collectAsStateWithLifecycle()
    val isAutoReplyLoading by viewModel.isAutoReplyLoading.collectAsStateWithLifecycle()

    val accessibilityConnected by SonicAccessibilityService.isConnected.collectAsStateWithLifecycle()
    val incomingMessages by SonicNotificationListenerService.recentMessages.collectAsStateWithLifecycle()

    var ownerSessionSecondsLeft by remember(ownerSessionExpiresAtMs) {
        mutableStateOf(viewModel.getOwnerSessionSecondsRemaining())
    }
    LaunchedEffect(ownerSessionExpiresAtMs) {
        while (true) {
            val left = viewModel.getOwnerSessionSecondsRemaining()
            ownerSessionSecondsLeft = left
            if (left <= 0L) break
            kotlinx.coroutines.delay(1000L)
        }
    }
    val ownerSessionUnlocked = ownerSessionSecondsLeft > 0L

    val providerStatuses by viewModel.providerStatuses.collectAsStateWithLifecycle()
    val allowPaidFallback by viewModel.allowPaidFallback.collectAsStateWithLifecycle()
    val adaptiveState by viewModel.adaptiveState.collectAsStateWithLifecycle()
    val lastAssessment by viewModel.lastAssessment.collectAsStateWithLifecycle()
    val lastEffectiveMode by viewModel.lastEffectiveMode.collectAsStateWithLifecycle()
    val feedbackGiven by viewModel.feedbackGivenForLastTurn.collectAsStateWithLifecycle()
    val testingProviderId by viewModel.testingProviderId.collectAsStateWithLifecycle()
    val lastUsedProvider by viewModel.lastUsedProvider.collectAsStateWithLifecycle()
    val showCompareDialog by viewModel.showCompareDialog.collectAsStateWithLifecycle()
    val comparePrompt by viewModel.comparePrompt.collectAsStateWithLifecycle()
    val isComparing by viewModel.isComparing.collectAsStateWithLifecycle()
    val comparisonResults by viewModel.comparisonResults.collectAsStateWithLifecycle()

    val serviceStatus by SonicServiceState.status.collectAsStateWithLifecycle()
    val ambientLevel by SonicServiceState.ambientLevel.collectAsStateWithLifecycle()
    val ambientReading by SonicServiceState.ambientReading.collectAsStateWithLifecycle()
    val ambientPaused by SonicServiceState.isPaused.collectAsStateWithLifecycle()
    val ambientRecording by SonicServiceState.isRecording.collectAsStateWithLifecycle()
    val ambientRecordingDurationMs by SonicServiceState.recordingDurationMs.collectAsStateWithLifecycle()
    val ambientProactiveAlert by SonicServiceState.lastProactiveAlert.collectAsStateWithLifecycle()
    val recordingsRevision by SonicServiceState.recordingsRevision.collectAsStateWithLifecycle()
    val ambientSettings by viewModel.ambientSettings.collectAsStateWithLifecycle()
    val ambientRecordings by viewModel.ambientRecordings.collectAsStateWithLifecycle()

    LaunchedEffect(recordingsRevision) {
        viewModel.refreshAmbientRecordings()
    }
    LaunchedEffect(ambientProactiveAlert) {
        val alert = ambientProactiveAlert ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(alert)
        SonicServiceState.clearProactiveAlert()
    }
    val ambientServiceActive = serviceStatus == BackgroundServiceStatus.LISTENING_AMBIENT ||
        serviceStatus == BackgroundServiceStatus.PAUSED_AMBIENT ||
        serviceStatus == BackgroundServiceStatus.RECORDING_WITH_CONSENT

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by voiceManager.audioLevel.collectAsStateWithLifecycle()
    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val speakingMessageId by voiceManager.speakingMessageId.collectAsStateWithLifecycle()
    val voiceError by voiceManager.voiceError.collectAsStateWithLifecycle()

    val orbState = viewModel.computeOrbState(isListening = isListening, isSpeaking = isSpeaking)
    var selectedTab by remember { mutableStateOf(SonicTab.CHAT) }
    var showProviderSwitcher by remember { mutableStateOf(false) }
    var lastHandledWake by remember { mutableIntStateOf(0) }

    fun executeActionWithToast(action: com.example.assistant.PhoneAction) {
        val result = PhoneActionController.execute(context, action)
        viewModel.showToast(result.message)
    }

    fun readLatestIncomingAloud() {
        val list = SonicNotificationListenerService.recentMessages.value
        if (list.isEmpty()) {
            viewModel.showToast("No recent opt-in incoming messages to read.")
            return
        }
        val spoken = list.take(3).joinToString(". ") { entry ->
            "From ${entry.sender} on ${entry.appLabel}: ${entry.message}"
        }
        voiceManager.speak(
            text = spoken,
            messageId = "incoming_${System.currentTimeMillis()}",
            language = activeLanguage,
            rate = profile.speechRate.toFloat(),
        )
        viewModel.showToast("Reading ${minOf(3, list.size)} incoming message(s) aloud")
    }

    fun startVoiceTurn() {
        var latestVoiceMetrics: VoiceTurnMetrics? = null
        voiceManager.startListening(
            language = activeLanguage,
            onMetrics = { metrics -> latestVoiceMetrics = metrics },
            onResult = { recognizedText ->
                viewModel.sendMessage(
                    rawText = recognizedText,
                    voiceInput = true,
                    voiceMetrics = latestVoiceMetrics,
                    resolveContacts = { q -> ContactResolver.findContactsByName(context, q) },
                    onReadIncomingMessages = { readLatestIncomingAloud() },
                    onExecuteDirectAction = { executeActionWithToast(it) },
                    onAutoSpeakReply = { msgId, reply, lang ->
                        voiceManager.speak(
                            text = reply,
                            messageId = msgId,
                            language = lang,
                            rate = profile.speechRate.toFloat(),
                            onSpeechFinished = if (profile.continuousVoiceMode && selectedTab == SonicTab.CHAT) {
                                { startVoiceTurn() }
                            } else null,
                        )
                    },
                )
            },
        )
    }

    LaunchedEffect(wakeTriggerCounter) {
        if (wakeTriggerCounter > lastHandledWake) {
            lastHandledWake = wakeTriggerCounter
            selectedTab = SonicTab.CHAT
            // Critical: a background wake sound must NEVER inherit or activate owner mode!
            viewModel.lockOwnerSession("Wake detected — owner mode locked until live verification")
            viewModel.logWakeTriggeredEvent(profile.wakePhrase)
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                startVoiceTurn()
            }
        }
    }

    BackHandler(enabled = selectedTab != SonicTab.CHAT) {
        selectedTab = SonicTab.CHAT
    }

    LaunchedEffect(statusToast) {
        val toast = statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(toast)
        viewModel.clearToast()
    }

    pendingPinRequest?.let { request ->
        PinConfirmDialog(
            mode = request.mode,
            language = activeLanguage,
            reasonText = request.reason,
            lockoutSecondsInitial = viewModel.getPinLockoutSecondsRemaining(),
            onVerifyPin = { viewModel.verifyPin(it) },
            onSetupPin = { viewModel.setupPin(it) },
            onSuccess = {
                viewModel.dismissPinDialog()
                request.onConfirmed()
            },
            onDismiss = { viewModel.dismissPinDialog() },
        )
    }

    pendingPhoneAction?.let { action ->
        PhoneActionDialog(
            action = action,
            contactCandidates = pendingContactCandidates,
            onConfirm = { updatedAction ->
                viewModel.dismissPhoneActionDialog()
                viewModel.logPhoneAction("Confirmed ${updatedAction.title}: ${updatedAction.summary}", blocked = false)
                executeActionWithToast(updatedAction)
            },
            onDismiss = {
                viewModel.dismissPhoneActionDialog()
                viewModel.logPhoneAction("Cancelled ${action.title}", blocked = true)
            },
        )
    }

    livenessDialogState?.let { lState ->
        VoiceLivenessDialog(
            state = lState,
            language = activeLanguage,
            pinSet = localPinSet,
            onStartChallengeSpeech = {
                viewModel.onChallengeSpeechStarted()
                voiceManager.startListening(
                    language = activeLanguage,
                    onResult = { recognized ->
                        viewModel.onChallengeTranscriptReceived(recognized)
                    },
                    onError = { errMsg ->
                        viewModel.onChallengeSpeechError(errMsg)
                    },
                )
            },
            onRefreshChallenge = {
                voiceManager.stopListening()
                viewModel.refreshLivenessChallenge()
            },
            onUsePinFallback = {
                voiceManager.stopListening()
                viewModel.usePinFallbackFromLiveness()
            },
            onDismiss = {
                voiceManager.stopListening()
                viewModel.dismissLivenessDialog()
            },
        )
    }

    if (showCompareDialog) {
        CompareResponsesDialog(
            prompt = comparePrompt,
            results = comparisonResults,
            isLoading = isComparing,
            onCopyResponse = { text ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("SONIC AI Compare", text))
                viewModel.showToast("Copied response")
            },
            onDismiss = { viewModel.dismissCompareDialog() },
        )
    }

    if (showProviderSwitcher) {
        ProviderSwitcherDialog(
            selectedProvider = profile.aiProviderEnum,
            providerStatuses = providerStatuses,
            allowPaidFallback = allowPaidFallback,
            language = activeLanguage,
            onSelectProvider = { viewModel.updatePreferredAiProvider(it) },
            onComparePrompt = { viewModel.comparePromptAcrossProviders("") },
            onOpenSettings = { selectedTab = SonicTab.SETTINGS },
            onDismiss = { showProviderSwitcher = false },
        )
    }

    val totalConversations = (conversationsState as? UiState.Success)?.data?.size ?: 0
    val totalMessages = (conversationsState as? UiState.Success)?.data?.sumOf { it.messageCount } ?: 0L

    CosmicBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding(),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = SonicSurfaceElevated,
                        contentColor = SonicTextPrimary,
                    )
                }
            },
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .imePadding(),
            ) {
                val useNavRail = maxWidth >= 600.dp

                val mainScreenContent: @Composable () -> Unit = {
                    val bottomSpacer: @Composable () -> Unit = {
                        if (!useNavRail) {
                            Spacer(modifier = Modifier.navigationBarsPadding().height(84.dp))
                        } else {
                            Spacer(modifier = Modifier.navigationBarsPadding().height(8.dp))
                        }
                    }

                    when (selectedTab) {
                        SonicTab.CHAT -> {
                            val activeStatus = providerStatuses.firstOrNull { it.id == lastUsedProvider }?.status
                                ?: AiProviderStatus.CONNECTED
                            ChatScreen(
                                messages = messages,
                                streamingReply = streamingReply,
                                isGenerating = isGenerating,
                                chatError = chatError,
                                language = activeLanguage,
                                personality = profile.personalityEnum,
                                autoAdaptEnabled = adaptiveState.autoAdaptEnabled,
                                lastAssessment = lastAssessment,
                                lastEffectiveMode = lastEffectiveMode,
                                feedbackGiven = feedbackGiven,
                                activeProvider = lastUsedProvider,
                                activeProviderStatus = activeStatus,
                                compareModeEnabled = profile.compareModeEnabled,
                                orbState = orbState,
                                audioLevel = audioLevel,
                                orbPulseEnabled = profile.orbPulseEnabled,
                                isListening = isListening,
                                partialTranscript = partialTranscript,
                                speakingMessageId = speakingMessageId,
                                voiceError = voiceError,
                                userName = profile.displayName,
                                speakerLockActive = profile.speakerLockEnabled && localVoiceEnrolled,
                                speakerVerified = ownerSessionUnlocked,
                                blockedBanner = blockedCommandBanner,
                                continuousVoiceMode = profile.continuousVoiceMode,
                                ambientServiceActive = ambientServiceActive,
                                ambientPaused = ambientPaused,
                                ambientRecording = ambientRecording,
                                onSendMessage = { text, fromVoice ->
                                    viewModel.sendMessage(
                                        rawText = text,
                                        voiceInput = fromVoice,
                                        resolveContacts = { q -> ContactResolver.findContactsByName(context, q) },
                                        onReadIncomingMessages = { readLatestIncomingAloud() },
                                        onExecuteDirectAction = { executeActionWithToast(it) },
                                        onAutoSpeakReply = { msgId, reply, lang ->
                                            voiceManager.speak(
                                                text = reply,
                                                messageId = msgId,
                                                language = lang,
                                                rate = profile.speechRate.toFloat(),
                                                onSpeechFinished = if (profile.continuousVoiceMode && selectedTab == SonicTab.CHAT) {
                                                    { startVoiceTurn() }
                                                } else null,
                                            )
                                        },
                                    )
                                },
                                onComparePrompt = { viewModel.comparePromptAcrossProviders(it) },
                                onOpenProviderSwitcher = { showProviderSwitcher = true },
                                onNewChat = { viewModel.startNewChat() },
                                onCycleLanguage = { viewModel.cycleLanguage() },
                                onToggleAutoAdapt = { viewModel.setAutoAdaptEnabled(it) },
                                onSelectPersonality = { viewModel.updatePersonalityMode(it) },
                                onApprovePersona = { viewModel.approveLastPersonaDecision() },
                                onCorrectPersona = { viewModel.correctLastPersonaDecision(it) },
                                onToggleContinuousVoice = { viewModel.updateContinuousVoiceMode(it) },
                            onSaveToMemory = { text ->
                                viewModel.addMemory(text.take(480), MemoryCategory.NOTE)
                            },
                            onStartVoice = { startVoiceTurn() },
                            onStopVoice = { voiceManager.stopListening() },
                            onSpeakMessage = { msgId, text, lang ->
                                voiceManager.speak(
                                    text = text,
                                    messageId = msgId,
                                    language = lang,
                                    rate = profile.speechRate.toFloat(),
                                )
                            },
                            onStopSpeaking = { voiceManager.stopSpeaking() },
                            onDismissError = { viewModel.clearChatError() },
                            onDismissVoiceError = { voiceManager.clearError() },
                            onDismissBlockedBanner = { viewModel.clearBlockedBanner() },
                            onOpenSecurity = { selectedTab = SonicTab.SECURITY },
                                onCopyMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                bottomBarSpacer = bottomSpacer,
                            )
                        }

                        SonicTab.MEMORY -> MemoryScreen(
                            memoriesState = filteredMemories,
                            memorySearchQuery = memorySearchQuery,
                            conversationsState = filteredConversations,
                            activeConversationId = activeConversationId,
                            historySearchQuery = searchQuery,
                            language = activeLanguage,
                            onMemorySearchChange = { viewModel.updateMemorySearchQuery(it) },
                            onAddMemory = { content, category -> viewModel.addMemory(content, category) },
                            onTogglePinMemory = { viewModel.togglePinMemory(it) },
                            onDeleteMemory = { viewModel.deleteMemory(it) },
                            onClearAllMemories = { viewModel.clearAllMemoriesGuarded() },
                            onHistorySearchChange = { viewModel.updateSearchQuery(it) },
                            onOpenConversation = { convId ->
                                viewModel.openConversation(convId)
                                selectedTab = SonicTab.CHAT
                            },
                            onStartNewChat = {
                                viewModel.startNewChat()
                                selectedTab = SonicTab.CHAT
                            },
                            onTogglePinConversation = { viewModel.togglePin(it) },
                            onDeleteConversation = { viewModel.deleteConversation(it) },
                            bottomBarSpacer = bottomSpacer,
                        )

                        SonicTab.SECURITY -> SecurityScreen(
                            profile = profile,
                            language = activeLanguage,
                            localPinSet = localPinSet,
                            localVoiceEnrolled = localVoiceEnrolled,
                            isEnrollingSpeaker = isEnrollingSpeaker,
                            enrollmentProgress = enrollmentProgress,
                            enrollmentMessage = enrollmentMessage,
                            isVerifyingSpeaker = isVerifyingSpeaker,
                            lastVerification = lastVerification,
                            autoReplyPreview = autoReplyPreview,
                            isAutoReplyLoading = isAutoReplyLoading,
                            serviceStatus = serviceStatus,
                            ambientLevel = ambientLevel,
                            ambientReading = ambientReading,
                            ambientPaused = ambientPaused,
                            ambientRecording = ambientRecording,
                            ambientRecordingDurationMs = ambientRecordingDurationMs,
                            ambientSettings = ambientSettings,
                            ambientRecordings = ambientRecordings,
                            securityEvents = securityEvents,
                            ownerSessionUnlocked = ownerSessionUnlocked,
                            ownerUnlockMethod = ownerUnlockMethod,
                            ownerSessionSecondsLeft = ownerSessionSecondsLeft,
                            supportsUnprocessedMic = viewModel.supportsUnprocessedMic,
                            accessibilityConnected = accessibilityConnected,
                            incomingMessages = incomingMessages,
                            onOpenAccessibilitySettings = {
                                val res = PhoneActionController.openAccessibilitySettings(context)
                                viewModel.showToast(res.message)
                            },
                            onOpenNotificationListenerSettings = {
                                val res = PhoneActionController.openNotificationListenerSettings(context)
                                viewModel.showToast(res.message)
                            },
                            onReadIncomingAloud = { entry ->
                                voiceManager.speak(
                                    text = "From ${entry.sender} on ${entry.appLabel}: ${entry.message}",
                                    messageId = entry.id,
                                    language = activeLanguage,
                                    rate = profile.speechRate.toFloat(),
                                )
                            },
                            onDraftReplyIncoming = { entry ->
                                val matches = ContactResolver.findContactsByName(context, entry.sender)
                                val draft = if (entry.packageName.contains("whatsapp")) {
                                    PhoneAction.WhatsAppMessage(
                                        recipientQuery = entry.sender,
                                        messageBody = "Got your message — I'll reply shortly.",
                                    )
                                } else {
                                    PhoneAction.DraftMessage(
                                        recipientHint = entry.sender,
                                        messageBody = "Got your message — I'll reply shortly.",
                                        viaSms = true,
                                    )
                                }
                                viewModel.queuePhoneActionForConfirmation(draft, matches)
                            },
                            onClearIncomingMessages = {
                                SonicNotificationListenerService.clearMessages()
                                viewModel.showToast("Cached incoming messages cleared")
                            },
                            onLockOwnerNow = { viewModel.lockOwnerSession("Owner mode locked") },
                            onUnlockOwnerWithPin = { viewModel.unlockOwnerWithPin() },
                            onToggleSpeakerLock = { viewModel.updateSpeakerLockEnabled(it) },
                            onToggleAntiSpoof = { viewModel.updateAntiSpoofEnabled(it) },
                            onToggleGuestPublic = { viewModel.updateGuestPublicAllowed(it) },
                            onChangeVoiceThreshold = { viewModel.updateVoiceThreshold(it) },
                            onEnrollSample = { viewModel.captureEnrollmentSample() },
                            onVerifyVoiceNow = { viewModel.verifyOwnerVoiceNow() },
                            onResetVoiceprint = { viewModel.resetVoiceprintGuarded() },
                            onSetupPin = {
                                viewModel.requestPinAction(
                                    mode = PinDialogMode.SETUP,
                                    reason = "Create a 4–6 digit PIN to lock sensitive actions.",
                                    onConfirmed = {},
                                )
                            },
                            onChangePin = {
                                viewModel.requestPinAction(
                                    mode = PinDialogMode.VERIFY,
                                    reason = "Verify current PIN before setting a new one.",
                                    onConfirmed = {
                                        viewModel.requestPinAction(
                                            mode = PinDialogMode.SETUP,
                                            reason = "Enter your new 4–6 digit security PIN.",
                                            onConfirmed = {},
                                        )
                                    },
                                )
                            },
                            onDisablePin = {
                                viewModel.requestPinAction(
                                    mode = PinDialogMode.DISABLE,
                                    reason = "Confirm current PIN to disable PIN lock.",
                                    onConfirmed = { viewModel.disablePinAfterVerification() },
                                )
                            },
                            onSelectAutoReplyMode = { viewModel.updateAutoReplyMode(it) },
                            onToggleAutoReplyStrict = { viewModel.updateAutoReplyPrivacyStrict(it) },
                            onTestAutoReply = { viewModel.testAutoReply(it) },
                            onStartWakeService = {
                                viewModel.updateWakeWordEnabled(true)
                                SonicForegroundService.start(context, profile.wakePhrase)
                            },
                            onStopWakeService = {
                                viewModel.updateWakeWordEnabled(false)
                                SonicForegroundService.stop(context)
                            },
                            onStartAmbientService = {
                                SonicForegroundService.startAmbient(context, ambientSettings.interruptionPolicy)
                            },
                            onPauseAmbientService = {
                                SonicForegroundService.pauseAmbient(context)
                            },
                            onResumeAmbientService = {
                                SonicForegroundService.resumeAmbient(context)
                            },
                            onStopAmbientService = {
                                SonicForegroundService.stop(context)
                            },
                            onStartAmbientRecording = {
                                SonicForegroundService.startRecordingWithConsent(context)
                            },
                            onStopAmbientRecording = {
                                SonicForegroundService.stopRecording(context)
                            },
                            onSelectInterruptionPolicy = { viewModel.setInterruptionPolicy(it) },
                            onToggleAmbientAutoAdapt = { viewModel.setAutoAdaptFromAmbient(it) },
                            onConfirmRecordingConsent = { viewModel.confirmRecordingConsent(it) },
                            onDeleteAmbientRecording = { viewModel.deleteAmbientRecordingGuarded(it) },
                            onDeleteAllAmbientRecordings = { viewModel.deleteAllAmbientRecordingsGuarded() },
                            onSelectWakePhrase = { phrase ->
                                viewModel.updateWakePhrase(phrase)
                                SonicServiceState.setWakePhrase(phrase)
                            },
                            onOpenBatterySettings = {
                                val res = PhoneActionController.openBatteryOptimizationSettings(context)
                                viewModel.showToast(res.message)
                            },
                            onClearSecurityLog = { viewModel.clearSecurityEventsGuarded() },
                            bottomBarSpacer = bottomSpacer,
                        )

                        SonicTab.SETTINGS -> SettingsScreen(
                            profile = profile,
                            activeLanguage = activeLanguage,
                            totalConversations = totalConversations,
                            totalMessages = totalMessages,
                            providerStatuses = providerStatuses,
                            allowPaidFallback = allowPaidFallback,
                            testingProviderId = testingProviderId,
                            adaptiveSnapshot = adaptiveState,
                            onUpdateDisplayName = { viewModel.updateDisplayName(it) },
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onSelectStyle = { viewModel.updateResponseStyle(it) },
                            onSelectPersonality = { viewModel.updatePersonalityMode(it) },
                            onToggleAdultProfanity = { viewModel.updateAdultProfanityEnabled(it) },
                            onToggleAutoAdapt = { viewModel.setAutoAdaptEnabled(it) },
                            onToggleUseRecentContext = { viewModel.setUseRecentContext(it) },
                            onToggleUseActiveVoiceCues = { viewModel.setUseActiveVoiceCues(it) },
                            onResetAdaptiveLearning = { viewModel.resetAdaptiveLearning() },
                            onSelectAiProvider = { viewModel.updatePreferredAiProvider(it) },
                            onTestAiProvider = { viewModel.testProviderConnection(it) },
                            onToggleAutoFallback = { viewModel.updateAutoFallbackEnabled(it) },
                            onToggleAllowPaidFallback = { viewModel.setAllowPaidFallback(it) },
                            onToggleCompareMode = { viewModel.updateCompareModeEnabled(it) },
                            onToggleAutoSpeak = { viewModel.updateAutoSpeak(it) },
                            onToggleContinuousVoice = { viewModel.updateContinuousVoiceMode(it) },
                            onChangeSpeechRate = { viewModel.updateSpeechRate(it) },
                            onToggleOrbPulse = { viewModel.updateOrbPulse(it) },
                            onOpenSecurity = { selectedTab = SonicTab.SECURITY },
                            onClearAllHistory = { viewModel.clearAllHistory() },
                            onSignOut = {
                                SonicForegroundService.stop(context)
                                voiceManager.release()
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                )
                            },
                            bottomBarSpacer = bottomSpacer,
                        )
                    }
                }

                if (useNavRail) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        GlassNavRail(
                            selectedTab = selectedTab,
                            language = activeLanguage,
                            onSelectTab = { selectedTab = it },
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                        ) {
                            mainScreenContent()
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        mainScreenContent()
                        GlassBottomNavBar(
                            selectedTab = selectedTab,
                            language = activeLanguage,
                            onSelectTab = { selectedTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}
