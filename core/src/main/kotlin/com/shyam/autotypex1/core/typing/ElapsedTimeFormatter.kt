package com.shyam.autotypex1.core.typing

/**
 * Monotonic clock source in milliseconds for active typing duration tracking.
 */
fun interface MonotonicClock {
    fun elapsedMillis(): Long
}

/**
 * Delay abstraction for deterministic testing of [HumanTypingEngine].
 */
fun interface DelayProvider {
    suspend fun delayMillis(ms: Long)
}

/**
 * Formats active typing duration as mm:ss or h:mm:ss.
 */
object ElapsedTimeFormatter {
    fun format(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1_000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }
}
