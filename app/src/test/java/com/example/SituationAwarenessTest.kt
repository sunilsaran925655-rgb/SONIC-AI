package com.example

import com.example.ai.DetectedTone
import com.example.ai.SituationAwarenessEngine
import com.example.ai.VoiceTurnMetrics
import com.example.data.PersonalityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SituationAwarenessTest {

    @Test
    fun emergencyAlwaysOverridesHumorAndLearnedSavageBias() {
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = "Emergency! There's an accident near the road, call ambulance now!",
            ownerModeWeights = mapOf(PersonalityMode.SAVAGE to 10, PersonalityMode.FUNNY to 10),
        )
        assertEquals(PersonalityMode.SERIOUS, assessment.recommendedMode)
        assertEquals(DetectedTone.EMERGENCY, assessment.tone)
        assertTrue(assessment.emergencyCalmMode)
        assertFalse(assessment.shouldAskOwner)

        val prompt = SituationAwarenessEngine.buildPromptAddendum(assessment, "", autoAdapted = true)
        assertTrue(prompt.contains("EMERGENCY CALM OVERRIDE"))
        assertTrue(prompt.contains("Disable humor"))
    }

    @Test
    fun hindiEmergencyTriggersCalmSeriousMode() {
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = "आग लग गई है तुरंत मदद भेजो इमरजेंसी है",
        )
        assertEquals(PersonalityMode.SERIOUS, assessment.recommendedMode)
        assertTrue(assessment.emergencyCalmMode)
        assertEquals("HI", assessment.detectedScriptHint)
    }

    @Test
    fun insultFromUnverifiedSpeakerTriggersSavageOwnerDefense() {
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = "You are stupid and useless, absolute loser",
            speakerIsUnverified = true,
        )
        assertEquals(PersonalityMode.SAVAGE, assessment.recommendedMode)
        assertEquals(DetectedTone.INSULT_DEFENSE, assessment.tone)
        assertTrue(assessment.defenseTriggered)
        val prompt = SituationAwarenessEngine.buildPromptAddendum(assessment, "", autoAdapted = true)
        assertTrue(prompt.contains("NEVER use threats"))
    }

    @Test
    fun sadnessSelectsComfortModeAndUsesSoftSlowVoiceCue() {
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = "I'm feeling really low and lonely today...",
            voiceMetrics = VoiceTurnMetrics(durationMs = 4500L, avgRms = 0.22f, peakRms = 0.31f, wordCount = 5),
        )
        assertEquals(PersonalityMode.SAD, assessment.recommendedMode)
        assertEquals(DetectedTone.SAD, assessment.tone)
        assertTrue(assessment.usedVoiceCues)
        assertFalse(assessment.emergencyCalmMode)
    }

    @Test
    fun playfulLaughterTriggersFunnyModeOrSavageIfStronglyPreferred() {
        val funny = SituationAwarenessEngine.analyze(
            currentMessage = "Haha lmao tell me a funny joke 😂",
        )
        assertEquals(PersonalityMode.FUNNY, funny.recommendedMode)
        assertEquals(DetectedTone.LAUGHTER_PLAYFUL, funny.tone)

        val savagePreferred = SituationAwarenessEngine.analyze(
            currentMessage = "Haha lmao tell me a funny joke",
            ownerModeWeights = mapOf(PersonalityMode.SAVAGE to 6, PersonalityMode.FUNNY to 1),
        )
        assertEquals(PersonalityMode.SAVAGE, savagePreferred.recommendedMode)
    }

    @Test
    fun seriousWorkContextSelectsProfessionalMode() {
        val assessment = SituationAwarenessEngine.analyze(
            currentMessage = "Help me review this contract and prepare my budget presentation before the deadline.",
        )
        assertEquals(PersonalityMode.PROFESSIONAL, assessment.recommendedMode)
        assertEquals(DetectedTone.SERIOUS_WORK, assessment.tone)
    }

    @Test
    fun mixedOrVagueCuesAskOwnerInsteadOfAssuming() {
        val vague = SituationAwarenessEngine.analyze(currentMessage = "hmm")
        assertTrue(vague.shouldAskOwner)
        assertEquals(DetectedTone.UNCLEAR, vague.tone)

        val mixed = SituationAwarenessEngine.analyze(currentMessage = "haha I'm crying so broken inside lmao")
        assertTrue(mixed.shouldAskOwner)
        assertEquals(DetectedTone.UNCLEAR, mixed.tone)

        val prompt = SituationAwarenessEngine.buildPromptAddendum(mixed, "", autoAdapted = true)
        assertTrue(prompt.contains("NEVER as confirmed facts"))
        assertTrue(prompt.contains("UNCLEAR SITUATION"))
    }

    @Test
    fun recentContextInfluencesAssessmentWhenEnabledAndNotWhenDisabled() {
        val withContext = SituationAwarenessEngine.analyze(
            currentMessage = "What should I write next?",
            recentUserMessages = listOf(
                "I have an important interview tomorrow",
                "Preparing my resume and salary budget",
                "Formal meeting with the client",
            ),
            useContext = true,
        )
        assertEquals(PersonalityMode.PROFESSIONAL, withContext.recommendedMode)

        val withoutContext = SituationAwarenessEngine.analyze(
            currentMessage = "What should I write next?",
            recentUserMessages = listOf(
                "I have an important interview tomorrow",
                "Preparing my resume and salary budget",
                "Formal meeting with the client",
            ),
            useContext = false,
        )
        assertEquals(PersonalityMode.FRIENDLY, withoutContext.recommendedMode)
    }

    @Test
    fun detectsHinglishScriptHint() {
        assertEquals("HINGLISH", SituationAwarenessEngine.detectScriptHint("bhai kya haal hai yaar bahut thoda busy hu"))
        assertEquals("HI", SituationAwarenessEngine.detectScriptHint("आज मेरा मन थोड़ा उदास है"))
        assertEquals("EN", SituationAwarenessEngine.detectScriptHint("Let's organize my schedule for tomorrow"))
    }
}
