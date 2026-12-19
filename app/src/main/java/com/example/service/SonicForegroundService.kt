package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AmbientAudioAnalyzer
import com.example.ai.AmbientReading
import com.example.ai.AmbientRecordingStore
import com.example.ai.InterruptionPolicy
import com.example.ai.WavRecordingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private const val TAG = "SonicForegroundService"
private const val CHANNEL_ID = "sonic_assistant_wake_channel"
private const val NOTIFICATION_ID = 4109

const val ACTION_START_WAKE = "com.example.action.START_WAKE"
const val ACTION_STOP_WAKE = "com.example.action.STOP_WAKE"
const val ACTION_START_AMBIENT = "com.example.action.START_AMBIENT"
const val ACTION_PAUSE_AMBIENT = "com.example.action.PAUSE_AMBIENT"
const val ACTION_RESUME_AMBIENT = "com.example.action.RESUME_AMBIENT"
const val ACTION_START_RECORDING_WITH_CONSENT = "com.example.action.START_RECORDING_WITH_CONSENT"
const val ACTION_STOP_RECORDING = "com.example.action.STOP_RECORDING"

const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
const val EXTRA_INTERRUPTION_POLICY = "extra_interruption_policy"

enum class BackgroundServiceStatus {
    STOPPED,
    LISTENING_WAKE,
    LISTENING_AMBIENT,
    PAUSED_AMBIENT,
    RECORDING_WITH_CONSENT,
    TRIGGERED,
    MIC_UNAVAILABLE,
}

object SonicServiceState {
    private val _status = MutableStateFlow(BackgroundServiceStatus.STOPPED)
    val status: StateFlow<BackgroundServiceStatus> = _status.asStateFlow()

    private val _ambientLevel = MutableStateFlow(0f)
    val ambientLevel: StateFlow<Float> = _ambientLevel.asStateFlow()

    private val _lastTriggerTimeMs = MutableStateFlow(0L)
    val lastTriggerTimeMs: StateFlow<Long> = _lastTriggerTimeMs.asStateFlow()

    private val _wakePhrase = MutableStateFlow("Hello SONIC")
    val wakePhrase: StateFlow<String> = _wakePhrase.asStateFlow()

    private val _ambientReading = MutableStateFlow<AmbientReading?>(null)
    val ambientReading: StateFlow<AmbientReading?> = _ambientReading.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _lastProactiveAlert = MutableStateFlow<String?>(null)
    val lastProactiveAlert: StateFlow<String?> = _lastProactiveAlert.asStateFlow()

    private val _recordingsRevision = MutableStateFlow(0)
    val recordingsRevision: StateFlow<Int> = _recordingsRevision.asStateFlow()

    fun update(status: BackgroundServiceStatus, ambient: Float = _ambientLevel.value) {
        _status.value = status
        _ambientLevel.value = ambient
    }

    fun setWakePhrase(phrase: String) {
        _wakePhrase.value = phrase
    }

    fun updateAmbientReading(reading: AmbientReading) {
        _ambientReading.value = reading
        _ambientLevel.value = reading.energyNormalized
    }

    fun setPaused(paused: Boolean) {
        _isPaused.value = paused
    }

    fun setRecording(recording: Boolean, durationMs: Long = 0L) {
        _isRecording.value = recording
        _recordingDurationMs.value = durationMs
    }

    fun setRecordingDuration(durationMs: Long) {
        _recordingDurationMs.value = durationMs
    }

    fun notifyProactiveAlert(message: String) {
        _lastProactiveAlert.value = message
    }

    fun clearProactiveAlert() {
        _lastProactiveAlert.value = null
    }

    fun bumpRecordingsRevision() {
        _recordingsRevision.value += 1
    }

    fun markTriggered() {
        _lastTriggerTimeMs.value = System.currentTimeMillis()
        _status.value = BackgroundServiceStatus.TRIGGERED
    }

    fun resetStopped() {
        _status.value = BackgroundServiceStatus.STOPPED
        _ambientLevel.value = 0f
        _isPaused.value = false
        _isRecording.value = false
        _recordingDurationMs.value = 0L
        _ambientReading.value = null
    }
}

/**
 * Play-compliant Android microphone Foreground Service providing:
 * 1. Background wake-word acoustic energy gate.
 * 2. Continuous local-only Ambient Situation Awareness (zero cloud upload, zero paid APIs).
 * 3. Consent-gated local WAV recording with distinct persistent notification and Pause/Stop controls.
 */
class SonicForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var activeWakePhrase: String = "Hello SONIC"
    private var ambientModeActive: Boolean = false

    @Volatile
    private var isPausedFlag: Boolean = false

    @Volatile
    private var currentPolicy: InterruptionPolicy = InterruptionPolicy.URGENT_AND_ADDRESSED

    @Volatile
    private var recordingSession: WavRecordingSession? = null

    private val recordingLock = Any()
    private val ambientAnalyzer = AmbientAudioAnalyzer(sampleRate = AmbientRecordingStore.SAMPLE_RATE)
    private lateinit var recordingStore: AmbientRecordingStore
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        recordingStore = AmbientRecordingStore(applicationContext)
        currentPolicy = recordingStore.settings.value.interruptionPolicy
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_WAKE -> {
                stopMonitoringAndSelf()
                return START_NOT_STICKY
            }

            ACTION_PAUSE_AMBIENT -> {
                isPausedFlag = true
                closeRecordingSession()
                releasePartialWakeLock()
                SonicServiceState.setPaused(true)
                SonicServiceState.update(BackgroundServiceStatus.PAUSED_AMBIENT, 0f)
                updateNotification(
                    title = "SONIC AI Listening Paused",
                    contentText = "Microphone paused — tap Resume to continue.",
                    showPauseResume = true,
                    paused = true,
                )
                return START_STICKY
            }

            ACTION_RESUME_AMBIENT -> {
                isPausedFlag = false
                acquirePartialWakeLock()
                SonicServiceState.setPaused(false)
                val nextStatus = if (ambientModeActive) {
                    BackgroundServiceStatus.LISTENING_AMBIENT
                } else {
                    BackgroundServiceStatus.LISTENING_WAKE
                }
                SonicServiceState.update(nextStatus, SonicServiceState.ambientLevel.value)
                updateNotification(
                    title = if (ambientModeActive) "SONIC AI Ambient Listening" else "SONIC AI Active",
                    contentText = if (ambientModeActive) {
                        "Local analysis only — no audio saved."
                    } else {
                        "Energy gate active for \"$activeWakePhrase\" (not keyword ML)"
                    },
                    showPauseResume = ambientModeActive,
                    paused = false,
                )
                return START_STICKY
            }

            ACTION_STOP_RECORDING -> {
                closeRecordingSession()
                if (ambientModeActive && !isPausedFlag) {
                    SonicServiceState.update(BackgroundServiceStatus.LISTENING_AMBIENT, SonicServiceState.ambientLevel.value)
                    updateNotification(
                        title = "SONIC AI Ambient Listening",
                        contentText = "Recording stopped & saved locally. Local analysis active.",
                        showPauseResume = true,
                        paused = false,
                    )
                }
                return START_STICKY
            }

            ACTION_START_RECORDING_WITH_CONSENT -> {
                if (!hasMicPermission()) {
                    SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!recordingStore.isConsentConfirmed()) {
                    Log.w(TAG, "Refusing to start recording without explicit consent confirmation")
                    return START_STICKY
                }
                ambientModeActive = true
                isPausedFlag = false
                SonicServiceState.setPaused(false)
                currentPolicy = recordingStore.settings.value.interruptionPolicy
                if (!enterForeground(
                        title = "SONIC AI RECORDING (With Consent)",
                        contentText = "Saving locally only. Notify nearby people. Tap Stop anytime.",
                        showPauseResume = true,
                        paused = false,
                    )
                ) {
                    return START_NOT_STICKY
                }
                openRecordingSession()
                ensureAudioMonitorLoop()
                return START_STICKY
            }

            ACTION_START_AMBIENT -> {
                if (!hasMicPermission()) {
                    SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ambientModeActive = true
                isPausedFlag = false
                SonicServiceState.setPaused(false)
                intent.getStringExtra(EXTRA_INTERRUPTION_POLICY)?.let {
                    currentPolicy = InterruptionPolicy.fromCode(it)
                } ?: run {
                    currentPolicy = recordingStore.settings.value.interruptionPolicy
                }
                if (!enterForeground(
                        title = "SONIC AI Ambient Listening",
                        contentText = "Analyzing locally — no audio saved or uploaded.",
                        showPauseResume = true,
                        paused = false,
                    )
                ) {
                    return START_NOT_STICKY
                }
                ensureAudioMonitorLoop()
                return START_STICKY
            }

            else -> {
                if (!hasMicPermission()) {
                    Log.w(TAG, "Cannot start microphone foreground service without RECORD_AUDIO")
                    SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ambientModeActive = false
                isPausedFlag = false
                SonicServiceState.setPaused(false)
                activeWakePhrase = intent?.getStringExtra(EXTRA_WAKE_PHRASE)
                    ?.takeIf { it.isNotBlank() } ?: "Hello SONIC"
                SonicServiceState.setWakePhrase(activeWakePhrase)

                if (!enterForeground(
                        title = "SONIC AI Active",
                        contentText = "Energy gate active for \"$activeWakePhrase\" (not keyword ML)",
                        showPauseResume = false,
                        paused = false,
                    )
                ) {
                    return START_NOT_STICKY
                }
                ensureAudioMonitorLoop()
                return START_STICKY
            }
        }
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun enterForeground(
        title: String,
        contentText: String,
        showPauseResume: Boolean,
        paused: Boolean,
    ): Boolean {
        val notification = buildNotification(title, contentText, showPauseResume, paused)
        return try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enter foreground microphone mode", e)
            SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
            stopSelf()
            false
        }
    }

    private fun openRecordingSession() {
        synchronized(recordingLock) {
            if (recordingSession != null) return
            val session = recordingStore.openConsentRecordingSession()
            if (session != null) {
                recordingSession = session
                SonicServiceState.setRecording(true, 0L)
                SonicServiceState.update(BackgroundServiceStatus.RECORDING_WITH_CONSENT, SonicServiceState.ambientLevel.value)
            }
        }
    }

    private fun closeRecordingSession() {
        var didClose = false
        synchronized(recordingLock) {
            val session = recordingSession
            if (session != null) {
                session.close()
                recordingSession = null
                didClose = true
            }
        }
        SonicServiceState.setRecording(false, 0L)
        if (didClose) {
            recordingStore.refreshRecordings()
            SonicServiceState.bumpRecordingsRevision()
        }
    }

    private fun acquirePartialWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SonicAI:AmbientMonitorWakeLock",
            ).apply {
                setReferenceCounted(false)
                // Safety cap: 2 hours max per active session so battery cannot drain indefinitely
                acquire(2 * 60 * 60 * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Partial wake lock unavailable", e)
        }
    }

    private fun releasePartialWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureAudioMonitorLoop() {
        if (monitorJob?.isActive == true) return
        acquirePartialWakeLock()
        ambientAnalyzer.reset()
        SonicServiceState.update(
            when {
                SonicServiceState.isRecording.value -> BackgroundServiceStatus.RECORDING_WITH_CONSENT
                ambientModeActive -> BackgroundServiceStatus.LISTENING_AMBIENT
                else -> BackgroundServiceStatus.LISTENING_WAKE
            },
            0f,
        )

        monitorJob = serviceScope.launch {
            val sampleRate = AmbientRecordingStore.SAMPLE_RATE
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) {
                SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                return@launch
            }

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf * 2, 4096),
                )
            } catch (e: Exception) {
                Log.w(TAG, "Background AudioRecord unavailable", e)
                SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
                return@launch
            }

            val buffer = ShortArray(1024) // ~64ms at 16 kHz
            var sustainedLoudFrames = 0
            var lastTrigger = 0L
            var lastNotifRefresh = 0L

            try {
                recorder.startRecording()
                while (isActive) {
                    if (isPausedFlag) {
                        delay(160L)
                        continue
                    }

                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read <= 0) {
                        delay(80L)
                        continue
                    }

                    val now = System.currentTimeMillis()

                    if (ambientModeActive) {
                        val policy = recordingStore.settings.value.interruptionPolicy
                        currentPolicy = policy
                        val reading = ambientAnalyzer.analyzeFrame(
                            samples = buffer,
                            sampleCount = read,
                            policy = policy,
                            nowMs = now,
                        )
                        SonicServiceState.updateAmbientReading(reading)

                        var isCurrentlyRecording = false
                        var elapsedMs = 0L
                        synchronized(recordingLock) {
                            val session = recordingSession
                            if (session != null) {
                                session.writePcm(buffer, read)
                                isCurrentlyRecording = true
                                elapsedMs = session.elapsedMs()
                            }
                        }

                        if (isCurrentlyRecording) {
                            SonicServiceState.setRecordingDuration(elapsedMs)
                            SonicServiceState.update(BackgroundServiceStatus.RECORDING_WITH_CONSENT, reading.energyNormalized)
                            if (now - lastNotifRefresh >= 2000L) {
                                lastNotifRefresh = now
                                updateNotification(
                                    title = "SONIC AI RECORDING (${AmbientRecordingStore.formatDuration(elapsedMs)})",
                                    contentText = "Saved locally with consent • ${reading.environment.labelEn}",
                                    showPauseResume = true,
                                    paused = false,
                                )
                            }
                        } else {
                            SonicServiceState.update(BackgroundServiceStatus.LISTENING_AMBIENT, reading.energyNormalized)
                            if (reading.shouldNotifyUser) {
                                SonicServiceState.notifyProactiveAlert(reading.evidenceEn)
                                updateNotification(
                                    title = "SONIC AI Alert (Estimate)",
                                    contentText = reading.evidenceEn,
                                    showPauseResume = true,
                                    paused = false,
                                )
                                lastNotifRefresh = now
                            } else if (now - lastNotifRefresh >= 3000L) {
                                lastNotifRefresh = now
                                updateNotification(
                                    title = "SONIC AI Ambient Listening",
                                    contentText = "${reading.environment.labelEn} • No audio saved",
                                    showPauseResume = true,
                                    paused = false,
                                )
                            }
                        }
                    } else {
                        // Original lightweight wake-word acoustic gate
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble() / 32768.0
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read).toFloat().coerceIn(0f, 1f)
                        val normalized = (rms * 5.0f).coerceIn(0f, 1f)

                        if (rms > 0.085f) {
                            sustainedLoudFrames++
                        } else {
                            sustainedLoudFrames = (sustainedLoudFrames - 1).coerceAtLeast(0)
                        }

                        if (sustainedLoudFrames >= 4 && (now - lastTrigger) > 6000L) {
                            sustainedLoudFrames = 0
                            lastTrigger = now
                            SonicServiceState.markTriggered()
                            updateNotification(
                                title = "SONIC AI Active",
                                contentText = "Wake voice detected — tap to speak to SONIC AI",
                                showPauseResume = false,
                                paused = false,
                            )
                            delay(1800L)
                            SonicServiceState.update(BackgroundServiceStatus.LISTENING_WAKE, normalized)
                            updateNotification(
                                title = "SONIC AI Active",
                                contentText = "Listening for \"$activeWakePhrase\"",
                                showPauseResume = false,
                                paused = false,
                            )
                        } else {
                            SonicServiceState.update(BackgroundServiceStatus.LISTENING_WAKE, normalized)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio monitoring loop stopped", e)
                SonicServiceState.update(BackgroundServiceStatus.MIC_UNAVAILABLE, 0f)
            } finally {
                closeRecordingSession()
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                try {
                    recorder.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopMonitoringAndSelf() {
        closeRecordingSession()
        releasePartialWakeLock()
        monitorJob?.cancel()
        monitorJob = null
        ambientModeActive = false
        isPausedFlag = false
        SonicServiceState.resetStopped()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        closeRecordingSession()
        releasePartialWakeLock()
        monitorJob?.cancel()
        serviceScope.cancel()
        SonicServiceState.resetStopped()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SONIC AI Background Assistant",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active while SONIC AI listens for your wake phrase or runs local ambient awareness."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        title: String,
        contentText: String,
        showPauseResume: Boolean,
        paused: Boolean,
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WAKE_TRIGGERED, !ambientModeActive)
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, SonicForegroundService::class.java).apply {
            action = ACTION_STOP_WAKE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)

        if (showPauseResume) {
            val toggleActionIntent = Intent(this, SonicForegroundService::class.java).apply {
                action = if (paused) ACTION_RESUME_AMBIENT else ACTION_PAUSE_AMBIENT
            }
            val togglePendingIntent = PendingIntent.getService(
                this,
                2,
                toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, if (paused) "Resume" else "Pause", togglePendingIntent)
        }

        return builder
            .addAction(0, "Stop", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(
        title: String,
        contentText: String,
        showPauseResume: Boolean,
        paused: Boolean,
    ) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification(title, contentText, showPauseResume, paused))
        } catch (_: Exception) {
        }
    }

    companion object {
        fun start(context: Context, wakePhrase: String) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_START_WAKE
                putExtra(EXTRA_WAKE_PHRASE, wakePhrase)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startAmbient(context: Context, policy: InterruptionPolicy) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_START_AMBIENT
                putExtra(EXTRA_INTERRUPTION_POLICY, policy.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseAmbient(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_PAUSE_AMBIENT
            }
            context.startService(intent)
        }

        fun resumeAmbient(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_RESUME_AMBIENT
            }
            context.startService(intent)
        }

        fun startRecordingWithConsent(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_START_RECORDING_WITH_CONSENT
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_STOP_RECORDING
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SonicForegroundService::class.java).apply {
                action = ACTION_STOP_WAKE
            }
            context.startService(intent)
        }
    }
}
