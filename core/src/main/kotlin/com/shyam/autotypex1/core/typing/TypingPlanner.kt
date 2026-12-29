/*
 * Deterministic human-like keystroke planner over US QWERTY.
 */
package com.shyam.autotypex1.core.typing

import com.shyam.autotypex1.core.keyboard.HidKeyStroke
import com.shyam.autotypex1.core.keyboard.KeyboardGeometry
import com.shyam.autotypex1.core.keyboard.KeyMappingResult
import com.shyam.autotypex1.core.keyboard.UsQwertyKeyMap
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * One planned key tap: wait [delayMs], press [stroke], hold [holdMs], release.
 * [committed] is how many normalized source characters are on screen after this tap.
 */
data class Keystroke(
    val delayMs: Long,
    val holdMs: Long,
    val stroke: HidKeyStroke,
    val committed: Int
)

/**
 * Pure keystroke planner using [UsQwertyKeyMap] and [KeyboardGeometry].
 */
class TypingPlanner(
    private val settings: () -> TypingSettings,
    private val isCapsLockOn: () -> Boolean = { false },
    seed: Long = Random.nextLong()
) {
    private val rng = Random(seed)

    companion object {
        fun normalize(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

        private val COMMON_WORDS = (
            "the be to of and a in that have i it for not on with he as you do at this but " +
                "his by from they we say her she or an will my one all would there their what so up out if about who get " +
                "which go me when make can like time no just him know take into year your good some could them see other " +
                "than then now look only come its over think also back after use two how our work first well way even new"
            ).split(' ').toSet()
        private val FAST_BIGRAMS =
            "th he in er an re on at en nd ti es or te of ed is it al ar st to nt".split(' ').toSet()
        private const val MOMENTUM = 0.35
        private const val ASCII_MAX = 0x7F
        private const val GAUSSIAN_SIGMA_CLAMP = 3.0
        private const val MAX_INTERVAL_MS = 2_000.0
        private const val UNIFORM_EPSILON = 1e-12
    }

    private var speedPosition = 0.5
    private var burstLeft = 0
    private var burstFactor = 1.0
    private var wordFactor = 1.0
    private var previousInterval = 0.0
    private var previousHold = 0.0
    private var previousChar: Char? = null
    private var pendingPause = 0.0
    private var typed = 0

    fun plan(source: String, startAt: Int = 0): Sequence<Keystroke> = sequence {
        val text = normalize(source)
        var i = startAt.coerceIn(0, text.length)
        var s = settings().sanitized()
        speedPosition = rng.nextDouble(0.3, 0.7)

        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (charCount != 1 || !isSupportedChar(text[i])) {
                i += charCount
                continue
            }

            val c = text[i]
            if (isWordStart(text, i)) {
                s = settings().sanitized()
                startWord(text, i, s)
            }

            if (c.isLetterOrDigit() && rng.nextDouble() < s.typoRate) {
                i = typo(text, i, s)
                continue
            }

            yield(tap(c, s, committed = i + 1))
            i++
            addBoundaryPause(text, i, c, s)
        }
    }

    private fun isSupportedChar(c: Char): Boolean {
        return c.code <= ASCII_MAX && UsQwertyKeyMap.mapChar(c) is KeyMappingResult.Key
    }

    private fun isWordStart(text: String, i: Int) =
        !text[i].isWhitespace() && (i == 0 || text[i - 1].isWhitespace())

    private fun startWord(text: String, start: Int, s: TypingSettings) {
        var end = start
        while (end < text.length && !text[end].isWhitespace()) end++
        val word = text.substring(start, end).trim { !it.isLetterOrDigit() }.lowercase()

        speedPosition = (speedPosition + 0.1 * (0.5 - speedPosition) + gaussian() * 0.12).coerceIn(0.0, 1.0)

        wordFactor = when {
            !s.enableWordDifficulty -> 1.0
            word in COMMON_WORDS -> 0.85
            word.length >= 9 || '_' in word -> 1.2
            else -> 1.0
        }

        if (burstLeft <= 0) {
            val roll = rng.nextDouble()
            if (roll < 0.08) {
                burstFactor = 1.0 - s.burstVariation
                burstLeft = rng.nextInt(8, 26)
            } else if (roll < 0.14) {
                burstFactor = 1.0 + s.burstVariation
                burstLeft = rng.nextInt(8, 26)
            } else {
                burstFactor = 1.0
            }
        }

        if (start > 0 && rng.nextDouble() < s.thinkingPauseProbability) {
            pendingPause += uniform(s.thinkingPauseMinMs, s.thinkingPauseMaxMs)
        }
    }

    private fun interval(c: Char, s: TypingSettings): Double {
        val wpm = s.minWpm * exp(speedPosition * ln(s.maxWpm.toDouble() / s.minWpm))
        var ms = 12000.0 / wpm * wordFactor * burstFactor

        val sigma = s.timingJitter
        ms *= exp(gaussian() * sigma - sigma * sigma / 2)

        val prev = previousChar
        if (s.enableKeyGeometry && prev != null) {
            val a = KeyboardGeometry.position(prev)
            val b = KeyboardGeometry.position(c)
            if (a != null && b != null) {
                val dx = a.first - b.first
                val dy = (a.second - b.second).toDouble()
                ms *= 0.93 + 0.025 * sqrt(dx * dx + dy * dy)
            }
            val f1 = KeyboardGeometry.finger(prev)
            val f2 = KeyboardGeometry.finger(c)
            if (f1 != null && f2 != null) {
                if ((f1 <= 3) != (f2 <= 3)) ms *= 0.92
                else if (f1 == f2 && prev != c) ms *= 1.2
            }
            if ("$prev$c".lowercase() in FAST_BIGRAMS) ms *= 0.85
        }
        if (c.isDigit() || (!c.isLetterOrDigit() && !c.isWhitespace())) ms *= 1.15
        val mapped = UsQwertyKeyMap.mapChar(c, isCapsLockOn()) as? KeyMappingResult.Key
        if ((mapped?.stroke?.modifiers?.toInt() ?: 0) != 0 && prev?.isUpperCase() != true) {
            ms += uniform(20, 60) * min(1.0, 80.0 / wpm)
        }

        if (s.enableWarmupAndFatigue) {
            val progress = min(1.0, typed.toDouble() / s.sessionLengthChars)
            if (progress < 0.10) ms *= 1.0 + 0.15 * (1 - progress / 0.10)
            if (progress > 0.60) ms *= 1.0 + 0.15 * (progress - 0.60) / 0.40
        }

        if (previousInterval > 0) ms = MOMENTUM * previousInterval + (1 - MOMENTUM) * ms
        previousInterval = ms
        val upperBound = max(MAX_INTERVAL_MS, (12_000.0 / s.minWpm) * 4.0)
        return ms.coerceIn(s.minKeyIntervalMs.toDouble(), upperBound)
    }

    private fun tap(c: Char, s: TypingSettings, committed: Int): Keystroke {
        val mapped = UsQwertyKeyMap.mapChar(c, isCapsLockOn()) as KeyMappingResult.Key
        val ms = interval(c, s)
        if (burstLeft > 0) {
            burstLeft--
        }
        previousChar = c
        typed++
        return stroke(mapped.stroke, ms, committed)
    }

    private fun stroke(stroke: HidKeyStroke, ms: Double, committed: Int): Keystroke {
        val hold = min(rng.nextDouble(15.0, 45.0), ms * 0.5).coerceAtLeast(6.0)
        val wait = max(4.0, ms - previousHold) + pendingPause
        pendingPause = 0.0
        previousHold = hold
        return Keystroke(wait.toLong(), hold.toLong(), stroke, committed)
    }

    private fun addBoundaryPause(text: String, next: Int, c: Char, s: TypingSettings) {
        val extra = s.punctuationMultiplier - 1.0
        val base = s.wordBoundaryDelayMs + previousInterval
        val atBreak = next >= text.length || text[next].isWhitespace()
        pendingPause += when {
            c == ' ' || c == '\t' -> s.wordBoundaryDelayMs * logNormal(0.3)
            c == '\n' -> s.wordBoundaryDelayMs + base * extra * 2
            c in ".!?" && atBreak -> base * extra * 2
            c in ",;:" && atBreak -> base * extra
            else -> 0.0
        }
    }

    private suspend fun SequenceScope<Keystroke>.typo(text: String, i: Int, s: TypingSettings): Int {
        val c = text[i]
        val next = text.getOrNull(i + 1)?.takeIf { it.isLetterOrDigit() && isSupportedChar(it) }
        val near = KeyboardGeometry.neighbours(c)

        val options = buildList<Pair<Int, Pair<String, Int>>> {
            if (near.isNotEmpty()) add(55 to (near.random(rng).toString() to 1))
            if (next != null && next != c) add(20 to ("$next$c" to 2))
            add(12 to ("$c$c" to 1))
            if (next != null) add(13 to (next.toString() to 2))
        }
        var roll = rng.nextInt(options.sumOf { it.first })
        val (wrong, covered) = options.first { (weight, _) -> roll -= weight; roll < 0 }.second

        val safe = i
        for (w in wrong) yield(tap(w, s, safe))

        var after = i + covered
        if (rng.nextDouble() < s.delayedCorrectionShare) {
            var more = rng.nextInt(1, 6)
            while (more-- > 0 && after < text.length && text[after].isLetterOrDigit() &&
                isSupportedChar(text[after])
            ) {
                yield(tap(text[after], s, safe))
                after++
            }
        }

        pendingPause += uniform(s.correctionPauseMinMs, s.correctionPauseMaxMs)
        val backspaces = wrong.length + (after - i - covered)
        repeat(backspaces) {
            val ms = max(s.minKeyIntervalMs.toDouble(), previousInterval * rng.nextDouble(0.5, 0.9))
            yield(stroke(HidKeyStroke(0, UsQwertyKeyMap.KEY_BACKSPACE), ms, safe))
        }
        previousChar = null

        for (j in i until after) yield(tap(text[j], s, j + 1))
        if (after > i) addBoundaryPause(text, after, text[after - 1], s)
        return after
    }

    private fun uniform(a: Int, b: Int): Double = if (b > a) rng.nextDouble(a.toDouble(), b.toDouble()) else a.toDouble()

    private fun gaussian(): Double {
        val u1 = rng.nextDouble().coerceIn(UNIFORM_EPSILON, 1.0 - UNIFORM_EPSILON)
        val u2 = rng.nextDouble()
        val z = sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)
        return z.coerceIn(-GAUSSIAN_SIGMA_CLAMP, GAUSSIAN_SIGMA_CLAMP)
    }

    private fun logNormal(sigma: Double): Double = exp(gaussian() * sigma - sigma * sigma / 2)
}
