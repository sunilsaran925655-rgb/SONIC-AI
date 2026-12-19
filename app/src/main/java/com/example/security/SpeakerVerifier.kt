package com.example.security

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

private const val TAG = "SpeakerVerifier"
private const val PREFS_NAME = "sonic_voiceprint_store"
private const val KEY_TEMPLATE = "owner_voiceprint_v2_csv"
private const val KEY_SAMPLE_COUNT = "owner_sample_count"
private const val KEY_TEMPLATE_VARIANCE = "owner_voiceprint_var_csv"

private const val SAMPLE_RATE = 16_000
private const val NUM_BANDS = 16
private const val VECTOR_SIZE = NUM_BANDS + 5 // 16 log bands + ZCR + centroid + pitchMean + pitchSpread + voicedRatio
private const val MIN_ENROLL_VOICED_FRAMES = 10
private const val MIN_VERIFY_VOICED_FRAMES = 10

data class VerificationResult(
    val verified: Boolean,
    val score: Float,
    val threshold: Float,
    val voicedFrames: Int,
    val verdict: AntiSpoofVerdict = AntiSpoofVerdict.REJECT_LOW_CONFIDENCE,
    val livenessScore: Float = 0f,
    val replayRisk: Float = 0f,
    val syntheticRisk: Float = 0f,
    val snrDb: Float = 0f,
    val syllableBursts: Int = 0,
    val duplicateCorrelation: Float = 0f,
    val usedUnprocessedMic: Boolean = false,
    val challengeMatched: Boolean = false,
    val spoofRisk: Float = 0f,
    val spoofFlagged: Boolean = false,
    val spoofReason: String? = null,
    val flags: List<String> = emptyList(),
    val errorMessage: String? = null,
)

data class EnrollmentCaptureResult(
    val success: Boolean,
    val sampleCount: Int,
    val energyLevel: Float,
    val qualityNote: String? = null,
    val usedUnprocessedMic: Boolean = false,
    val errorMessage: String? = null,
)

data class ExtractedVoiceProfile(
    val vector: FloatArray,
    val voicedFrames: Int,
    val avgEnergy: Float,
    val pitchContourHz: List<Double>,
)

/**
 * On-device acoustic speaker verification + anti-replay screening engine using Android AudioRecord
 * (zero paid APIs). Extracts a 21-feature normalized spectral/pitch/centroid template and stores
 * it strictly in private app storage.
 *
 * All verification decisions are fail-closed: low confidence, insufficient speech, replay cues,
 * synthetic/TTS cues, or duplicate audio hashes always deny owner access.
 */
