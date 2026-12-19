package com.example

import com.example.data.AppLanguage
import com.example.security.AntiSpoofAnalyzer
import com.example.security.AntiSpoofVerdict
import com.example.security.LivenessChallengeManager
import com.example.security.SpeakerVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AntiSpoofSecurityTest {

    private fun buildSinePcm(
        freqHz: Double,
        durationMs: Int = 2000,
        sampleRate: Int = 16_000,
        amplitude: Double = 0.45,
        bursts: Int = 1,
        zeroGaps: Boolean = false,
    ): ShortArray {
        val total = (sampleRate * durationMs) / 1000
        val out = ShortArray(total)
        val seg = total / maxOf(1, bursts * 2)
        for (i in 0 until total) {
            val active = if (bursts <= 1) true else ((i / seg) % 2 == 0)
            val value = if (active) {
                sin(2.0 * PI * freqHz * i / sampleRate) * amplitude
            } else {
                if (zeroGaps) 0.0 else sin(2.0 * PI * 900.0 * i / sampleRate) * 0.004
            }
            out[i] = (value * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
        }
        return out
    }

    private fun buildDynamicVoiceLikePcm(
        baseFreq: Double = 145.0,
        durationMs: Int = 2200,
        sampleRate: Int = 16_000,
    ): ShortArray {
        val total = (sampleRate * durationMs) / 1000
        val out = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            // 3 natural-ish syllable envelopes with subtle vibrato/micro-pitch movement
            val env = when {
                t in 0.12..0.58 -> sin(PI * (t - 0.12) / 0.46)
                t in 0.78..1.28 -> sin(PI * (t - 0.78) / 0.50)
                t in 1.48..1.98 -> sin(PI * (t - 1.48) / 0.50)
                else -> 0.02
            }.coerceIn(0.0, 1.0)
            val f0 = baseFreq + 14.0 * sin(2.0 * PI * 2.1 * t) + 3.0 * sin(2.0 * PI * 6.5 * t)
            val harmonic =
                0.55 * sin(2.0 * PI * f0 * t) +
                    0.25 * sin(2.0 * PI * f0 * 3.0 * t) +
                    0.12 * sin(2.0 * PI * 1400.0 * t) +
                    0.10 * sin(2.0 * PI * 5300.0 * t)
            val roomNoise = 0.006 * sin(2.0 * PI * 2731.0 * t + i * 0.37)
            val s = (harmonic * env * 0.65) + roomNoise
            out[i] = (s * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
        }
        return out
    }

    @Test
    fun challengeManager_issuesUniqueRandomChallenges() {
        val mgr = LivenessChallengeManager()
        val c1 = mgr.issueChallenge(AppLanguage.EN, nowMs = 1_000L)
        val c2 = mgr.issueChallenge(AppLanguage.EN, nowMs = 2_000L)
        assertNotEquals(c1.nonce, c2.nonce)
        assertEquals(2, c1.expectedDigits.size)
        assertTrue(c1.secondsRemaining(1_000L) > 20L)
    }

    @Test
    fun challengeManager_matchesEnglishAndSpokenDigits() {
        val mgr = LivenessChallengeManager()
        val c = mgr.issueChallenge(AppLanguage.EN, nowMs = 10_000L)
        val spoken = c.phrase
        val eval = mgr.evaluateTranscript(spoken, c, nowMs = 12_000L)
        assertTrue("Expected challenge phrase match: ${eval.reason}", eval.matched)
        assertTrue(eval.digitsMatched)
    }

    @Test
    fun challengeManager_rejectsWrongDigitsExpiredAndConsumedChallenges() {
        val mgr = LivenessChallengeManager(challengeTtlMs = 20_000L)
        val c = mgr.issueChallenge(AppLanguage.EN, nowMs = 10_000L)

        // Wrong digits must fail
        val wrong = "${c.expectedTokens[0]} ${c.expectedTokens[1]} 0 0"
        val wrongEval = mgr.evaluateTranscript(wrong, c, nowMs = 12_000L)
        assertFalse(wrongEval.matched)
        assertFalse(wrongEval.digitsMatched)

        // Expired must fail
        val expEval = mgr.evaluateTranscript(c.phrase, c, nowMs = 35_000L)
        assertFalse(expEval.matched)
        assertTrue(expEval.expired)

        // Single-use nonce must fail once consumed
        mgr.consumeActiveChallenge()
        val reusedEval = mgr.evaluateTranscript(c.phrase, mgr.getActiveChallenge(), nowMs = 13_000L)
        assertFalse(reusedEval.matched)
        assertTrue(reusedEval.alreadyUsed)
    }

    @Test
    fun antiSpoof_detectsClippedLoudspeakerPlaybackAndDigitalZeroGaps() {
        val clipped = buildSinePcm(freqHz = 900.0, amplitude = 1.8, bursts = 3, zeroGaps = true)
        val metrics = AntiSpoofAnalyzer.analyze(
            pcm = clipped,
            pitchContourHz = listOf(180.0, 180.1, 180.0, 180.0, 180.0, 180.1),
        )
        assertTrue("Clipping ratio should be high", metrics.clippingRatio > 0.05f)
        assertTrue("Replay risk should catch clipped loudspeaker audio", metrics.replayRisk >= 0.4f)
        assertTrue("Synthetic risk should flag monotone + zero gaps", metrics.syntheticRisk >= 0.55f)
        assertTrue(metrics.flags.isNotEmpty())
    }

    @Test
    fun antiSpoof_detectsDuplicateUtteranceReplay() {
        val pcm = buildDynamicVoiceLikePcm()
        val firstPass = AntiSpoofAnalyzer.analyze(pcm = pcm, pitchContourHz = listOf(140.0, 148.0, 152.0, 143.0, 149.0))
        val replayPass = AntiSpoofAnalyzer.analyze(
            pcm = pcm,
            pitchContourHz = listOf(140.0, 148.0, 152.0, 143.0, 149.0),
            previousFingerprints = listOf(firstPass.fingerprint),
        )
        assertTrue("Exact replay correlation should be >= 0.99", replayPass.duplicateCorrelation >= 0.99f)
        assertEquals(1f, replayPass.replayRisk, 0.01f)
    }

    @Test
    fun verifier_rejectsWhenChallengeNotMatchedEvenIfVoiceprintMatches() {
        val pcm = buildDynamicVoiceLikePcm()
        val profile = SpeakerVerifier.extractVoiceProfile(pcm)!!
        val res = SpeakerVerifier.evaluatePcmVerification(
            pcm = pcm,
            ownerTemplate = profile.vector,
            threshold = 0.72f,
            antiSpoofEnabled = true,
            challengeMatched = false,
            requireChallengePass = true,
        )
        assertFalse(res.verified)
        assertEquals(AntiSpoofVerdict.REJECT_CHALLENGE_MISMATCH, res.verdict)
    }

    @Test
    fun verifier_rejectsDuplicateAudioAndInsufficientSilence() {
        val pcm = buildDynamicVoiceLikePcm()
        val profile = SpeakerVerifier.extractVoiceProfile(pcm)!!
        val first = AntiSpoofAnalyzer.analyze(pcm, pitchContourHz = profile.pitchContourHz)

        val dupRes = SpeakerVerifier.evaluatePcmVerification(
            pcm = pcm,
            ownerTemplate = profile.vector,
            threshold = 0.72f,
            antiSpoofEnabled = true,
            challengeMatched = true,
            requireChallengePass = true,
            previousFingerprints = listOf(first.fingerprint),
        )
        assertFalse(dupRes.verified)
        assertEquals(AntiSpoofVerdict.REJECT_DUPLICATE_AUDIO, dupRes.verdict)
        assertTrue(dupRes.spoofFlagged)

        val silence = ShortArray(16_000) { 0 }
        val silRes = SpeakerVerifier.evaluatePcmVerification(
            pcm = silence,
            ownerTemplate = profile.vector,
            threshold = 0.72f,
            challengeMatched = true,
        )
        assertFalse(silRes.verified)
        assertEquals(AntiSpoofVerdict.REJECT_INSUFFICIENT_SPEECH, silRes.verdict)
    }
}
