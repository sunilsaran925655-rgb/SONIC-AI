package com.example

import com.example.ai.AmbientAudioAnalyzer
import com.example.ai.AmbientEnvironment
import com.example.ai.InterruptionPolicy
import com.example.data.PersonalityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AmbientAudioAnalyzerTest {

    private val sampleRate = 16_000
    private val frameSize = 1024

    private fun sineFrame(freqHz: Double, amplitude: Double): ShortArray {
        return ShortArray(frameSize) { i ->
            val v = sin(2.0 * PI * freqHz * i / sampleRate) * amplitude
            (v * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun silenceFrame(): ShortArray = ShortArray(frameSize) { 12 }

    @Test
    fun quietRoomDetectedWithoutInterrupting() {
        val analyzer = AmbientAudioAnalyzer(sampleRate = sampleRate)
        var last = analyzer.analyzeFrame(silenceFrame(), policy = InterruptionPolicy.PROACTIVE_CAREFUL, nowMs = 1_000L)
        repeat(6) { idx ->
            last = analyzer.analyzeFrame(
                silenceFrame(),
                policy = InterruptionPolicy.PROACTIVE_CAREFUL,
                nowMs = 1_000L + idx * 64L,
            )
        }
        assertEquals(AmbientEnvironment.QUIET, last.environment)
        assertFalse(last.shouldNotifyUser)
        assertTrue(last.confidence <= 0.85f)
    }

    @Test
    fun ordinaryConversationDoesNotInterruptUser() {
        val analyzer = AmbientAudioAnalyzer(sampleRate = sampleRate)
        // Establish quiet noise floor
        repeat(10) { i ->
            analyzer.analyzeFrame(silenceFrame(), nowMs = i * 64L)
        }
        // Feed moderate speech-like 700 Hz frames
        var last = analyzer.analyzeFrame(silenceFrame(), nowMs = 800L)
        repeat(14) { i ->
            last = analyzer.analyzeFrame(
                sineFrame(700.0, 0.08),
                policy = InterruptionPolicy.URGENT_AND_ADDRESSED,
                nowMs = 1_000L + i * 64L,
            )
        }
        assertTrue(
            last.environment == AmbientEnvironment.CONVERSATION ||
                last.environment == AmbientEnvironment.SOFT_LOW ||
                last.environment == AmbientEnvironment.ENVIRONMENT_CHANGE
        )
        assertFalse(last.shouldNotifyUser)
    }

    @Test
    fun sustainedLoudUrgentSpikeTriggersAlertRespectingCooldownAndPolicy() {
        val analyzer = AmbientAudioAnalyzer(sampleRate = sampleRate, minNotifyIntervalMs = 45_000L)
        repeat(8) { i ->
            analyzer.analyzeFrame(silenceFrame(), nowMs = i * 64L)
        }

        // First: ONLY_WHEN_ADDRESSED must never interrupt even on loud spikes
        var onlyAddressedAlert = false
        repeat(6) { i ->
            val r = analyzer.analyzeFrame(
                sineFrame(1200.0, 0.72),
                policy = InterruptionPolicy.ONLY_WHEN_ADDRESSED,
                nowMs = 1_000L + i * 64L,
            )
            if (r.shouldNotifyUser) onlyAddressedAlert = true
        }
        assertFalse(onlyAddressedAlert)

        // Next: URGENT_AND_ADDRESSED triggers once
        val alertReading = analyzer.analyzeFrame(
            sineFrame(1200.0, 0.72),
            policy = InterruptionPolicy.URGENT_AND_ADDRESSED,
            nowMs = 2_000L,
        )
        assertEquals(AmbientEnvironment.LOUD_URGENT, alertReading.environment)
        assertEquals(PersonalityMode.SERIOUS, alertReading.estimatedMode)
        assertTrue(alertReading.shouldNotifyUser)
        assertTrue(alertReading.confidence <= 0.85f)

        // Immediate repeat must be blocked by 45s cooldown
        val throttledReading = analyzer.analyzeFrame(
            sineFrame(1200.0, 0.72),
            policy = InterruptionPolicy.URGENT_AND_ADDRESSED,
            nowMs = 10_000L,
        )
        assertFalse(throttledReading.shouldNotifyUser)

        // After cooldown elapsed, alert is permitted again
        val afterCooldownReading = analyzer.analyzeFrame(
            sineFrame(1200.0, 0.72),
            policy = InterruptionPolicy.URGENT_AND_ADDRESSED,
            nowMs = 50_000L,
        )
        assertTrue(afterCooldownReading.shouldNotifyUser)
    }

    @Test
    fun rhythmicVocalBurstsEstimateLaughterWithoutClaimingCertainty() {
        val analyzer = AmbientAudioAnalyzer(sampleRate = sampleRate)
        repeat(8) { i ->
            analyzer.analyzeFrame(silenceFrame(), nowMs = i * 64L)
        }
        // Alternate strong mid-high bursts with quiet gaps (laughter-like modulation)
        var last = analyzer.analyzeFrame(silenceFrame(), nowMs = 700L)
        var sawBurst = false
        for (i in 0 until 20) {
            val frame = if (i % 2 == 0) sineFrame(1500.0, 0.28) else silenceFrame()
            last = analyzer.analyzeFrame(
                frame,
                policy = InterruptionPolicy.URGENT_AND_ADDRESSED,
                nowMs = 1_000L + i * 64L,
            )
            if (last.environment == AmbientEnvironment.LAUGHTER_BURST) {
                sawBurst = true
                assertEquals(PersonalityMode.FUNNY, last.estimatedMode)
                assertTrue(last.confidence <= 0.75f)
                assertFalse(last.shouldNotifyUser)
            }
        }
        assertTrue("Expected rhythmic mid-high bursts to estimate LAUGHTER_BURST", sawBurst)
    }

    @Test
    fun emptyFrameReturnsUnclearSafely() {
        val analyzer = AmbientAudioAnalyzer(sampleRate = sampleRate)
        val r = analyzer.analyzeFrame(ShortArray(0), nowMs = 1_000L)
        assertEquals(AmbientEnvironment.UNCLEAR, r.environment)
        assertFalse(r.shouldNotifyUser)
        assertTrue(r.confidence < 0.3f)
    }
}
