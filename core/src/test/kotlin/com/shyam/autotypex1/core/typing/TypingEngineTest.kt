package com.shyam.autotypex1.core.typing

import com.shyam.autotypex1.core.keyboard.HidKeyboardDescriptor
import com.shyam.autotypex1.core.keyboard.KeyMappingResult
import com.shyam.autotypex1.core.keyboard.UsQwertyKeyMap
import com.shyam.autotypex1.core.validation.InputValidation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingEngineTest {

    private val richScript =
        "Hello, World!\tLine 2\nCAFÉ café 😀\n0123456789 !@#\$%^&*()_+-=[]\\{}|;':\",./<>?"

    private val expectedRichOutput =
        "Hello, World!\tLine 2\nCAF caf \n0123456789 !@#\$%^&*()_+-=[]\\{}|;':\",./<>?"

    @Test
    fun `replays exact text across seeds presets 50 percent typo rate and caps lock`() = runTest {
        val seeds = listOf(1L, 7L, 42L, 99L, 2026L)
        for (capsLock in listOf(false, true)) {
            for (preset in TypingPreset.entries) {
                for (seed in seeds) {
                    val sink = ReplayingKeyboardSink(capsLock = capsLock)
                    val engine = HumanTypingEngine(sink = sink, delayProvider = {})
                    engine.type(
                        text = richScript,
                        settings = { preset.settings },
                        startDelayMs = 0L,
                        seed = seed
                    )
                    assertTrue(engine.state.value is TypingState.Completed)
                    assertEquals(expectedRichOutput, sink.buffer.toString())
                    assertArrayEquals(HidKeyboardDescriptor.RELEASE_REPORT, sink.reports.last())
                }
            }

            @Test
            fun `default start delay is reduced and first character is typed exactly once`() = runTest {
                val delays = mutableListOf<Long>()
                val sink = ReplayingKeyboardSink()
                val engine = HumanTypingEngine(
                    sink = sink,
                    delayProvider = { delays += it }
                )

                engine.type(
                    text = "a",
                    settings = { TypingSettings(typoRate = 0.0) },
                    seed = 1L
                )

                assertEquals(1_000L, HumanTypingEngine.START_DELAY_MS)
                assertEquals(HumanTypingEngine.START_DELAY_MS, delays.first())
                assertEquals("a", sink.buffer.toString())
                assertTrue(engine.state.value is TypingState.Completed)
            }

            // Also test 50% typo rate across multiple seeds.
            val highTypo = TypingSettings(typoRate = 0.50)
            for (seed in seeds) {
                val sink = ReplayingKeyboardSink(capsLock = capsLock)
                val engine = HumanTypingEngine(sink = sink, delayProvider = {})
                engine.type(
                    text = richScript,
                    settings = { highTypo },
                    startDelayMs = 0L,
                    seed = seed
                )
                assertTrue(engine.state.value is TypingState.Completed)
                assertEquals(expectedRichOutput, sink.buffer.toString())
                assertArrayEquals(HidKeyboardDescriptor.RELEASE_REPORT, sink.reports.last())
            }
        }
    }

    @Test
    fun `pause and resume mid typo produces exact output`() = runTest {
        val sink = ReplayingKeyboardSink()
        lateinit var engine: HumanTypingEngine
        var pausedMidTypo = false

        engine = HumanTypingEngine(sink = sink, delayProvider = {})
        val job = launch {
            engine.type(
                text = "the quick brown fox jumps over the lazy dog",
                settings = { TypingSettings(typoRate = 0.50) },
                startDelayMs = 0L,
                seed = 12345L
            )
        }

        // Let it start and pause as soon as a backspace appears (mid-typo), then resume.
        sink.onReport = { report ->
            if (!pausedMidTypo && report[2] == UsQwertyKeyMap.KEY_BACKSPACE) {
                pausedMidTypo = true
                engine.pause(linkLost = false)
            }
        }
        testScheduler.advanceUntilIdle()
        if (engine.state.value is TypingState.Paused) {
            engine.resume()
            testScheduler.advanceUntilIdle()
        }
        job.join()

        assertTrue(engine.state.value is TypingState.Completed)
        assertEquals("the quick brown fox jumps over the lazy dog", sink.buffer.toString())
    }

    @Test
    fun `failing or cancelling at every report always ends with release or disconnect`() = runTest {
        // Dry run to count total non-release reports for a short script.
        val probeSink = ReplayingKeyboardSink()
        val probeEngine = HumanTypingEngine(sink = probeSink, delayProvider = {})
        probeEngine.type("Ab!", settings = { TypingSettings(typoRate = 0.0) }, startDelayMs = 0L, seed = 1L)
        val totalReports = probeSink.reports.size
        assertTrue(totalReports > 0)

        for (failIndex in 1..totalReports) {
            val sink = ReplayingKeyboardSink(failAtReportIndex = failIndex)
            val engine = HumanTypingEngine(sink = sink, delayProvider = {})
            engine.type("Ab!", settings = { TypingSettings(typoRate = 0.0) }, startDelayMs = 0L, seed = 1L)

            val lastIsRelease = sink.reports.lastOrNull()?.contentEquals(HidKeyboardDescriptor.RELEASE_REPORT) == true
            assertTrue(
                "At failIndex=$failIndex, expected last report release or disconnectRequested",
                lastIsRelease || sink.disconnectRequested
            )
            assertTrue(
                "Expected Interrupted at failIndex=$failIndex, got ${engine.state.value}",
                engine.state.value is TypingState.Interrupted
            )
        }

        // Also cancel mid-hold.
        val cancelSink = ReplayingKeyboardSink()
        val cancelEngine = HumanTypingEngine(sink = cancelSink, delayProvider = {})
        var cancelJob: kotlinx.coroutines.Job? = null
        cancelSink.onReport = { report ->
            if (report[2] != 0.toByte()) {
                cancelJob?.cancel()
            }
        }
        cancelJob = launch {
            cancelEngine.type("Ab!", settings = { TypingSettings(typoRate = 0.0) }, startDelayMs = 0L, seed = 1L)
        }
        testScheduler.advanceUntilIdle()
        assertArrayEquals(HidKeyboardDescriptor.RELEASE_REPORT, cancelSink.reports.last())
        assertFalse(cancelSink.disconnectRequested)
    }

    @Test
    fun `elapsed time excludes start delay and pause duration across resume`() = runTest {
        var nowMillis = 0L
        val sink = ReplayingKeyboardSink()
        lateinit var engine: HumanTypingEngine
        var pausedOnce = false

        engine = HumanTypingEngine(
            sink = sink,
            monotonicClock = { nowMillis },
            delayProvider = { ms ->
                nowMillis += ms
                if (!pausedOnce && ms > 0L && engine.state.value is TypingState.Typing) {
                    pausedOnce = true
                    engine.pause()
                }
            }
        )

        val job = launch {
            engine.type("ab", settings = { TypingSettings(typoRate = 0.0) }, startDelayMs = 3_000L, seed = 1L)
        }
        testScheduler.advanceUntilIdle()

        val paused = engine.state.value as TypingState.Paused
        val activeBeforePause = paused.elapsedMillis

        // 10 seconds while paused must not be counted.
        nowMillis += 10_000L
        engine.resume()
        testScheduler.advanceUntilIdle()
        job.join()

        val completed = engine.state.value as TypingState.Completed
        assertTrue(completed.elapsedMillis >= activeBeforePause)
        assertTrue(completed.elapsedMillis < 10_000L)
    }

    @Test
    fun `preserves exact symbol string and repeated consecutive characters`() = runTest {
        val exactInput = "Hello *World* - Testing_123! @#\$%^&()[]{};:'\",.<>?/+=~"
        val normalized = InputValidation.normalizeAndCapContent(exactInput)
        assertEquals(exactInput, normalized.text)
        assertFalse(normalized.wasTruncated)

        val sink = ReplayingKeyboardSink()
        val engine = HumanTypingEngine(sink = sink, delayProvider = {})
        engine.type(exactInput, settings = { TypingPreset.FAST.settings }, startDelayMs = 0L, seed = 77L)
        assertEquals(exactInput, sink.buffer.toString())

        // Repeated consecutive characters & multiline paragraph
        val repeated = "aaabbbCCC***---\nLine 2\n\nLine 4   end"
        val sink2 = ReplayingKeyboardSink()
        val engine2 = HumanTypingEngine(sink = sink2, delayProvider = {})
        engine2.type(repeated, settings = { TypingPreset.SPEED_DEMON.settings }, startDelayMs = 0L, seed = 88L)
        assertEquals(repeated, sink2.buffer.toString())
    }

    @Test
    fun `empty input and repeated sessions with rapid setting changes and high jitter succeed`() = runTest {
        val engine = HumanTypingEngine(sink = ReplayingKeyboardSink(), delayProvider = {})
        engine.type("", settings = { TypingSettings() }, startDelayMs = 0L, seed = 1L)
        assertTrue(engine.state.value is TypingState.Completed)

        // High jitter (100%) + all features enabled + rapid setting changes mid-typing.
        val recordedDelays = mutableListOf<Long>()
        var currentSettings = TypingSettings(
            minWpm = 10,
            maxWpm = 400,
            timingJitter = 1.0,
            typoRate = 0.25,
            wordBoundaryDelayMs = 500,
            punctuationMultiplier = 4.0,
            thinkingPauseProbability = 0.50,
            burstVariation = 0.90,
            correctionPauseMinMs = 100,
            correctionPauseMaxMs = 500
        )
        val longText = "The quick brown fox jumps over the lazy dog. ".repeat(10).trim()
        val sink = ReplayingKeyboardSink()
        val jitterEngine = HumanTypingEngine(
            sink = sink,
            delayProvider = { ms ->
                recordedDelays.add(ms)
                assertTrue("Delay must be non-negative and bounded, was $ms", ms in 0L..60_000L)
            }
        )
        sink.onReport = {
            currentSettings = if (currentSettings.minWpm == 10) {
                TypingPreset.FAST.settings
            } else {
                TypingPreset.SLOW.settings
            }
        }
        jitterEngine.type(longText, settings = { currentSettings }, startDelayMs = 0L, seed = 555L)
        assertTrue(jitterEngine.state.value is TypingState.Completed)
        assertEquals(longText, sink.buffer.toString())
        assertTrue(recordedDelays.isNotEmpty())
    }

    @Test
    fun `each configuration setting produces measurable expected behavior`() = runTest {
        val sample = "hello world, test! next."
        fun totalDuration(settings: TypingSettings, seed: Long = 10L): Long {
            return TypingPlanner(settings = { settings }, seed = seed)
                .plan(sample)
                .sumOf { it.delayMs + it.holdMs }
        }

        val base = TypingSettings(
            minWpm = 100,
            maxWpm = 100,
            timingJitter = 0.0,
            typoRate = 0.0,
            wordBoundaryDelayMs = 0,
            punctuationMultiplier = 1.0,
            thinkingPauseProbability = 0.0,
            burstVariation = 0.0,
            correctionPauseMinMs = 0,
            correctionPauseMaxMs = 0
        )

        // 1. Speed: slower WPM takes longer than faster WPM.
        val slowDuration = totalDuration(base.copy(minWpm = 30, maxWpm = 30))
        val fastDuration = totalDuration(base.copy(minWpm = 200, maxWpm = 200))
        assertTrue("Expected slow ($slowDuration) > fast ($fastDuration)", slowDuration > fastDuration)

        // 2. Word boundary delay: 1000ms adds > 1000ms across spaces.
        val withWordDelay = totalDuration(base.copy(wordBoundaryDelayMs = 1000))
        assertTrue(withWordDelay > fastDuration + 1000L)

        // 3. Punctuation multiplier: 5.0x adds > 1.0x on comma/exclamation/period.
        val withPunct = totalDuration(base.copy(punctuationMultiplier = 5.0))
        val withoutPunct = totalDuration(base)
        assertTrue(withPunct > withoutPunct)

        // 4. Thinking pause probability: 100% adds thinking pauses between words.
        val withThinking = totalDuration(base.copy(thinkingPauseProbability = 1.0))
        assertTrue(withThinking > withoutPunct + 500L)

        // 5. Typo rate: 50% introduces backspaces; 0% introduces zero backspaces.
        val noTypoKeys = TypingPlanner(settings = { base }, seed = 10L).plan(sample).toList()
        val highTypoKeys = TypingPlanner(settings = { base.copy(typoRate = 0.50) }, seed = 10L).plan(sample).toList()
        assertEquals(0, noTypoKeys.count { it.stroke.usageId == UsQwertyKeyMap.KEY_BACKSPACE })
        assertTrue(highTypoKeys.count { it.stroke.usageId == UsQwertyKeyMap.KEY_BACKSPACE } > 0)

        // 6. Correction pause: higher correction pause increases total duration when typos occur.
        val shortCorr = totalDuration(base.copy(typoRate = 0.50, correctionPauseMinMs = 0, correctionPauseMaxMs = 0))
        val longCorr = totalDuration(base.copy(typoRate = 0.50, correctionPauseMinMs = 1000, correctionPauseMaxMs = 1000))
        assertTrue(longCorr > shortCorr + 500L)

        // 7. Timing jitter: 0.0 has no random spread vs 0.50 produces different intervals.
        val zeroJitter = TypingPlanner(settings = { base }, seed = 10L).plan("aaaaaaaaaa").map { it.delayMs }.toList()
        val highJitter = TypingPlanner(settings = { base.copy(timingJitter = 0.50) }, seed = 10L).plan("aaaaaaaaaa").map { it.delayMs }.toList()
        assertTrue(highJitter != zeroJitter)
    }

    @Test
    fun `elapsed time formatter formats mm ss and h mm ss`() {
        assertEquals("00:05", ElapsedTimeFormatter.format(5_200L))
        assertEquals("02:03", ElapsedTimeFormatter.format(123_000L))
        assertEquals("1:01:05", ElapsedTimeFormatter.format(3_665_000L))
    }

    private class ReplayingKeyboardSink(
        private val capsLock: Boolean = false,
        private val failAtReportIndex: Int = Int.MAX_VALUE
    ) : KeyboardSink {
        val reports = mutableListOf<ByteArray>()
        val buffer = StringBuilder()
        var disconnectRequested = false
            private set
        var onReport: ((ByteArray) -> Unit)? = null

        private var activeKeyDown = false

        override suspend fun send(report: ByteArray): Boolean {
            val copy = report.copyOf()
            if (reports.size + 1 >= failAtReportIndex) {
                return false
            }
            reports.add(copy)
            onReport?.invoke(copy)

            val modifiers = copy[0].toInt() and 0xFF
            val usage = copy[2]
            if (usage == 0.toByte()) {
                if (modifiers == 0) {
                    activeKeyDown = false
                }
                return true
            }

            if (!activeKeyDown) {
                activeKeyDown = true
                if (usage == UsQwertyKeyMap.KEY_BACKSPACE) {
                    if (buffer.isNotEmpty()) buffer.deleteCharAt(buffer.length - 1)
                } else {
                    val shiftPressed = (modifiers and HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT.toInt()) != 0
                    val decoded = decodeUsage(usage, shiftPressed, capsLock)
                    if (decoded != null) buffer.append(decoded)
                }
            }
            return true
        }

        override fun isCapsLockOn(): Boolean = capsLock

        override suspend fun requestDisconnect() {
            disconnectRequested = true
        }

        private fun decodeUsage(usage: Byte, shiftPressed: Boolean, capsLockOn: Boolean): Char? {
            val shiftByte = if (shiftPressed) HidKeyboardDescriptor.MODIFIER_LEFT_SHIFT else HidKeyboardDescriptor.MODIFIER_NONE
            for (code in 0x20..0x7E) {
                val ch = code.toChar()
                val res = UsQwertyKeyMap.mapChar(ch, capsLockOn)
                if (res is KeyMappingResult.Key && res.stroke.usageId == usage && res.stroke.modifiers == shiftByte) {
                    return ch
                }
            }
            if (usage == UsQwertyKeyMap.KEY_ENTER) return '\n'
            if (usage == UsQwertyKeyMap.KEY_TAB) return '\t'
            return null
        }
    }
}
