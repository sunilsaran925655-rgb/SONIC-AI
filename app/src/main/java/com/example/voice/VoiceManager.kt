package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.VoiceTurnMetrics
import com.example.data.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "SonicVoiceManager"

class VoiceManager(context: Context) {
    private val appContext = context.applicationContext

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var onVoiceMetricsCallback: ((VoiceTurnMetrics) -> Unit)? = null
    private var onSpeechErrorCallback: ((String) -> Unit)? = null
    private var onSpeechFinishedCallback: (() -> Unit)? = null
    private var turnStartMs: Long = 0L
    private var rmsSum: Float = 0f
    private var rmsCount: Int = 0
    private var rmsPeak: Float = 0f
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun resetTurnMetrics() {
        turnStartMs = 0L
        rmsSum = 0f
        rmsCount = 0
        rmsPeak = 0f
    }

    init {
        initTts()
    }

    private fun initTts() {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                ttsReady = (status == TextToSpeech.SUCCESS)
                if (ttsReady) {
                    textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            val cb = onSpeechFinishedCallback
                            onSpeechFinishedCallback = null
                            if (cb != null) {
                                mainHandler.post { cb() }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            _speakingMessageId.value = null
                            onSpeechFinishedCallback = null
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech init failed", e)
        }
    }

    fun isSpeechAvailable(): Boolean =
        try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Exception) {
            false
        }

    fun clearError() {
        _voiceError.value = null
    }

    fun startListening(
        language: AppLanguage,
        onResult: (String) -> Unit,
        onError: ((String) -> Unit)? = null,
        onMetrics: ((VoiceTurnMetrics) -> Unit)? = null,
    ) {
        stopSpeaking()
        resetTurnMetrics()
        _voiceError.value = null
        _partialTranscript.value = ""
        onFinalResultCallback = onResult
        onSpeechErrorCallback = onError
        onVoiceMetricsCallback = onMetrics

        if (!isSpeechAvailable()) {
            val unavailableMsg = if (language == AppLanguage.HI) {
                "इस डिवाइस पर वॉइस इनपुट उपलब्ध नहीं है।"
            } else {
                "Speech recognition service is not available on this device."
            }
            _voiceError.value = unavailableMsg
            onSpeechErrorCallback?.invoke(unavailableMsg)
            return
        }

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _audioLevel.value = 0.15f
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                        if (turnStartMs == 0L) {
                            turnStartMs = System.currentTimeMillis()
                        }
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _audioLevel.value = normalized
                        if (turnStartMs > 0L) {
                            rmsSum += normalized
                            rmsCount++
                            if (normalized > rmsPeak) rmsPeak = normalized
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                if (language == AppLanguage.HI) "कोई आवाज़ सुनाई नहीं दी, फिर प्रयास करें।"
                                else "No speech detected. Tap the mic and try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                if (language == AppLanguage.HI) "सुनने का समय समाप्त हुआ।"
                                else "Listening timed out. Please try again."
                            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone permission is required for voice input."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network required for speech recognition."
                            else -> "Voice input could not complete."
                        }
                        if (error != SpeechRecognizer.ERROR_CLIENT) {
                            _voiceError.value = msg
                            onSpeechErrorCallback?.invoke(msg)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                        val duration = if (turnStartMs > 0L) (System.currentTimeMillis() - turnStartMs).coerceAtLeast(1L) else 0L
                        val avgRms = if (rmsCount > 0) rmsSum / rmsCount else 0f
                        val peakRms = rmsPeak
                        val wordCount = text.split(Regex("\\s+")).count { it.isNotBlank() }
                        resetTurnMetrics()
                        _partialTranscript.value = ""
                        if (text.isNotEmpty()) {
                            onVoiceMetricsCallback?.invoke(
                                VoiceTurnMetrics(
                                    durationMs = duration,
                                    avgRms = avgRms,
                                    peakRms = peakRms,
                                    wordCount = wordCount,
                                )
                            )
                            onFinalResultCallback?.invoke(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) {
                            _partialTranscript.value = text
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    if (language == AppLanguage.HI) "बोलिए..." else "Speak to SONIC AI..."
                )
            }
            _isListening.value = true
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start speech recognition", e)
            _isListening.value = false
            _audioLevel.value = 0f
            _voiceError.value = e.localizedMessage ?: "Unable to access microphone."
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        _isListening.value = false
        _audioLevel.value = 0f
    }

    fun speak(
        text: String,
        messageId: String,
        language: AppLanguage,
        rate: Float = 1.0f,
        onSpeechFinished: (() -> Unit)? = null,
    ) {
        if (!ttsReady) {
            _voiceError.value = "Voice playback engine is still initializing."
            return
        }
        stopSpeaking()
        onSpeechFinishedCallback = onSpeechFinished
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        val targetLocale = when {
            language == AppLanguage.HI || hasDevanagari -> Locale.forLanguageTag("hi-IN")
            else -> Locale.US
        }
        try {
            val availability = textToSpeech?.setLanguage(targetLocale)
            if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                textToSpeech?.setLanguage(Locale.US)
            }
            textToSpeech?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
            // Strip simple markdown markers so speech sounds natural
            val cleanText = text
                .replace(Regex("[*`#_~>]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleanText.isEmpty()) {
                onSpeechFinishedCallback = null
                return
            }
            _speakingMessageId.value = messageId
            _isSpeaking.value = true
            val utteranceId = UUID.randomUUID().toString()
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
            onSpeechFinishedCallback = null
            _isSpeaking.value = false
            _speakingMessageId.value = null
        }
    }

    fun stopSpeaking() {
        onSpeechFinishedCallback = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        _speakingMessageId.value = null
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        onSpeechFinishedCallback = null
        onFinalResultCallback = null
        stopListening()
        stopSpeaking()
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }
}
