package com.example.security

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

enum class AntiSpoofVerdict(val label: String, val isPass: Boolean) {
    PASS_LIVE("Live Voice Verified", true),
    REJECT_REPLAY("Blocked: Speaker Replay Suspected", false),
    REJECT_DUPLICATE_AUDIO("Blocked: Replayed Recording Detected", false),
    REJECT_SYNTHETIC("Blocked: Synthesized / Flat Audio Suspected", false),
    REJECT_LOW_CONFIDENCE("Denied: Low Verification Confidence", false),
    REJECT_INSUFFICIENT_SPEECH("Denied: Speech Too Short or Quiet", false),
    REJECT_SPEAKER_MISMATCH("Denied: Voiceprint Mismatch", false),
    REJECT_CHALLENGE_MISMATCH("Denied: Challenge Phrase Not Matched", false),
}

data class AntiSpoofMetrics(
    val voicedFrames: Int = 0,
    val syllableBursts: Int = 0,
    val snrDb: Float = 0f,
    val clippingRatio: Float = 0f,
    val dynamicRange: Float = 0f,
    val crestFactor: Float = 0f,
    val lowToMidRatio: Float = 0f,
    val highToMidRatio: Float = 0f,
    val spectralFlatness: Float = 0f,
    val pitchJitter: Float = 0f,
    val echoEnvelopeScore: Float = 0f,
    val digitalSilenceRatio: Float = 0f,
    val livenessScore: Float = 0f,
    val replayRisk: Float = 0f,
    val syntheticRisk: Float = 0f,
    val duplicateCorrelation: Float = 0f,
    val fingerprint: FloatArray = FloatArray(0),
    val flags: List<String> = emptyList(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AntiSpoofMetrics) return false
        return voicedFrames == other.voicedFrames &&
            syllableBursts == other.syllableBursts &&
            snrDb == other.snrDb &&
            replayRisk == other.replayRisk &&
            syntheticRisk == other.syntheticRisk &&
            livenessScore == other.livenessScore &&
            duplicateCorrelation == other.duplicateCorrelation &&
            fingerprint.contentEquals(other.fingerprint) &&
            flags == other.flags
    }

    override fun hashCode(): Int {
        var result = voicedFrames
        result = 31 * result + syllableBursts
        result = 31 * result + snrDb.hashCode()
        result = 31 * result + replayRisk.hashCode()
        result = 31 * result + syntheticRisk.hashCode()
        result = 31 * result + livenessScore.hashCode()
        result = 31 * result + fingerprint.contentHashCode()
        result = 31 * result + flags.hashCode()
        return result
    }
}

/**
 * Pure-Kotlin DSP anti-spoofing and anti-replay analyzer operating on raw 16 kHz mono PCM.
 *
 * Detects heuristic indicators of:
 *  - Loudspeaker / phone-to-phone replay (bandwidth rolloff, missing sub-bass, clipping, echo ripple, compressed dynamics)
 *  - Synthesized / TTS / static-tone audio (unnatural pitch uniformity, zero-floor digital silence gaps, flat spectral shape)
 *  - Duplicate audio replays via compact envelope + spectral fingerprint correlation
 *
 * Honest limit: Acoustic DSP heuristics raise resistance against casual replay and simple TTS,
 * but cannot guarantee 100% immunity against studio-grade playback or neural voice cloning.
 */
object AntiSpoofAnalyzer {
    const val DEFAULT_SAMPLE_RATE = 16_000
    const val FINGERPRINT_BINS = 24
    private const val FRAME_SIZE = 512
    private const val HOP_SIZE = 256

    // Sub-bass (loudspeaker cut), speech mid-band, and upper air/fricative band (attenuated by small speakers)
    private val LOW_FREQS = doubleArrayOf(95.0, 130.0, 165.0)
    private val MID_FREQS = doubleArrayOf(500.0, 850.0, 1250.0, 1800.0, 2400.0)
    private val HIGH_FREQS = doubleArrayOf(4600.0, 5400.0, 6200.0, 7000.0)
    private val FLATNESS_FREQS = DoubleArray(16) { idx ->
        120.0 * 55.0.pow(idx.toDouble() / 15.0)
    }

