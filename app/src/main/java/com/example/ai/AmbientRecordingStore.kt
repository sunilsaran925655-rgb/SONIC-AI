package com.example.ai

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class AmbientRecordingItem(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val createdAtMs: Long,
)

data class AmbientSettingsState(
    val interruptionPolicy: InterruptionPolicy = InterruptionPolicy.URGENT_AND_ADDRESSED,
    val autoAdaptFromAmbient: Boolean = true,
    val recordingConsentConfirmed: Boolean = false,
)

/**
 * Local-only consent flag, ambient policy store, and WAV file manager.
 * Guarantees:
 * - Raw audio is NEVER written unless recordingConsentConfirmed == true.
 * - Recordings remain strictly inside app-private filesDir/ambient_recordings/.
 * - Zero cloud uploads and zero external storage permissions required.
 */
class AmbientRecordingStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val recordingsDir: File by lazy {
        File(appContext.filesDir, DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AmbientSettingsState> = _settings.asStateFlow()

    private val _recordings = MutableStateFlow<List<AmbientRecordingItem>>(emptyList())
    val recordings: StateFlow<List<AmbientRecordingItem>> = _recordings.asStateFlow()

    init {
        refreshRecordings()
    }

    private fun readSettings(): AmbientSettingsState {
        return AmbientSettingsState(
            interruptionPolicy = InterruptionPolicy.fromCode(
                prefs.getString(KEY_POLICY, InterruptionPolicy.URGENT_AND_ADDRESSED.name)
            ),
            autoAdaptFromAmbient = prefs.getBoolean(KEY_AUTO_ADAPT, true),
            recordingConsentConfirmed = prefs.getBoolean(KEY_CONSENT_CONFIRMED, false),
        )
    }

    fun setInterruptionPolicy(policy: InterruptionPolicy) {
        prefs.edit().putString(KEY_POLICY, policy.name).apply()
        _settings.value = _settings.value.copy(interruptionPolicy = policy)
    }

    fun setAutoAdaptFromAmbient(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ADAPT, enabled).apply()
        _settings.value = _settings.value.copy(autoAdaptFromAmbient = enabled)
    }

    fun setRecordingConsentConfirmed(confirmed: Boolean) {
        prefs.edit().putBoolean(KEY_CONSENT_CONFIRMED, confirmed).apply()
        _settings.value = _settings.value.copy(recordingConsentConfirmed = confirmed)
    }

    fun isConsentConfirmed(): Boolean = prefs.getBoolean(KEY_CONSENT_CONFIRMED, false)

    fun refreshRecordings() {
        val files = recordingsDir.listFiles { f -> f.isFile && f.name.endsWith(".wav", ignoreCase = true) }
            .orEmpty()
            .sortedByDescending { it.lastModified() }

        _recordings.value = files.map { file ->
            val dataBytes = (file.length() - WAV_HEADER_SIZE).coerceAtLeast(0L)
            val durationMs = (dataBytes * 1000L) / (SAMPLE_RATE * BYTES_PER_SAMPLE)
            AmbientRecordingItem(
                fileName = file.name,
                absolutePath = file.absolutePath,
                sizeBytes = file.length(),
                durationMs = durationMs,
                createdAtMs = file.lastModified(),
            )
        }
    }

    /**
     * Opens a new local WAV recording ONLY if explicit consent has been confirmed.
     * Returns null when consent has not been granted.
     */
    fun openConsentRecordingSession(): WavRecordingSession? {
        if (!isConsentConfirmed()) return null
        val fileName = "sonic_rec_${System.currentTimeMillis()}.wav"
        val target = File(recordingsDir, fileName)
        return try {
            WavRecordingSession(target, SAMPLE_RATE)
        } catch (_: Exception) {
            null
        }
    }

    fun deleteRecording(fileName: String): Boolean {
        val safeName = File(fileName).name
        if (safeName != fileName || !safeName.endsWith(".wav", ignoreCase = true)) return false
        val target = File(recordingsDir, safeName)
        val deleted = if (target.exists() && target.canonicalPath.startsWith(recordingsDir.canonicalPath)) {
            target.delete()
        } else {
            false
        }
        refreshRecordings()
        return deleted
    }

    fun deleteAllRecordings(): Int {
        var count = 0
        recordingsDir.listFiles { f -> f.isFile && f.name.endsWith(".wav", ignoreCase = true) }
            .orEmpty()
            .forEach { file ->
                if (file.delete()) count++
            }
        refreshRecordings()
        return count
    }

    companion object {
        private const val PREFS_NAME = "sonic_ambient_prefs"
        private const val DIR_NAME = "ambient_recordings"
        private const val KEY_POLICY = "interruption_policy"
        private const val KEY_AUTO_ADAPT = "auto_adapt_from_ambient"
        private const val KEY_CONSENT_CONFIRMED = "recording_consent_confirmed"
        const val SAMPLE_RATE = 16_000
        private const val BYTES_PER_SAMPLE = 2 // PCM 16-bit mono
        private const val WAV_HEADER_SIZE = 44L

        fun formatDuration(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            return "%02d:%02d".format(m, s)
        }

        fun formatSizeBytes(bytes: Long): String {
            return when {
                bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576f)
                bytes >= 1024L -> "%d KB".format((bytes / 1024L).coerceAtLeast(1L))
                else -> "$bytes B"
            }
        }
    }
}

/**
 * Streams 16 kHz mono PCM-16 samples to a standards-compliant WAV file in app-private storage.
 */
class WavRecordingSession(
    val file: File,
    private val sampleRate: Int,
) : Closeable {
    private val raf = RandomAccessFile(file, "rw")
    private var dataBytesWritten: Long = 0L
    private var closed: Boolean = false
    private val startedAtMs: Long = System.currentTimeMillis()

    init {
        raf.setLength(0L)
        raf.write(ByteArray(44)) // Placeholder RIFF header finalized on close()
    }

    fun writePcm(samples: ShortArray, sampleCount: Int) {
        if (closed || sampleCount <= 0) return
        val byteBuffer = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            byteBuffer.putShort(samples[i])
        }
        val bytes = byteBuffer.array()
        raf.write(bytes)
        dataBytesWritten += bytes.size.toLong()
    }

    fun elapsedMs(): Long = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

    override fun close() {
        if (closed) return
        closed = true
        try {
            writeWavHeader(dataBytesWritten)
        } catch (_: Exception) {
        }
        try {
            raf.close()
        } catch (_: Exception) {
        }
    }

    private fun writeWavHeader(dataSize: Long) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = dataSize + 36L

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize.toInt())
        }.array()

        raf.seek(0L)
        raf.write(header)
    }
}