class SpeakerVerifier(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val replayHistoryStore = ReplayHistoryStore(appContext)
    private val pendingSamples = mutableListOf<FloatArray>()

    fun supportsUnprocessedAudioSource(): Boolean {
        return try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        } catch (_: Exception) {
            false
        }
    }

    fun isEnrolled(): Boolean = loadTemplate() != null

    fun getEnrolledSampleCount(): Int = prefs.getInt(KEY_SAMPLE_COUNT, 0)

    fun resetPendingEnrollment() {
        pendingSamples.clear()
    }

    fun getPendingSampleCount(): Int = pendingSamples.size

    fun clearVoiceprint() {
        pendingSamples.clear()
        replayHistoryStore.clear()
        prefs.edit()
            .remove(KEY_TEMPLATE)
            .remove(KEY_TEMPLATE_VARIANCE)
            .remove(KEY_SAMPLE_COUNT)
            .apply()
    }

    suspend fun recordAndAddEnrollmentSample(
        durationMs: Int = 2800,
    ): EnrollmentCaptureResult = withContext(Dispatchers.IO) {
        val capture = capturePcm(durationMs)
            ?: return@withContext EnrollmentCaptureResult(
                success = false,
                sampleCount = pendingSamples.size,
                energyLevel = 0f,
                errorMessage = "Microphone could not capture audio. Check RECORD_AUDIO permission.",
            )

        val extracted = extractVoiceProfile(capture.pcm)
        if (extracted == null || extracted.voicedFrames < MIN_ENROLL_VOICED_FRAMES) {
            return@withContext EnrollmentCaptureResult(
                success = false,
                sampleCount = pendingSamples.size,
                energyLevel = extracted?.avgEnergy ?: 0f,
                usedUnprocessedMic = capture.usedUnprocessed,
                errorMessage = "Voice sample was too quiet or short. Speak clearly for ~3 seconds.",
            )
        }

        // Guard enrollment itself against clipped, replayed, or synthetic audio
        val quality = AntiSpoofAnalyzer.analyze(
            pcm = capture.pcm,
            sampleRate = SAMPLE_RATE,
            pitchContourHz = extracted.pitchContourHz,
            previousFingerprints = emptyList(),
        )
        if (quality.replayRisk >= 0.55f || quality.syntheticRisk >= 0.55f || quality.snrDb < 6f) {
            return@withContext EnrollmentCaptureResult(
                success = false,
                sampleCount = pendingSamples.size,
                energyLevel = extracted.avgEnergy,
                usedUnprocessedMic = capture.usedUnprocessed,
                errorMessage = quality.flags.firstOrNull()
                    ?: "Enrollment rejected: speak live in a quieter room without speaker playback.",
            )
        }

        // Require consistency across enrollment samples so different voices can't blend into one profile
        if (pendingSamples.isNotEmpty()) {
            val similarityToFirst = computeSimilarity(pendingSamples.first(), extracted.vector)
            if (similarityToFirst < 0.62f) {
                return@withContext EnrollmentCaptureResult(
                    success = false,
                    sampleCount = pendingSamples.size,
                    energyLevel = extracted.avgEnergy,
                    usedUnprocessedMic = capture.usedUnprocessed,
                    errorMessage = "Sample sounded too different from sample 1 (${(similarityToFirst * 100).toInt()}%). Use the same owner voice.",
                )
            }
        }

        pendingSamples.add(extracted.vector)
        // Store enrollment clip fingerprint so it can never be replayed back for login
        replayHistoryStore.recordFingerprint(quality.fingerprint)

        if (pendingSamples.size >= 3) {
            val averaged = FloatArray(VECTOR_SIZE)
            pendingSamples.forEach { sample ->
                for (i in 0 until VECTOR_SIZE) averaged[i] += sample[i]
            }
            for (i in 0 until VECTOR_SIZE) averaged[i] /= pendingSamples.size.toFloat()

            val variance = FloatArray(VECTOR_SIZE)
            pendingSamples.forEach { sample ->
                for (i in 0 until VECTOR_SIZE) {
                    val diff = sample[i] - averaged[i]
                    variance[i] += diff * diff
                }
            }
            for (i in 0 until VECTOR_SIZE) {
                variance[i] = sqrt(variance[i] / pendingSamples.size.toFloat()).coerceAtLeast(0.02f)
            }

            saveTemplate(averaged, variance, pendingSamples.size)
            val savedCount = pendingSamples.size
            pendingSamples.clear()
            EnrollmentCaptureResult(
                success = true,
                sampleCount = savedCount,
                energyLevel = extracted.avgEnergy,
                qualityNote = "SNR ${quality.snrDb.toInt()} dB • Liveness ${(quality.livenessScore * 100).toInt()}%",
                usedUnprocessedMic = capture.usedUnprocessed,
            )
        } else {
            EnrollmentCaptureResult(
                success = true,
                sampleCount = pendingSamples.size,
                energyLevel = extracted.avgEnergy,
                qualityNote = "SNR ${quality.snrDb.toInt()} dB • Liveness ${(quality.livenessScore * 100).toInt()}%",
                usedUnprocessedMic = capture.usedUnprocessed,
            )
        }
    }

    /**
     * Captures live PCM directly from AudioRecord and verifies:
     *  1) enrolled owner voiceprint similarity + intra-speaker consistency
     *  2) anti-replay DSP checks (loudspeaker rolloff, clipping, crest factor, echo ripple)
     *  3) synthetic / TTS checks (pitch jitter, digital silence gaps, spectral flatness)
     *  4) duplicate utterance replay detection via ReplayHistoryStore
     *  5) liveness & confidence thresholds (fail-closed)
     */
    suspend fun verifyLiveSpeaker(
        threshold: Float,
        antiSpoofEnabled: Boolean = true,
        challengeMatched: Boolean = false,
        requireChallengePass: Boolean = true,
        durationMs: Int = 2600,
    ): VerificationResult = withContext(Dispatchers.IO) {
        val ownerTemplate = loadTemplate()
            ?: return@withContext VerificationResult(
                verified = false,
                score = 0f,
                threshold = threshold,
                voicedFrames = 0,
                verdict = AntiSpoofVerdict.REJECT_LOW_CONFIDENCE,
                errorMessage = "Owner voiceprint is not enrolled yet.",
            )
        val ownerVariance = loadVariance()

        val capture = capturePcm(durationMs)
            ?: return@withContext VerificationResult(
                verified = false,
                score = 0f,
                threshold = threshold,
                voicedFrames = 0,
                verdict = AntiSpoofVerdict.REJECT_INSUFFICIENT_SPEECH,
                errorMessage = "Could not open microphone for live verification.",
            )

        val previousFingerprints = replayHistoryStore.loadFingerprints()
        val result = evaluatePcmVerification(
            pcm = capture.pcm,
            ownerTemplate = ownerTemplate,
            ownerVariance = ownerVariance,
            threshold = threshold,
            antiSpoofEnabled = antiSpoofEnabled,
            challengeMatched = challengeMatched,
            requireChallengePass = requireChallengePass,
            previousFingerprints = previousFingerprints,
            usedUnprocessedMic = capture.usedUnprocessed,
        )

        // Record compact fingerprint after voiced capture so replaying this exact clip fails next time
        val extracted = extractVoiceProfile(capture.pcm)
        if (extracted != null && extracted.voicedFrames >= MIN_VERIFY_VOICED_FRAMES) {
            val metrics = AntiSpoofAnalyzer.analyze(capture.pcm, SAMPLE_RATE, extracted.pitchContourHz, emptyList())
            if (metrics.fingerprint.size == AntiSpoofAnalyzer.FINGERPRINT_BINS) {
                replayHistoryStore.recordFingerprint(metrics.fingerprint)
            }
        }

        result
    }

    private data class CaptureData(val pcm: ShortArray, val usedUnprocessed: Boolean)

    @SuppressLint("MissingPermission")
    private fun capturePcm(durationMs: Int): CaptureData? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return null
        val totalSamples = (SAMPLE_RATE * durationMs) / 1000
        val useUnprocessed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && supportsUnprocessedAudioSource()
        val preferredSource = if (useUnprocessed) {
            MediaRecorder.AudioSource.UNPROCESSED
        } else {
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        }

        var usedUnprocessedActual = useUnprocessed
        var record = tryCreateAudioRecord(preferredSource, minBuf)
        if (record == null && useUnprocessed) {
            usedUnprocessedActual = false
            record = tryCreateAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, minBuf)
        }
        val activeRecord = record ?: return null

        return try {
            val buffer = ShortArray(totalSamples)
            var offset = 0
            activeRecord.startRecording()
            while (offset < totalSamples) {
                val read = activeRecord.read(buffer, offset, minOf(1024, totalSamples - offset))
                if (read <= 0) break
                offset += read
            }
            activeRecord.stop()
            if (offset < SAMPLE_RATE / 2) null else CaptureData(buffer.copyOf(offset), usedUnprocessedActual)
        } catch (e: Exception) {
            Log.e(TAG, "Audio capture error", e)
            null
        } finally {
            try {
                activeRecord.release()
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryCreateAudioRecord(audioSource: Int, minBuf: Int): AudioRecord? {
        return try {
            val r = AudioRecord(
                audioSource,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 4096),
            )
            if (r.state == AudioRecord.STATE_INITIALIZED) r else {
                r.release()
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "AudioRecord source $audioSource unavailable: ${e.message}")
            null
        }
    }

    private fun saveTemplate(vector: FloatArray, variance: FloatArray, sampleCount: Int) {
        val csv = vector.joinToString(",") { "%.5f".format(Locale.US, it) }
        val varCsv = variance.joinToString(",") { "%.5f".format(Locale.US, it) }
        prefs.edit()
            .putString(KEY_TEMPLATE, csv)
            .putString(KEY_TEMPLATE_VARIANCE, varCsv)
            .putInt(KEY_SAMPLE_COUNT, sampleCount)
            .apply()
    }

    private fun loadTemplate(): FloatArray? {
        val csv = prefs.getString(KEY_TEMPLATE, null) ?: return null
        val parts = csv.split(",")
        if (parts.size != VECTOR_SIZE) return null
        return try {
            FloatArray(VECTOR_SIZE) { i -> parts[i].toFloat() }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadVariance(): FloatArray? {
        val csv = prefs.getString(KEY_TEMPLATE_VARIANCE, null) ?: return null
        val parts = csv.split(",")
        if (parts.size != VECTOR_SIZE) return null
        return try {
            FloatArray(VECTOR_SIZE) { i -> parts[i].toFloat().coerceAtLeast(0.02f) }
        } catch (_: Exception) {
            null
        }
    }

    companion object {

        /**
         * Pure-Kotlin verification evaluator so DSP anti-replay, speaker similarity, duplicate hash,
         * and fail-closed uncertainty checks can be unit-tested thoroughly without an Android device.
         */
        fun evaluatePcmVerification(
            pcm: ShortArray,
            ownerTemplate: FloatArray,
            ownerVariance: FloatArray? = null,
            threshold: Float,
            antiSpoofEnabled: Boolean = true,
            challengeMatched: Boolean = false,
            requireChallengePass: Boolean = true,
            previousFingerprints: List<FloatArray> = emptyList(),
            usedUnprocessedMic: Boolean = false,
        ): VerificationResult {
            val extracted = extractVoiceProfile(pcm)
            if (extracted == null || extracted.voicedFrames < MIN_VERIFY_VOICED_FRAMES) {
                return VerificationResult(
                    verified = false,
                    score = 0f,
                    threshold = threshold,
                    voicedFrames = extracted?.voicedFrames ?: 0,
                    verdict = AntiSpoofVerdict.REJECT_INSUFFICIENT_SPEECH,
                    usedUnprocessedMic = usedUnprocessedMic,
                    challengeMatched = challengeMatched,
                    spoofFlagged = false,
                    errorMessage = "Insufficient clear speech detected. Speak the challenge phrase closer to the mic.",
                )
            }

            val metrics = AntiSpoofAnalyzer.analyze(
                pcm = pcm,
                sampleRate = SAMPLE_RATE,
                pitchContourHz = extracted.pitchContourHz,
                previousFingerprints = previousFingerprints,
            )

            val rawScore = computeSimilarity(ownerTemplate, extracted.vector, ownerVariance)
            val combinedSpoofRisk = maxOf(metrics.replayRisk, metrics.syntheticRisk)

            val verdict = when {
                antiSpoofEnabled && metrics.duplicateCorrelation >= 0.90f ->
                    AntiSpoofVerdict.REJECT_DUPLICATE_AUDIO
                antiSpoofEnabled && metrics.replayRisk >= 0.55f ->
                    AntiSpoofVerdict.REJECT_REPLAY
                antiSpoofEnabled && metrics.syntheticRisk >= 0.55f ->
                    AntiSpoofVerdict.REJECT_SYNTHETIC
                metrics.snrDb < 5.5f || metrics.syllableBursts < 2 ->
                    AntiSpoofVerdict.REJECT_INSUFFICIENT_SPEECH
                requireChallengePass && !challengeMatched ->
                    AntiSpoofVerdict.REJECT_CHALLENGE_MISMATCH
                rawScore < threshold ->
                    AntiSpoofVerdict.REJECT_SPEAKER_MISMATCH
                antiSpoofEnabled && (
                    metrics.livenessScore < 0.45f ||
                        (rawScore < threshold + 0.03f && (metrics.livenessScore < 0.62f || combinedSpoofRisk >= 0.35f))
                    ) -> AntiSpoofVerdict.REJECT_LOW_CONFIDENCE
                else -> AntiSpoofVerdict.PASS_LIVE
            }

            val spoofFlagged = verdict == AntiSpoofVerdict.REJECT_REPLAY ||
                verdict == AntiSpoofVerdict.REJECT_DUPLICATE_AUDIO ||
                verdict == AntiSpoofVerdict.REJECT_SYNTHETIC

            val spoofReason = when (verdict) {
                AntiSpoofVerdict.REJECT_DUPLICATE_AUDIO ->
                    "Matches a previously recorded utterance (${(metrics.duplicateCorrelation * 100).toInt()}%)"
                AntiSpoofVerdict.REJECT_REPLAY, AntiSpoofVerdict.REJECT_SYNTHETIC ->
                    metrics.flags.firstOrNull() ?: verdict.label
                AntiSpoofVerdict.REJECT_LOW_CONFIDENCE ->
                    "Borderline voice/liveness confidence — retry live or use Owner PIN"
                else -> null
            }

            return VerificationResult(
                verified = verdict.isPass,
                score = rawScore,
                threshold = threshold,
                voicedFrames = extracted.voicedFrames,
                verdict = verdict,
                livenessScore = metrics.livenessScore,
                replayRisk = metrics.replayRisk,
                syntheticRisk = metrics.syntheticRisk,
                snrDb = metrics.snrDb,
                syllableBursts = metrics.syllableBursts,
                duplicateCorrelation = metrics.duplicateCorrelation,
                usedUnprocessedMic = usedUnprocessedMic,
                challengeMatched = challengeMatched,
                spoofRisk = combinedSpoofRisk,
                spoofFlagged = spoofFlagged,
                spoofReason = spoofReason,
                flags = metrics.flags,
            )
        }

        fun extractVoiceProfile(pcm: ShortArray): ExtractedVoiceProfile? {
            val frameSize = 512
            val hop = 256
            if (pcm.size < frameSize * 2) return null

            val bandsAcc = DoubleArray(NUM_BANDS)
            val pitchList = mutableListOf<Double>()
            var zcrAcc = 0.0
            var centroidAcc = 0.0
            var energySum = 0.0
            var voicedFrames = 0

            // 16 logarithmically spaced center frequencies across 100 Hz .. 7200 Hz
            val targetFreqs = DoubleArray(NUM_BANDS) { idx ->
                100.0 * 72.0.pow(idx.toDouble() / (NUM_BANDS - 1).toDouble())
            }

            var pos = 0
            while (pos + frameSize <= pcm.size) {
                var frameEnergy = 0.0
                var zcr = 0
                for (i in 0 until frameSize) {
                    val s = pcm[pos + i].toDouble() / 32768.0
                    frameEnergy += s * s
                    if (i > 0 && ((pcm[pos + i] >= 0) != (pcm[pos + i - 1] >= 0))) {
                        zcr++
                    }
                }
                val rms = sqrt(frameEnergy / frameSize)
                energySum += rms

                if (rms > 0.018) {
                    voicedFrames++
                    zcrAcc += zcr.toDouble() / frameSize

                    var weightedFreqSum = 0.0
                    var magSum = 0.0
                    for (b in 0 until NUM_BANDS) {
                        val mag = goertzelMagnitude(pcm, pos, frameSize, targetFreqs[b])
                        bandsAcc[b] += ln(1.0 + mag * 12.0)
                        weightedFreqSum += mag * targetFreqs[b]
                        magSum += mag
                    }
                    if (magSum > 1e-6) {
                        centroidAcc += ((weightedFreqSum / magSum) / 7200.0).coerceIn(0.0, 1.0)
                    }

                    val pitchHz = estimatePitchHz(pcm, pos, frameSize)
                    if (pitchHz in 75.0..380.0) {
                        pitchList.add(pitchHz)
                    }
                }
                pos += hop
            }

            val totalFrames = maxOf(1, (pcm.size - frameSize) / hop + 1)
            val avgEnergy = (energySum / totalFrames).toFloat().coerceIn(0f, 1f)
            if (voicedFrames == 0) return null

            val vec = FloatArray(VECTOR_SIZE)
            var bandNormSq = 0.0
            for (b in 0 until NUM_BANDS) {
                val v = bandsAcc[b] / voicedFrames
                vec[b] = v.toFloat()
                bandNormSq += v * v
            }
            val bandNorm = sqrt(bandNormSq).coerceAtLeast(1e-6)
            for (b in 0 until NUM_BANDS) {
                vec[b] = (vec[b] / bandNorm).toFloat()
            }

            vec[NUM_BANDS] = (zcrAcc / voicedFrames).toFloat().coerceIn(0f, 1f)
            vec[NUM_BANDS + 1] = (centroidAcc / voicedFrames).toFloat().coerceIn(0f, 1f)

            if (pitchList.isNotEmpty()) {
                val meanPitch = pitchList.average()
                val variance = pitchList.map { (it - meanPitch) * (it - meanPitch) }.average()
                vec[NUM_BANDS + 2] = ((meanPitch - 70.0) / 310.0).toFloat().coerceIn(0f, 1f)
                vec[NUM_BANDS + 3] = (sqrt(variance) / 100.0).toFloat().coerceIn(0f, 1f)
            } else {
                vec[NUM_BANDS + 2] = 0.35f
                vec[NUM_BANDS + 3] = 0.05f
            }
            vec[NUM_BANDS + 4] = (voicedFrames.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)

            return ExtractedVoiceProfile(vec, voicedFrames, avgEnergy, pitchList)
        }

        fun computeSimilarity(
            owner: FloatArray,
            candidate: FloatArray,
            variance: FloatArray? = null,
        ): Float {
            if (owner.size != VECTOR_SIZE || candidate.size != VECTOR_SIZE) return 0f
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in 0 until NUM_BANDS) {
                dot += owner[i] * candidate[i]
                normA += owner[i] * owner[i]
                normB += candidate[i] * candidate[i]
            }
            val spectralCosine = (dot / (sqrt(normA) * sqrt(normB)).coerceAtLeast(1e-6))
                .coerceIn(0.0, 1.0)

            // Standardized distance bonus when multi-sample variance is enrolled
            val distancePenalty = if (variance != null && variance.size == VECTOR_SIZE) {
                var sumNormDiff = 0.0
                for (i in 0 until NUM_BANDS) {
                    val tol = variance[i].coerceIn(0.04f, 0.25f)
                    val z = abs(owner[i] - candidate[i]) / tol
                    sumNormDiff += z.coerceAtMost(4.0f)
                }
                ((sumNormDiff / NUM_BANDS) / 4.0).coerceIn(0.0, 1.0)
            } else 0.0

            val zcrScore = (1.0 - abs(owner[NUM_BANDS] - candidate[NUM_BANDS]) * 4.0).coerceIn(0.0, 1.0)
            val centroidScore = (1.0 - abs(owner[NUM_BANDS + 1] - candidate[NUM_BANDS + 1]) * 3.0).coerceIn(0.0, 1.0)
            val pitchScore = (1.0 - abs(owner[NUM_BANDS + 2] - candidate[NUM_BANDS + 2]) * 2.6).coerceIn(0.0, 1.0)

            val raw = (spectralCosine * 0.50) +
                ((1.0 - distancePenalty) * 0.14) +
                (pitchScore * 0.20) +
                (centroidScore * 0.10) +
                (zcrScore * 0.06)
            return raw.toFloat().coerceIn(0f, 1f)
        }

        private fun goertzelMagnitude(pcm: ShortArray, offset: Int, len: Int, freqHz: Double): Double {
            val k = (0.5 + (len * freqHz) / SAMPLE_RATE).toInt()
            val omega = (2.0 * PI * k) / len
            val coeff = 2.0 * cos(omega)
            var q0: Double
            var q1 = 0.0
            var q2 = 0.0
            for (i in 0 until len) {
                val window = 0.54 - 0.46 * cos((2.0 * PI * i) / (len - 1))
                val sample = (pcm[offset + i].toDouble() / 32768.0) * window
                q0 = coeff * q1 - q2 + sample
                q2 = q1
                q1 = q0
            }
            val power = q1 * q1 + q2 * q2 - q1 * q2 * coeff
            return sqrt(power.coerceAtLeast(0.0)) / len
        }

        private fun estimatePitchHz(pcm: ShortArray, offset: Int, len: Int): Double {
            val minLag = SAMPLE_RATE / 380
            val maxLag = minOf(len / 2, SAMPLE_RATE / 75)
            var bestLag = -1
            var bestCorr = 0.0
            var zeroLagEnergy = 0.0
            var j = 0
            while (j < len) {
                val s = pcm[offset + j].toDouble() / 32768.0
                zeroLagEnergy += s * s
                j += 2
            }
            if (zeroLagEnergy < 1e-5) return 0.0

            for (lag in minLag..maxLag) {
                var corr = 0.0
                var i = 0
                while (i < len - lag) {
                    corr += (pcm[offset + i].toDouble() / 32768.0) *
                        (pcm[offset + i + lag].toDouble() / 32768.0)
                    i += 2
                }
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestLag = lag
                }
            }
            // Require periodicity strength so unvoiced noise isn't misread as pitch
            val periodicity = bestCorr / zeroLagEnergy
            return if (bestLag > 0 && periodicity > 0.30) {
                SAMPLE_RATE.toDouble() / bestLag.toDouble()
            } else 0.0
        }
    }
}
