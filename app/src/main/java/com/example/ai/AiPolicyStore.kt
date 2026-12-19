package com.example.ai

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val PREFS_NAME = "sonic_ai_policy_prefs"
private const val KEY_ALLOW_PAID_FALLBACK = "allow_paid_fallback"

/**
 * Local device-only policy store for paid-API consent.
 * Defaults strictly to `false` so SONIC AI never switches to a paid provider without explicit
 * owner approval on this device.
 */
class AiPolicyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _allowPaidFallback = MutableStateFlow(prefs.getBoolean(KEY_ALLOW_PAID_FALLBACK, false))
    val allowPaidFallback: StateFlow<Boolean> = _allowPaidFallback.asStateFlow()

    fun isPaidFallbackAllowed(): Boolean = _allowPaidFallback.value

    fun setPaidFallbackAllowed(allowed: Boolean) {
        prefs.edit().putBoolean(KEY_ALLOW_PAID_FALLBACK, allowed).apply()
        _allowPaidFallback.value = allowed
    }
}