    fun analyze(
        pcm: ShortArray,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        pitchContourHz: List<Double> = emptyList(),
        previousFingerprints: List<FloatArray> = emptyList(),
    ): AntiSpoofMetrics {
        if (pcm.size < FRAME_SIZE * 4) {
            return AntiSpoofMetrics(flags = listOf("Captured audio too short for liveness analysis"))
        }

        // 1. Sample-level clipping, crest factor, and exact digital silence detection
        var clippedSamples = 0
        var peakAbs = 0.0
        var sumSqAll = 0.0
        var digitalZeroSamples = 0
        for (sample in pcm) {
            val s = sample.toDouble() / 32768.0
            val a = abs(s)
            if (a >= 0.96) clippedSamples++
            if (a > peakAbs) peakAbs = a
            sumSqAll += s * s
            if (sample == 0.toShort()) digitalZeroSamples++
        }
        val globalRms = sqrt(sumSqAll / pcm.size).coerceAtLeast(1e-6)
        val clippingRatio = (clippedSamples.toFloat() / pcm.size.toFloat()).coerceIn(0f, 1f)
        val crestFactor = (peakAbs / globalRms).toFloat().coerceIn(0f, 20f)
        val digitalSilenceRatio = (digitalZeroSamples.toFloat() / pcm.size.toFloat()).coerceIn(0f, 1f)

        // 2. Frame-level RMS, voiced segmentation, spectral bands, and spectral flatness
        val frameRmsList = mutableListOf<Double>()
        val voicedRmsList = mutableListOf<Double>()
        var lowEnergyAcc = 0.0
        var midEnergyAcc = 0.0
        var highEnergyAcc = 0.0
        var flatnessAcc = 0.0
        var voicedFrames = 0
        var silenceFrames = 0
        var digitalSilenceFrames = 0

        var pos = 0
        while (pos + FRAME_SIZE <= pcm.size) {
            var frameSumSq = 0.0
            var zeroCount = 0
            for (i in 0 until FRAME_SIZE) {
                val sample = pcm[pos + i]
                if (sample == 0.toShort()) zeroCount++
                val s = sample.toDouble() / 32768.0
                frameSumSq += s * s
            }
            val rms = sqrt(frameSumSq / FRAME_SIZE)
            frameRmsList.add(rms)

            if (zeroCount >= FRAME_SIZE * 0.85) {
                digitalSilenceFrames++
            }

            if (rms > 0.018) {
                voicedFrames++
                voicedRmsList.add(rms)

                for (f in LOW_FREQS) lowEnergyAcc += goertzelMagnitude(pcm, pos, FRAME_SIZE, f, sampleRate)
                for (f in MID_FREQS) midEnergyAcc += goertzelMagnitude(pcm, pos, FRAME_SIZE, f, sampleRate)
                for (f in HIGH_FREQS) highEnergyAcc += goertzelMagnitude(pcm, pos, FRAME_SIZE, f, sampleRate)

                var logSum = 0.0
                var linSum = 0.0
                for (f in FLATNESS_FREQS) {
                    val mag = goertzelMagnitude(pcm, pos, FRAME_SIZE, f, sampleRate).coerceAtLeast(1e-7)
                    logSum += ln(mag)
                    linSum += mag
                }
                val geoMean = exp(logSum / FLATNESS_FREQS.size)
                val arithMean = (linSum / FLATNESS_FREQS.size).coerceAtLeast(1e-7)
                flatnessAcc += (geoMean / arithMean).coerceIn(0.0, 1.0)
            } else {
                silenceFrames++
            }
            pos += HOP_SIZE
        }

        // 3. SNR estimation (voiced mean RMS vs bottom 25% quietest frames)
        val sortedRms = frameRmsList.sorted()
        val noiseFrameCount = maxOf(1, sortedRms.size / 4)
        val noiseFloor = sortedRms.take(noiseFrameCount).average().coerceAtLeast(1e-5)
        val speechMean = if (voicedRmsList.isNotEmpty()) voicedRmsList.average() else noiseFloor
        val snrDb = (20.0 * log10((speechMean / noiseFloor).coerceAtLeast(1.0))).toFloat().coerceIn(0f, 60f)

        // 4. Voiced energy dynamic range & syllable burst counter
        val dynamicRange = if (voicedRmsList.size >= 4) {
            val maxRms = voicedRmsList.maxOrNull() ?: 0.0
            val minRms = voicedRmsList.minOrNull() ?: 0.0
            ((maxRms - minRms) / maxRms.coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
        } else 0f

        val syllableBursts = countSyllableBursts(frameRmsList)

        // 5. Spectral ratios (loudspeaker bandwidth shaping)
        val lowMean = if (voicedFrames > 0) lowEnergyAcc / (voicedFrames * LOW_FREQS.size) else 0.0
        val midMean = if (voicedFrames > 0) midEnergyAcc / (voicedFrames * MID_FREQS.size) else 1e-6
        val highMean = if (voicedFrames > 0) highEnergyAcc / (voicedFrames * HIGH_FREQS.size) else 0.0
        val lowToMidRatio = (lowMean / midMean.coerceAtLeast(1e-6)).toFloat().coerceIn(0f, 4f)
        val highToMidRatio = (highMean / midMean.coerceAtLeast(1e-6)).toFloat().coerceIn(0f, 4f)
        val spectralFlatness = if (voicedFrames > 0) (flatnessAcc / voicedFrames).toFloat().coerceIn(0f, 1f) else 0f

        // 6. Pitch micro-jitter (frame-to-frame normalized F0 variation)
        val pitchJitter = computePitchJitter(pitchContourHz)

        // 7. Envelope echo / comb-ripple autocorrelation across speaker reverb lags (~20ms..80ms)
        val echoScore = computeEnvelopeEchoScore(frameRmsList, sampleRate)

        // 8. Build compact replay fingerprint and compare against previously captured utterances
        val fingerprint = buildUtteranceFingerprint(frameRmsList, lowToMidRatio, highToMidRatio, spectralFlatness)
        val maxDuplicateCorr = previousFingerprints
            .filter { it.size == fingerprint.size }
            .maxOfOrNull { pearsonCorrelation(fingerprint, it) }
            ?: 0f

        // 9. Combine calibrated risk signals (transparent, non-mocked rules)
        var replayRisk = 0f
        var syntheticRisk = 0f
        val flags = mutableListOf<String>()

        if (clippingRatio > 0.025f) {
            replayRisk += 0.42f
            flags.add("Loudspeaker clipping/distortion (${(clippingRatio * 100f).toInt()}%)")
        } else if (clippingRatio > 0.012f) {
            replayRisk += 0.20f
            flags.add("Elevated signal saturation")
        }

        if (voicedFrames >= 8 && dynamicRange < 0.28f) {
            replayRisk += 0.34f
            flags.add("Compressed/flat replay volume envelope")
        }

        if (voicedFrames >= 8 && crestFactor < 2.35f) {
            replayRisk += 0.22f
            flags.add("Compressed crest factor (possible speaker playback)")
        }

        // Small phone speakers cut both sub-bass and upper harmonics heavily
        if (voicedFrames >= 8 && lowToMidRatio < 0.14f && highToMidRatio < 0.08f) {
            replayRisk += 0.38f
            flags.add("Narrow speaker-band audio profile (low bass & highs cut)")
        } else if (voicedFrames >= 8 && highToMidRatio < 0.045f) {
            replayRisk += 0.24f
            flags.add("High-frequency roll-off detected")
        }

        if (voicedFrames >= 10 && echoScore > 0.68f) {
            replayRisk += 0.28f
            flags.add("Periodic room-echo / playback ripple detected")
        }

        if (maxDuplicateCorr >= 0.90f) {
            replayRisk = 1f
            flags.add("Audio matches a previously captured recording (${(maxDuplicateCorr * 100).toInt()}%)")
        }

        // Synthesized / TTS / static-tone cues
        if (pitchContourHz.size >= 5) {
            if (pitchJitter < 0.0065f) {
                syntheticRisk += 0.48f
                flags.add("Unnaturally constant pitch (synthetic/tone signature)")
            } else if (pitchJitter < 0.012f) {
                syntheticRisk += 0.22f
            }
        } else if (voicedFrames >= 10) {
            syntheticRisk += 0.25f
            flags.add("Missing natural human vocal pitch contour")
        }

        val frameCount = maxOf(1, frameRmsList.size)
        val digitalGapRatio = digitalSilenceFrames.toFloat() / frameCount.toFloat()
        if (digitalGapRatio > 0.08f && silenceFrames >= 3) {
            syntheticRisk += 0.40f
            flags.add("Artificial zero-noise silence gaps (possible TTS/edited audio)")
        }

        if (voicedFrames >= 8 && spectralFlatness > 0.62f) {
            syntheticRisk += 0.34f
            flags.add("High spectral flatness (synthetic/noisy playback)")
        }

        val finalReplayRisk = replayRisk.coerceIn(0f, 1f)
        val finalSyntheticRisk = syntheticRisk.coerceIn(0f, 1f)

        // Liveness score favors real speech bursts, SNR, natural pitch jitter, and low spoof risk
        val burstFactor = (syllableBursts.toFloat() / 3f).coerceIn(0f, 1f)
        val snrFactor = ((snrDb - 6f) / 18f).coerceIn(0f, 1f)
        val dynFactor = (dynamicRange / 0.55f).coerceIn(0f, 1f)
        val rawLiveness = (burstFactor * 0.28f) + (snrFactor * 0.26f) + (dynFactor * 0.22f) +
            ((1f - maxOf(finalReplayRisk, finalSyntheticRisk)) * 0.24f)
        val livenessScore = (rawLiveness - (finalReplayRisk * 0.35f) - (finalSyntheticRisk * 0.35f))
            .coerceIn(0f, 1f)

        return AntiSpoofMetrics(
            voicedFrames = voicedFrames,
            syllableBursts = syllableBursts,
            snrDb = snrDb,
            clippingRatio = clippingRatio,
            dynamicRange = dynamicRange,
            crestFactor = crestFactor,
            lowToMidRatio = lowToMidRatio,
            highToMidRatio = highToMidRatio,
            spectralFlatness = spectralFlatness,
            pitchJitter = pitchJitter,
            echoEnvelopeScore = echoScore,
            digitalSilenceRatio = digitalSilenceRatio,
            livenessScore = livenessScore,
            replayRisk = finalReplayRisk,
            syntheticRisk = finalSyntheticRisk,
            duplicateCorrelation = maxDuplicateCorr,
            fingerprint = fingerprint,
            flags = flags,
        )
    }

    private fun countSyllableBursts(frameRms: List<Double>): Int {
        if (frameRms.size < 6) return 0
        val peak = frameRms.maxOrNull() ?: return 0
        if (peak < 0.025) return 0
        val highThresh = maxOf(0.030, peak * 0.38)
        val lowThresh = highThresh * 0.55
        var inBurst = false
        var bursts = 0
        for (rms in frameRms) {
            if (!inBurst && rms >= highThresh) {
                inBurst = true
                bursts++
            } else if (inBurst && rms <= lowThresh) {
                inBurst = false
            }
        }
        return bursts
    }

    private fun computePitchJitter(pitchHz: List<Double>): Float {
        if (pitchHz.size < 3) return 0f
        var diffSum = 0.0
        var meanSum = 0.0
        for (i in 1 until pitchHz.size) {
            val prev = pitchHz[i - 1]
            val curr = pitchHz[i]
            val pairMean = ((prev + curr) / 2.0).coerceAtLeast(1.0)
            diffSum += abs(curr - prev) / pairMean
            meanSum += 1.0
        }
        return (diffSum / meanSum.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    }

    private fun computeEnvelopeEchoScore(frameRms: List<Double>, sampleRate: Int): Float {
        if (frameRms.size < 20) return 0f
        val mean = frameRms.average()
        var energy = 0.0
        for (v in frameRms) {
            val d = v - mean
            energy += d * d
        }
        if (energy <= 1e-8) return 0f

        // Check autocorrelation at envelope lags corresponding to ~25ms..85ms
        val framesPerSec = sampleRate.toDouble() / HOP_SIZE.toDouble()
        val minLag = maxOf(2, (framesPerSec * 0.025).toInt())
        val maxLag = minOf(frameRms.size / 3, (framesPerSec * 0.085).toInt())
        if (maxLag <= minLag) return 0f

        var maxCorr = 0.0
        for (lag in minLag..maxLag) {
            var num = 0.0
            for (i in 0 until frameRms.size - lag) {
                num += (frameRms[i] - mean) * (frameRms[i + lag] - mean)
            }
            val corr = num / energy
            if (corr > maxCorr) maxCorr = corr
        }
        return maxCorr.toFloat().coerceIn(0f, 1f)
    }

    private fun buildUtteranceFingerprint(
        frameRms: List<Double>,
        lowToMid: Float,
        highToMid: Float,
        flatness: Float,
    ): FloatArray {
        val out = FloatArray(FINGERPRINT_BINS)
        val envBins = FINGERPRINT_BINS - 4
        if (frameRms.isNotEmpty()) {
            val peak = (frameRms.maxOrNull() ?: 1.0).coerceAtLeast(1e-5)
            for (i in 0 until envBins) {
                val start = (i * frameRms.size) / envBins
                val end = maxOf(start + 1, ((i + 1) * frameRms.size) / envBins)
                var sum = 0.0
                for (j in start until end.coerceAtMost(frameRms.size)) {
                    sum += frameRms[j]
                }
                out[i] = ((sum / (end - start).coerceAtLeast(1)) / peak).toFloat().coerceIn(0f, 1f)
            }
        }
        out[envBins] = lowToMid.coerceIn(0f, 2f) / 2f
        out[envBins + 1] = highToMid.coerceIn(0f, 2f) / 2f
        out[envBins + 2] = flatness.coerceIn(0f, 1f)
        out[envBins + 3] = 0.5f
        return out
    }

    fun pearsonCorrelation(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        val meanA = a.average()
        val meanB = b.average()
        var num = 0.0
        var denA = 0.0
        var denB = 0.0
        for (i in a.indices) {
            val da = a[i] - meanA
            val db = b[i] - meanB
            num += da * db
            denA += da * da
            denB += db * db
        }
        val denom = sqrt(denA * denB)
        if (denom < 1e-7) return 0f
        return (num / denom).toFloat().coerceIn(-1f, 1f)
    }

    private fun goertzelMagnitude(
        pcm: ShortArray,
        offset: Int,
        len: Int,
        freqHz: Double,
        sampleRate: Int,
    ): Double {
        if (freqHz >= sampleRate / 2.0) return 0.0
        val k = (0.5 + (len * freqHz) / sampleRate).toInt()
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
}
