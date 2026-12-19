package com.example.ai

import com.example.data.PersonalityMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

enum class AmbientEnvironment(
    val labelEn: String,
    val labelHi: String,
) {
    QUIET("Quiet room", "शांत माहौल"),
    BACKGROUND_NOISE("Background noise", "आस-पास का शोर"),
    CONVERSATION("Nearby conversation (est.)", "आस-पास बातचीत (अनुमान)"),
    LAUGHTER_BURST("Playful / laughter burst (est.)", "हँसी / मस्ती की आवाज़ (अनुमान)"),
    LOUD_URGENT("Loud / urgent spike (est.)", "तेज़ / आपातकालीन आवाज़ (अनुमान)"),
    SOFT_LOW("Soft / low-energy voice (est.)", "धीमी आवाज़ (अनुमान)"),
    ENVIRONMENT_CHANGE("Environment shifted (est.)", "माहौल में बदलाव (अनुमान)"),
    UNCLEAR("Unclear acoustics", "अस्पष्ट ध्वनि"),
}

enum class InterruptionPolicy(
    val labelEn: String,
    val labelHi: String,
    val detailEn: String,
    val detailHi: String,
) {
    ONLY_WHEN_ADDRESSED(
        labelEn = "Only when addressed",
        labelHi = "केवल बुलाने पर",
        detailEn = "Never interrupt nearby conversations automatically",
        detailHi = "आस-पास की बातचीत में कभी बीच में नहीं बोलेगा",
    ),
    URGENT_AND_ADDRESSED(
        labelEn = "Urgent + Addressed",
        labelHi = "आपातकाल + बुलाने पर",
        detailEn = "Only alert on sustained loud/urgent spikes (cooldown protected)",
        detailHi = "केवल तेज़ आपातकालीन आवाज़ पर ही शांत सूचना",
    ),
    PROACTIVE_CAREFUL(
        labelEn = "Careful proactive",
        labelHi = "सतर्क सुझाव",
        detailEn = "Alert on urgent spikes or sudden loud environment shifts only",
        detailHi = "केवल तेज़ बदलाव या आपातकाल में सीमित सूचना",
    );

    companion object {
        fun fromCode(raw: String?): InterruptionPolicy =
            entries.firstOrNull { it.name == raw } ?: URGENT_AND_ADDRESSED
    }
}

/**
 * On-device acoustic estimate derived strictly from local PCM energy, zero-crossing rate,
 * lightweight Goertzel frequency bands, and envelope rhythm.
 * Confidence is intentionally capped because acoustic heuristics never guarantee emotion certainty.
 */
data class AmbientReading(
    val environment: AmbientEnvironment,
    val rmsDb: Float,
    val energyNormalized: Float,
    val zcr: Float,
    val spectralCentroidHz: Float,
    val speechDutyCycle: Float,
    val burstScore: Float,
    val noiseFloorDb: Float,
    val confidence: Float,
    val estimatedMode: PersonalityMode,
    val evidenceEn: String,
    val evidenceHi: String,
    val shouldNotifyUser: Boolean,
    val timestampMs: Long,
) {
    val isCertaintyDisclaimerRequired: Boolean = true
}

/**
 * Pure-Kotlin, zero-Android-dependency real-time acoustic analyzer and smart interruption gate.
 * Processes 16 kHz mono PCM-16 frames entirely locally with zero network or paid API calls.
 */
