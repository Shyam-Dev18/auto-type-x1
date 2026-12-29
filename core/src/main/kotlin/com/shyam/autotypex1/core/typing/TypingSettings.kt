/*
 * Human typing settings and presets.
 */
package com.shyam.autotypex1.core.typing

/**
 * Configuration for human-like typing speed, timing variation, and typo behavior.
 */
data class TypingSettings(
    val minWpm: Int = 50,
    val maxWpm: Int = 80,
    val timingJitter: Double = 0.15,
    val typoRate: Double = 0.04,
    val wordBoundaryDelayMs: Int = 100,
    val punctuationMultiplier: Double = 2.0,
    val thinkingPauseProbability: Double = 0.03,
    val burstVariation: Double = 0.15,
    val correctionPauseMinMs: Int = 150,
    val correctionPauseMaxMs: Int = 350,

    // Internal tuning, no UI needed
    val thinkingPauseMinMs: Int = 500,
    val thinkingPauseMaxMs: Int = 2500,
    val delayedCorrectionShare: Double = 0.30,
    val enableKeyGeometry: Boolean = true,
    val enableWordDifficulty: Boolean = true,
    val enableWarmupAndFatigue: Boolean = true,
    val sessionLengthChars: Int = 3000,
    val minKeyIntervalMs: Int = 16
) {
    fun sanitized(): TypingSettings {
        val lo = minWpm.coerceIn(MIN_WPM, MAX_WPM)
        val pauseLo = correctionPauseMinMs.coerceIn(MIN_CORRECTION_PAUSE_MS, MAX_CORRECTION_PAUSE_MS)
        val thinkLo = thinkingPauseMinMs.coerceIn(0, MAX_THINKING_PAUSE_MS)
        return copy(
            minWpm = lo,
            maxWpm = maxWpm.coerceIn(lo, MAX_WPM),
            timingJitter = timingJitter.coerceIn(0.0, MAX_JITTER),
            typoRate = typoRate.coerceIn(0.0, MAX_TYPO_RATE),
            wordBoundaryDelayMs = wordBoundaryDelayMs.coerceIn(0, MAX_WORD_BOUNDARY_MS),
            punctuationMultiplier = punctuationMultiplier.coerceIn(MIN_PUNCT_MULT, MAX_PUNCT_MULT),
            thinkingPauseProbability = thinkingPauseProbability.coerceIn(0.0, MAX_THINKING_PROB),
            burstVariation = burstVariation.coerceIn(0.0, MAX_BURST_VARIATION),
            correctionPauseMinMs = pauseLo,
            correctionPauseMaxMs = correctionPauseMaxMs.coerceIn(pauseLo, MAX_CORRECTION_PAUSE_MS),
            thinkingPauseMinMs = thinkLo,
            thinkingPauseMaxMs = thinkingPauseMaxMs.coerceIn(thinkLo, MAX_THINKING_PAUSE_MS),
            delayedCorrectionShare = delayedCorrectionShare.coerceIn(0.0, 1.0),
            sessionLengthChars = sessionLengthChars.coerceAtLeast(1),
            minKeyIntervalMs = minKeyIntervalMs.coerceIn(MIN_KEY_INTERVAL_MS, MAX_KEY_INTERVAL_MS)
        )
    }

    fun matchingPreset(): TypingPreset? = TypingPreset.entries.firstOrNull { it.settings == this }

    companion object {
        const val MIN_WPM = 5
        const val MAX_WPM = 500
        const val MAX_JITTER = 1.0
        const val MAX_TYPO_RATE = 0.50
        const val MAX_WORD_BOUNDARY_MS = 3000
        const val MIN_PUNCT_MULT = 1.0
        const val MAX_PUNCT_MULT = 6.0
        const val MAX_THINKING_PROB = 1.0
        const val MAX_BURST_VARIATION = 0.90
        const val MIN_CORRECTION_PAUSE_MS = 0
        const val MAX_CORRECTION_PAUSE_MS = 5000
        private const val MAX_THINKING_PAUSE_MS = 20_000
        private const val MIN_KEY_INTERVAL_MS = 8
        private const val MAX_KEY_INTERVAL_MS = 100
    }
}

enum class TypingPreset(val label: String, val settings: TypingSettings) {
    SLOW("Slow", TypingSettings(25, 45, 0.20, 0.06, 150, 2.5, 0.06, 0.15, 250, 600)),
    NORMAL("Normal", TypingSettings(50, 80, 0.15, 0.04, 100, 2.0, 0.03, 0.15, 150, 350)),
    FAST("Fast", TypingSettings(90, 140, 0.12, 0.03, 60, 1.6, 0.015, 0.20, 100, 250)),
    SPEED_DEMON("Speed Demon", TypingSettings(180, 350, 0.08, 0.015, 20, 1.2, 0.005, 0.20, 60, 140))
}
