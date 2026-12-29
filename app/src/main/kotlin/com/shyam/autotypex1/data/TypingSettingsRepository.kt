package com.shyam.autotypex1.data

import android.content.Context
import com.shyam.autotypex1.core.typing.TypingSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for persisted [TypingSettings].
 */
interface TypingSettingsRepository {
    val settings: StateFlow<TypingSettings>

    fun update(newSettings: TypingSettings)
    fun resetToDefaults()
}

class SharedPrefsTypingSettingsRepository(
    context: Context
) : TypingSettingsRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(loadSanitized())
    override val settings: StateFlow<TypingSettings> = _settings.asStateFlow()

    override fun update(newSettings: TypingSettings) {
        val clean = newSettings.sanitized()
        save(clean)
        _settings.value = clean
    }

    override fun resetToDefaults() {
        val defaults = TypingSettings().sanitized()
        save(defaults)
        _settings.value = defaults
    }

    private fun loadSanitized(): TypingSettings {
        val defaults = TypingSettings()
        return TypingSettings(
            minWpm = prefs.getInt(KEY_MIN_WPM, defaults.minWpm),
            maxWpm = prefs.getInt(KEY_MAX_WPM, defaults.maxWpm),
            timingJitter = getDouble(KEY_TIMING_JITTER, defaults.timingJitter),
            typoRate = getDouble(KEY_TYPO_RATE, defaults.typoRate),
            wordBoundaryDelayMs = prefs.getInt(KEY_WORD_BOUNDARY_MS, defaults.wordBoundaryDelayMs),
            punctuationMultiplier = getDouble(KEY_PUNCT_MULT, defaults.punctuationMultiplier),
            thinkingPauseProbability = getDouble(KEY_THINKING_PROB, defaults.thinkingPauseProbability),
            burstVariation = getDouble(KEY_BURST_VARIATION, defaults.burstVariation),
            correctionPauseMinMs = prefs.getInt(KEY_CORRECTION_MIN_MS, defaults.correctionPauseMinMs),
            correctionPauseMaxMs = prefs.getInt(KEY_CORRECTION_MAX_MS, defaults.correctionPauseMaxMs)
        ).sanitized()
    }

    private fun getDouble(key: String, defaultValue: Double): Double {
        if (!prefs.contains(key)) return defaultValue
        return java.lang.Double.longBitsToDouble(
            prefs.getLong(key, java.lang.Double.doubleToRawLongBits(defaultValue))
        )
    }

    private fun save(s: TypingSettings) {
        prefs.edit()
            .putInt(KEY_MIN_WPM, s.minWpm)
            .putInt(KEY_MAX_WPM, s.maxWpm)
            .putLong(KEY_TIMING_JITTER, java.lang.Double.doubleToRawLongBits(s.timingJitter))
            .putLong(KEY_TYPO_RATE, java.lang.Double.doubleToRawLongBits(s.typoRate))
            .putInt(KEY_WORD_BOUNDARY_MS, s.wordBoundaryDelayMs)
            .putLong(KEY_PUNCT_MULT, java.lang.Double.doubleToRawLongBits(s.punctuationMultiplier))
            .putLong(KEY_THINKING_PROB, java.lang.Double.doubleToRawLongBits(s.thinkingPauseProbability))
            .putLong(KEY_BURST_VARIATION, java.lang.Double.doubleToRawLongBits(s.burstVariation))
            .putInt(KEY_CORRECTION_MIN_MS, s.correctionPauseMinMs)
            .putInt(KEY_CORRECTION_MAX_MS, s.correctionPauseMaxMs)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "autotype_typing_settings_prefs"
        const val KEY_MIN_WPM = "min_wpm"
        const val KEY_MAX_WPM = "max_wpm"
        const val KEY_TIMING_JITTER = "timing_jitter"
        const val KEY_TYPO_RATE = "typo_rate"
        const val KEY_WORD_BOUNDARY_MS = "word_boundary_ms"
        const val KEY_PUNCT_MULT = "punctuation_multiplier"
        const val KEY_THINKING_PROB = "thinking_pause_probability"
        const val KEY_BURST_VARIATION = "burst_variation"
        const val KEY_CORRECTION_MIN_MS = "correction_pause_min_ms"
        const val KEY_CORRECTION_MAX_MS = "correction_pause_max_ms"
    }
}