class AmbientAudioAnalyzer(
    private val sampleRate: Int = 16_000,
    private val minNotifyIntervalMs: Long = 45_000L,
) {
    private val probeFrequencies = floatArrayOf(180f, 340f, 620f, 1050f, 1650f, 2400f, 3500f, 5000f)

    private val recentDb = ArrayDeque<Float>()
    private val recentSpeech = ArrayDeque<Boolean>()
    private val recentEnergy = ArrayDeque<Float>()
    private val windowCapacity = 32 // ~2 seconds at 64 ms frames

    private var noiseFloorDb: Float = -54f
    private var baselineDb: Float = -50f
    private var baselineInitialized: Boolean = false
    private var lastNotifyMs: Long = Long.MIN_VALUE / 4
    private var consecutiveUrgentFrames: Int = 0
    private var consecutiveShiftFrames: Int = 0
    private var consecutiveSoftFrames: Int = 0

    fun reset() {
        recentDb.clear()
        recentSpeech.clear()
        recentEnergy.clear()
        noiseFloorDb = -54f
        baselineDb = -50f
        baselineInitialized = false
        lastNotifyMs = Long.MIN_VALUE / 4
        consecutiveUrgentFrames = 0
        consecutiveShiftFrames = 0
        consecutiveSoftFrames = 0
    }

    fun analyzeFrame(
        samples: ShortArray,
        sampleCount: Int = samples.size,
        policy: InterruptionPolicy = InterruptionPolicy.URGENT_AND_ADDRESSED,
        nowMs: Long = System.currentTimeMillis(),
    ): AmbientReading {
        val count = sampleCount.coerceIn(0, samples.size)
        if (count == 0) {
            return AmbientReading(
                environment = AmbientEnvironment.UNCLEAR,
                rmsDb = -60f,
                energyNormalized = 0f,
                zcr = 0f,
                spectralCentroidHz = 0f,
                speechDutyCycle = 0f,
                burstScore = 0f,
                noiseFloorDb = noiseFloorDb,
                confidence = 0.2f,
                estimatedMode = PersonalityMode.FRIENDLY,
                evidenceEn = "No audio frame available yet.",
                evidenceHi = "अभी ऑडियो सिग्नल उपलब्ध नहीं है।",
                shouldNotifyUser = false,
                timestampMs = nowMs,
            )
        }

        var sumSq = 0.0
        var peak = 0.0
        var zeroCrossings = 0
        var prevSign = samples[0] >= 0

        for (i in 0 until count) {
            val s = samples[i].toDouble() / 32768.0
            sumSq += s * s
            val a = abs(s)
            if (a > peak) peak = a
            val sign = samples[i] >= 0
            if (i > 0 && sign != prevSign) zeroCrossings++
            prevSign = sign
        }

        val rms = sqrt(sumSq / count).toFloat().coerceIn(0f, 1f)
        val rmsDb = (20.0 * log10(rms.coerceAtLeast(1e-4f).toDouble())).toFloat().coerceIn(-75f, 0f)
        val energyNormalized = ((rmsDb + 60f) / 50f).coerceIn(0f, 1f)
        val zcr = (zeroCrossings.toFloat() / count.toFloat()).coerceIn(0f, 1f)
        val crestFactor = if (rms > 1e-4f) (peak.toFloat() / rms) else 1f
        val centroidHz = estimateSpectralCentroid(samples, count)

        if (!baselineInitialized) {
            noiseFloorDb = rmsDb.coerceIn(-68f, -32f)
            baselineDb = rmsDb.coerceIn(-64f, -24f)
            baselineInitialized = true
        } else {
            // Adapt noise floor quickly downward, slowly upward
            noiseFloorDb = if (rmsDb < noiseFloorDb) {
                noiseFloorDb * 0.85f + rmsDb * 0.15f
            } else if (rmsDb < noiseFloorDb + 8f) {
                noiseFloorDb * 0.985f + rmsDb * 0.015f
            } else {
                noiseFloorDb
            }.coerceIn(-72f, -22f)

            baselineDb = (baselineDb * 0.97f + rmsDb * 0.03f).coerceIn(-68f, -12f)
        }

        val snrDb = rmsDb - noiseFloorDb
        val isSpeechLike = rms >= 0.015f &&
            snrDb >= 7.5f &&
            centroidHz in 220f..3700f &&
            zcr in 0.02f..0.38f

        pushRolling(recentDb, rmsDb)
        pushRolling(recentSpeech, isSpeechLike)
        pushRolling(recentEnergy, energyNormalized)

        val speechDuty = if (recentSpeech.isNotEmpty()) {
            recentSpeech.count { it }.toFloat() / recentSpeech.size.toFloat()
        } else 0f

        val avgRecentDb = if (recentDb.isNotEmpty()) recentDb.average().toFloat() else rmsDb
        val deltaFromBaseline = avgRecentDb - baselineDb
        val burstScore = computeBurstScore(recentEnergy)

        val isLoudUrgentNow = rmsDb >= -11.5f && (crestFactor >= 2.2f || snrDb >= 28f)
        if (isLoudUrgentNow) {
            consecutiveUrgentFrames++
        } else {
            consecutiveUrgentFrames = (consecutiveUrgentFrames - 1).coerceAtLeast(0)
        }

        val isEnvShiftNow = recentDb.size >= 8 && abs(deltaFromBaseline) >= 13f
        if (isEnvShiftNow) {
            consecutiveShiftFrames++
        } else {
            consecutiveShiftFrames = (consecutiveShiftFrames - 1).coerceAtLeast(0)
        }

        val isSoftLowNow = isSpeechLike && rmsDb in -39f..-26f && speechDuty >= 0.35f && burstScore < 0.35f
        if (isSoftLowNow) {
            consecutiveSoftFrames++
        } else {
            consecutiveSoftFrames = (consecutiveSoftFrames - 1).coerceAtLeast(0)
        }

        // Honest acoustic classification (max confidence 0.85 to avoid false certainty)
        val env: AmbientEnvironment
        val confidence: Float
        val mode: PersonalityMode
        val evidenceEn: String
        val evidenceHi: String

        when {
            consecutiveUrgentFrames >= 3 || (rmsDb >= -9.5f && snrDb >= 28f) -> {
                env = AmbientEnvironment.LOUD_URGENT
                confidence = (0.64f + (snrDb - 20f).coerceAtLeast(0f) * 0.01f).coerceIn(0.62f, 0.85f)
                mode = PersonalityMode.SERIOUS
                evidenceEn = "Sustained loud/urgent energy spike (est. ${rmsDb.toInt()} dBFS) — calm Serious mode."
                evidenceHi = "तेज़/आपातकालीन ध्वनि संकेत (अनुमान ${rmsDb.toInt()} dBFS) — शांत गंभीर मोड।"
            }
            recentEnergy.size >= 10 && burstScore >= 0.55f && speechDuty >= 0.25f && centroidHz >= 750f -> {
                env = AmbientEnvironment.LAUGHTER_BURST
                confidence = (0.48f + burstScore * 0.22f).coerceIn(0.45f, 0.72f)
                mode = PersonalityMode.FUNNY
                evidenceEn = "Rhythmic vocal bursts (est.) — sounds playful or like laughter, not confirmed."
                evidenceHi = "लयबद्ध तेज़ आवाज़ (अनुमान) — हँसी या मस्ती जैसा माहौल, निश्चित नहीं।"
            }
            consecutiveShiftFrames >= 5 -> {
                env = AmbientEnvironment.ENVIRONMENT_CHANGE
                confidence = (0.55f + (abs(deltaFromBaseline) - 12f) * 0.015f).coerceIn(0.52f, 0.78f)
                mode = PersonalityMode.PROFESSIONAL
                evidenceEn = "Ambient level shifted by ${deltaFromBaseline.toInt()} dB (est.) — environment changed."
                evidenceHi = "आस-पास के शोर में ${deltaFromBaseline.toInt()} dB बदलाव (अनुमान)।"
            }
            consecutiveSoftFrames >= 4 -> {
                env = AmbientEnvironment.SOFT_LOW
                confidence = (0.42f + speechDuty * 0.16f).coerceIn(0.40f, 0.62f)
                mode = PersonalityMode.SAD
                evidenceEn = "Soft, low-energy speech (est.) — could be quiet talk or low mood; never assumed."
                evidenceHi = "धीमी आवाज़ (अनुमान) — शांत बातचीत या उदासी हो सकती है, पक्का नहीं।"
            }
            speechDuty >= 0.35f -> {
                env = AmbientEnvironment.CONVERSATION
                confidence = (0.54f + speechDuty * 0.24f).coerceIn(0.50f, 0.80f)
                mode = PersonalityMode.FRIENDLY
                evidenceEn = "Nearby speech cadence detected (est., ${(speechDuty * 100).toInt()}% active). Staying quiet."
                evidenceHi = "आस-पास बातचीत के संकेत (अनुमान, ${(speechDuty * 100).toInt()}% सक्रिय)। शांत प्रतीक्षा।"
            }
            rmsDb <= -48f || snrDb < 4f -> {
                env = AmbientEnvironment.QUIET
                confidence = 0.78f
                mode = PersonalityMode.FRIENDLY
                evidenceEn = "Quiet ambient floor (${rmsDb.toInt()} dBFS). Listening locally, saving nothing."
                evidenceHi = "शांत वातावरण (${rmsDb.toInt()} dBFS)। स्थानीय विश्लेषण जारी, कुछ सेव नहीं।"
            }
            snrDb >= 4f && speechDuty < 0.25f -> {
                env = AmbientEnvironment.BACKGROUND_NOISE
                confidence = 0.60f
                mode = PersonalityMode.PROFESSIONAL
                evidenceEn = "Steady non-speech background noise (${rmsDb.toInt()} dBFS)."
                evidenceHi = "लगातार पृष्ठभूमि शोर (${rmsDb.toInt()} dBFS)।"
            }
            else -> {
                env = AmbientEnvironment.UNCLEAR
                confidence = 0.35f
                mode = PersonalityMode.FRIENDLY
                evidenceEn = "Mixed or unclear acoustic cues — not assuming tone."
                evidenceHi = "मिश्रित या अस्पष्ट ध्वनि — कोई अनुमान नहीं लगाया।"
            }
        }

        val cooldownElapsed = (nowMs - lastNotifyMs) >= minNotifyIntervalMs
        val shouldNotify = cooldownElapsed && when (policy) {
            InterruptionPolicy.ONLY_WHEN_ADDRESSED -> false
            InterruptionPolicy.URGENT_AND_ADDRESSED ->
                env == AmbientEnvironment.LOUD_URGENT && confidence >= 0.62f
            InterruptionPolicy.PROACTIVE_CAREFUL ->
                (env == AmbientEnvironment.LOUD_URGENT && confidence >= 0.60f) ||
                    (env == AmbientEnvironment.ENVIRONMENT_CHANGE && abs(deltaFromBaseline) >= 16f && confidence >= 0.58f)
        }

        if (shouldNotify) {
            lastNotifyMs = nowMs
        }

        return AmbientReading(
            environment = env,
            rmsDb = rmsDb,
            energyNormalized = energyNormalized,
            zcr = zcr,
            spectralCentroidHz = centroidHz,
            speechDutyCycle = speechDuty,
            burstScore = burstScore,
            noiseFloorDb = noiseFloorDb,
            confidence = confidence,
            estimatedMode = mode,
            evidenceEn = evidenceEn,
            evidenceHi = evidenceHi,
            shouldNotifyUser = shouldNotify,
            timestampMs = nowMs,
        )
    }

    /**
     * Lightweight Goertzel-band spectral centroid estimate (8 frequencies).
     * Runs strictly on-device in sub-millisecond time without external DSP libraries.
     */
    private fun estimateSpectralCentroid(samples: ShortArray, count: Int): Float {
        if (count < 64) return 0f
        // Take a contiguous 256-sample slice to keep the full 16 kHz Nyquist range (8 kHz) at low CPU cost
        val n = minOf(count, 256)
        val effectiveRate = sampleRate.toDouble()

        var weightedSum = 0.0
        var totalMag = 0.0

        for (freq in probeFrequencies) {
            if (freq >= effectiveRate * 0.48) continue
            val k = (0.5 + (n * freq / effectiveRate)).toInt()
            val omega = (2.0 * PI * k) / n
            val coeff = 2.0 * cos(omega)
            var s0: Double
            var s1 = 0.0
            var s2 = 0.0
            for (i in 0 until n) {
                val x = samples[i].toDouble() / 32768.0
                s0 = x + coeff * s1 - s2
                s2 = s1
                s1 = s0
            }
            val real = s1 - s2 * cos(omega)
            val imag = s2 * sin(omega)
            val mag = sqrt((real * real + imag * imag).coerceAtLeast(0.0))
            weightedSum += freq * mag
            totalMag += mag
        }

        return if (totalMag > 1e-6) (weightedSum / totalMag).toFloat() else 0f
    }

    /**
     * Measures rhythmic envelope modulation (rises & drops across normalized energy frames).
     * High modulation + mid-high centroid suggests playful bursts or laughter (estimate only).
     */
    private fun computeBurstScore(energies: ArrayDeque<Float>): Float {
        if (energies.size < 8) return 0f
        val arr = energies.toList()
        var swings = 0
        var high = false
        for (i in 1 until arr.size) {
            val delta = arr[i] - arr[i - 1]
            if (!high && delta > 0.14f && arr[i] > 0.35f) {
                high = true
                swings++
            } else if (high && delta < -0.10f) {
                high = false
                swings++
            }
        }
        return (swings / 6.0f).coerceIn(0f, 1f)
    }

    private fun <T> pushRolling(deque: ArrayDeque<T>, value: T) {
        if (deque.size >= windowCapacity) deque.removeFirst()
        deque.addLast(value)
    }
}
