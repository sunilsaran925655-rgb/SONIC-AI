package com.example.security

import android.content.Context
import java.util.Locale

private const val REPLAY_PREFS_NAME = "sonic_replay_history_store"
private const val KEY_FINGERPRINTS = "recent_utterance_fingerprints"
private const val MAX_STORED_FINGERPRINTS = 24

/**
 * Keeps a rolling local-only ring buffer of compact acoustic utterance fingerprints
 * (no raw audio is ever saved) so replaying the exact same recorded clip is detected and rejected.
 */
class ReplayHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(REPLAY_PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFingerprints(): List<FloatArray> {
        val raw = prefs.getString(KEY_FINGERPRINTS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(";")
            .mapNotNull { entry ->
                val parts = entry.split(",")
                if (parts.size != AntiSpoofAnalyzer.FINGERPRINT_BINS) return@mapNotNull null
                try {
                    FloatArray(AntiSpoofAnalyzer.FINGERPRINT_BINS) { i -> parts[i].toFloat() }
                } catch (_: Exception) {
                    null
                }
            }
    }

    fun recordFingerprint(fingerprint: FloatArray) {
        if (fingerprint.size != AntiSpoofAnalyzer.FINGERPRINT_BINS) return
        val existing = loadFingerprints().toMutableList()
        existing.add(fingerprint)
        val trimmed = if (existing.size > MAX_STORED_FINGERPRINTS) {
            existing.takeLast(MAX_STORED_FINGERPRINTS)
        } else {
            existing
        }
        val encoded = trimmed.joinToString(";") { vec ->
            vec.joinToString(",") { "%.4f".format(Locale.US, it) }
        }
        prefs.edit().putString(KEY_FINGERPRINTS, encoded).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_FINGERPRINTS).apply()
    }
}
