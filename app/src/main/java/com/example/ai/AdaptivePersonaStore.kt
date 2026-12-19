package com.example.ai

import android.content.Context
import com.example.data.PersonalityMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

private const val PREFS_NAME = "sonic_adaptive_persona_prefs"
private const val KEY_AUTO_ADAPT = "auto_adapt_enabled"
private const val KEY_USE_CONTEXT = "use_recent_context"
private const val KEY_USE_VOICE_CUES = "use_active_voice_cues"
private const val KEY_WEIGHTS_PREFIX = "weight_"
private const val KEY_LANG_PREFIX = "lang_"
private const val KEY_FEEDBACK_COUNT = "feedback_count"
private const val KEY_CORRECTION_COUNT = "correction_count"
private const val KEY_DECISIONS_JSON = "recent_decisions_json"

data class AdaptiveDecisionLog(
    val tone: String,
    val selectedMode: PersonalityMode,
    val correctedTo: PersonalityMode? = null,
    val approved: Boolean = false,
    val timestampMs: Long,
)

data class AdaptivePersonaSnapshot(
    val autoAdaptEnabled: Boolean = true,
    val useRecentContext: Boolean = true,
    val useActiveVoiceCues: Boolean = true,
    val modeWeights: Map<PersonalityMode, Int> = emptyMap(),
    val languageCounts: Map<String, Int> = emptyMap(),
    val feedbackCount: Int = 0,
    val correctionCount: Int = 0,
    val recentDecisions: List<AdaptiveDecisionLog> = emptyList(),
) {
    fun buildLearnedSummaryEn(): String {
        val parts = mutableListOf<String>()
        val topMode = modeWeights.entries
            .filter { it.value >= 2 }
            .maxByOrNull { it.value }
            ?.key
        if (topMode != null) {
            parts.add("tends to enjoy ${topMode.label} tone")
        }
        val dislikedMode = modeWeights.entries
            .filter { it.value <= -2 }
            .minByOrNull { it.value }
            ?.key
        if (dislikedMode != null) {
            parts.add("prefers less ${dislikedMode.label} tone")
        }
        val topLang = languageCounts.entries
            .filter { it.value >= 3 }
            .maxByOrNull { it.value }
            ?.key
        if (topLang != null) {
            val langLabel = when (topLang) {
                "HI" -> "Hindi (Devanagari)"
                "HINGLISH" -> "Hinglish"
                else -> "English"
            }
            parts.add("frequently communicates in $langLabel")
        }
        return parts.joinToString("; ")
    }

    fun favoriteMode(): PersonalityMode? =
        modeWeights.entries.filter { it.value > 0 }.maxByOrNull { it.value }?.key
}

/**
 * Local device-only store (`MODE_PRIVATE`) for adaptive personality learning and owner feedback.
 * Privacy guarantees:
 * - Stores ONLY numeric preference weights, language counters, and compact mode/tone logs.
 * - NEVER stores raw surrounding conversations, audio recordings, or transcripts.
 * - Owner can inspect or reset everything at any time.
 */
class AdaptivePersonaStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadSnapshot())
    val state: StateFlow<AdaptivePersonaSnapshot> = _state.asStateFlow()

    private fun loadSnapshot(): AdaptivePersonaSnapshot {
        val weights = PersonalityMode.entries.associateWith { mode ->
            prefs.getInt("$KEY_WEIGHTS_PREFIX${mode.name}", 0).coerceIn(-5, 10)
        }
        val langs = mapOf(
            "EN" to prefs.getInt("${KEY_LANG_PREFIX}EN", 0),
            "HI" to prefs.getInt("${KEY_LANG_PREFIX}HI", 0),
            "HINGLISH" to prefs.getInt("${KEY_LANG_PREFIX}HINGLISH", 0),
        )
        val decisions = parseDecisions(prefs.getString(KEY_DECISIONS_JSON, null))
        return AdaptivePersonaSnapshot(
            autoAdaptEnabled = prefs.getBoolean(KEY_AUTO_ADAPT, true),
            useRecentContext = prefs.getBoolean(KEY_USE_CONTEXT, true),
            useActiveVoiceCues = prefs.getBoolean(KEY_USE_VOICE_CUES, true),
            modeWeights = weights,
            languageCounts = langs,
            feedbackCount = prefs.getInt(KEY_FEEDBACK_COUNT, 0),
            correctionCount = prefs.getInt(KEY_CORRECTION_COUNT, 0),
            recentDecisions = decisions,
        )
    }

    private fun parseDecisions(raw: String?): List<AdaptiveDecisionLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mode = PersonalityMode.fromCode(o.optString("mode"))
                    val correctedRaw = o.optString("correctedTo")
                    add(
                        AdaptiveDecisionLog(
                            tone = o.optString("tone", "Casual"),
                            selectedMode = mode,
                            correctedTo = correctedRaw.takeIf { it.isNotBlank() }?.let { PersonalityMode.fromCode(it) },
                            approved = o.optBoolean("approved", false),
                            timestampMs = o.optLong("ts", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeDecisions(list: List<AdaptiveDecisionLog>): String {
        val arr = JSONArray()
        list.take(10).forEach { item ->
            arr.put(
                JSONObject()
                    .put("tone", item.tone)
                    .put("mode", item.selectedMode.name)
                    .put("correctedTo", item.correctedTo?.name.orEmpty())
                    .put("approved", item.approved)
                    .put("ts", item.timestampMs)
            )
        }
        return arr.toString()
    }

    fun setAutoAdaptEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ADAPT, enabled).apply()
        _state.value = loadSnapshot()
    }

    fun setUseRecentContext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_CONTEXT, enabled).apply()
        _state.value = loadSnapshot()
    }

    fun setUseActiveVoiceCues(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_VOICE_CUES, enabled).apply()
        _state.value = loadSnapshot()
    }

    fun recordLanguageSignal(scriptHint: String) {
        val key = when (scriptHint.uppercase()) {
            "HI" -> "${KEY_LANG_PREFIX}HI"
            "HINGLISH" -> "${KEY_LANG_PREFIX}HINGLISH"
            else -> "${KEY_LANG_PREFIX}EN"
        }
        val next = (prefs.getInt(key, 0) + 1).coerceAtMost(500)
        prefs.edit().putInt(key, next).apply()
        _state.value = loadSnapshot()
    }

    fun recordDecision(tone: DetectedTone, chosenMode: PersonalityMode) {
        val updated = listOf(
            AdaptiveDecisionLog(
                tone = tone.labelEn,
                selectedMode = chosenMode,
                timestampMs = System.currentTimeMillis(),
            )
        ) + _state.value.recentDecisions.take(9)
        prefs.edit().putString(KEY_DECISIONS_JSON, serializeDecisions(updated)).apply()
        _state.value = loadSnapshot()
    }

    fun approveModeDecision(mode: PersonalityMode, tone: DetectedTone) {
        val editor = prefs.edit()
        val currentWeight = prefs.getInt("$KEY_WEIGHTS_PREFIX${mode.name}", 0)
        editor.putInt("$KEY_WEIGHTS_PREFIX${mode.name}", (currentWeight + 1).coerceIn(-5, 10))
        editor.putInt(KEY_FEEDBACK_COUNT, prefs.getInt(KEY_FEEDBACK_COUNT, 0) + 1)
        val updatedLogs = _state.value.recentDecisions.toMutableList()
        if (updatedLogs.isNotEmpty() && updatedLogs[0].selectedMode == mode) {
            updatedLogs[0] = updatedLogs[0].copy(approved = true)
        } else {
            updatedLogs.add(0, AdaptiveDecisionLog(tone.labelEn, mode, approved = true, timestampMs = System.currentTimeMillis()))
        }
        editor.putString(KEY_DECISIONS_JSON, serializeDecisions(updatedLogs.take(10)))
        editor.apply()
        _state.value = loadSnapshot()
    }

    fun correctModeDecision(
        previousMode: PersonalityMode,
        preferredMode: PersonalityMode,
        tone: DetectedTone,
    ) {
        val editor = prefs.edit()
        if (previousMode != preferredMode) {
            val prevW = prefs.getInt("$KEY_WEIGHTS_PREFIX${previousMode.name}", 0)
            editor.putInt("$KEY_WEIGHTS_PREFIX${previousMode.name}", (prevW - 1).coerceIn(-5, 10))
        }
        val nextW = prefs.getInt("$KEY_WEIGHTS_PREFIX${preferredMode.name}", 0)
        editor.putInt("$KEY_WEIGHTS_PREFIX${preferredMode.name}", (nextW + 2).coerceIn(-5, 10))
        editor.putInt(KEY_FEEDBACK_COUNT, prefs.getInt(KEY_FEEDBACK_COUNT, 0) + 1)
        editor.putInt(KEY_CORRECTION_COUNT, prefs.getInt(KEY_CORRECTION_COUNT, 0) + 1)

        val updatedLogs = listOf(
            AdaptiveDecisionLog(
                tone = tone.labelEn,
                selectedMode = previousMode,
                correctedTo = preferredMode,
                approved = false,
                timestampMs = System.currentTimeMillis(),
            )
        ) + _state.value.recentDecisions.take(9)
        editor.putString(KEY_DECISIONS_JSON, serializeDecisions(updatedLogs))
        editor.apply()
        _state.value = loadSnapshot()
    }

    fun resetLearnedData() {
        val editor = prefs.edit()
        PersonalityMode.entries.forEach { editor.remove("$KEY_WEIGHTS_PREFIX${it.name}") }
        editor.remove("${KEY_LANG_PREFIX}EN")
        editor.remove("${KEY_LANG_PREFIX}HI")
        editor.remove("${KEY_LANG_PREFIX}HINGLISH")
        editor.remove(KEY_FEEDBACK_COUNT)
        editor.remove(KEY_CORRECTION_COUNT)
        editor.remove(KEY_DECISIONS_JSON)
        editor.apply()
        _state.value = loadSnapshot()
    }
}
