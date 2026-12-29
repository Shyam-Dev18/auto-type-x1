/*
 * Human-like typing runner over a suspending HID KeyboardSink.
 */
package com.shyam.autotypex1.core.typing

import com.shyam.autotypex1.core.keyboard.HidKeyboardDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Suspending HID output port; [send] must route through the single Mutex-guarded sender.
 */
interface KeyboardSink {
    suspend fun send(report: ByteArray): Boolean
    fun isCapsLockOn(): Boolean
    suspend fun requestDisconnect()
}

/**
 * Single source of truth for typing session state across service, UI, and notification.
 */
sealed interface TypingState {
    data object Idle : TypingState
    data class Starting(
        val committed: Int,
        val total: Int,
        val elapsedMillis: Long = 0L
    ) : TypingState

    data class Typing(
        val committed: Int,
        val total: Int,
        val elapsedMillis: Long = 0L
    ) : TypingState

    data class Paused(
        val committed: Int,
        val total: Int,
        val elapsedMillis: Long = 0L,
        val linkLost: Boolean = false
    ) : TypingState

    data class Interrupted(
        val reason: String,
        val committed: Int,
        val total: Int,
        val elapsedMillis: Long = 0L
    ) : TypingState

    data class Completed(
        val total: Int,
        val elapsedMillis: Long = 0L
    ) : TypingState

    data class Stopped(
        val committed: Int,
        val total: Int,
        val elapsedMillis: Long = 0L
    ) : TypingState
}

/**
 * Executes [TypingPlanner] keystrokes with press/release safety, link-loss pause, and elapsed tracking.
 */
class HumanTypingEngine(
    private val sink: KeyboardSink,
    private val monotonicClock: MonotonicClock = MonotonicClock { System.nanoTime() / 1_000_000L },
    private val delayProvider: DelayProvider = DelayProvider { ms -> delay(ms) }
) {
    private val _state = MutableStateFlow<TypingState>(TypingState.Idle)
    val state: StateFlow<TypingState> = _state.asStateFlow()

    private val paused = MutableStateFlow(false)

    @Volatile private var linkLost = false
    @Volatile private var committed = 0
    @Volatile private var total = 0
    @Volatile private var running = false
    @Volatile private var releaseBeforeNextKey = false

    private var accumulatedActiveMillis: Long = 0L
    private var activeSegmentStartMillis: Long? = null

    fun pause(linkLost: Boolean = false) {
        if (!running) return
        this.linkLost = linkLost
        releaseBeforeNextKey = true
        freezeActiveElapsed()
        paused.value = true
        _state.value = TypingState.Paused(committed, total, accumulatedActiveMillis, linkLost)
    }

    fun resume() {
        if (!running) return
        linkLost = false
        releaseBeforeNextKey = true
        activeSegmentStartMillis = monotonicClock.elapsedMillis()
        paused.value = false
        _state.value = TypingState.Typing(committed, total, currentElapsedMillis())
    }

    suspend fun type(
        text: String,
        settings: () -> TypingSettings,
        startDelayMs: Long = START_DELAY_MS,
        startAt: Int = 0,
        seed: Long = Random.nextLong()
    ) {
        check(!running) { "Already typing" }
        running = true
        paused.value = false
        linkLost = false
        releaseBeforeNextKey = false
        total = TypingPlanner.normalize(text).length
        committed = startAt.coerceIn(0, total)
        accumulatedActiveMillis = 0L
        activeSegmentStartMillis = null

        var finished = false
        var interruptedReason: String? = null
        var cancelled = false
        try {
            if (startDelayMs > 0L) {
                _state.value = TypingState.Starting(committed, total, 0L)
                delayProvider.delayMillis(startDelayMs)
            }

            if (paused.value) {
                paused.first { !it }
            }

            activeSegmentStartMillis = monotonicClock.elapsedMillis()
            _state.value = TypingState.Typing(committed, total, currentElapsedMillis())

            val planner = TypingPlanner(
                settings = settings,
                isCapsLockOn = { sink.isCapsLockOn() },
                seed = seed
            )

            for (k in planner.plan(text, startAt)) {
                delayProvider.delayMillis(k.delayMs)
                if (paused.value) {
                    withContext(NonCancellable) { releaseAll() }
                    paused.first { !it }
                }
                if (releaseBeforeNextKey) {
                    releaseBeforeNextKey = false
                    if (!releaseAll()) {
                        interruptedReason = MSG_RELEASE_FAILED
                        break
                    }
                }
                val pressFailure = press(k)
                if (pressFailure != null) {
                    interruptedReason = pressFailure
                    break
                }
                committed = k.committed
                if (!paused.value) {
                    _state.value = TypingState.Typing(committed, total, currentElapsedMillis())
                }
            }

            if (interruptedReason == null) {
                committed = total
                finished = true
            }
        } catch (e: CancellationException) {
            cancelled = true
            throw e
        } finally {
            freezeActiveElapsed()
            val released = withContext(NonCancellable) { releaseAll() }
            if (!released && !cancelled) {
                finished = false
                interruptedReason = interruptedReason ?: MSG_RELEASE_FAILED
            }
            running = false
            _state.value = when {
                cancelled -> TypingState.Stopped(committed, total, accumulatedActiveMillis)
                finished -> TypingState.Completed(total, accumulatedActiveMillis)
                interruptedReason != null -> TypingState.Interrupted(
                    reason = interruptedReason,
                    committed = committed,
                    total = total,
                    elapsedMillis = accumulatedActiveMillis
                )
                else -> TypingState.Stopped(committed, total, accumulatedActiveMillis)
            }
        }
    }

    /**
     * Sends press reports with up to [PRESS_RETRY_COUNT] retries (50 ms apart).
     * Returns an error message if interrupted, or null on success.
     */
    private suspend fun press(k: Keystroke): String? {
        while (true) {
            if (paused.value) {
                paused.first { !it }
            }
            if (releaseBeforeNextKey) {
                releaseBeforeNextKey = false
                if (!releaseAll()) {
                    return MSG_RELEASE_FAILED
                }
            }

            var sent = false
            repeat(PRESS_RETRY_COUNT + 1) { attempt ->
                if (paused.value) return@repeat
                val ok = sendKeyPressOnce(k)
                if (ok) {
                    sent = true
                    return@repeat
                }
                withContext(NonCancellable) { releaseAll() }
                if (attempt < PRESS_RETRY_COUNT) {
                    delayProvider.delayMillis(PRESS_RETRY_DELAY_MS)
                }
            }

            if (!sent) {
                if (paused.value) {
                    continue
                }
                withContext(NonCancellable) { releaseAll() }
                return MSG_PRESS_FAILED
            }
            break
        }

        var holdCompleted = false
        try {
            delayProvider.delayMillis(k.holdMs)
            holdCompleted = true
        } finally {
            val released = withContext(NonCancellable) { releaseAll() }
            if (!released && holdCompleted) {
                return MSG_RELEASE_FAILED
            }
        }
        return null
    }

    private suspend fun sendKeyPressOnce(k: Keystroke): Boolean {
        val modifier = k.stroke.modifiers.toInt() and 0xFF
        val usage = k.stroke.usageId.toInt() and 0xFF
        return sink.send(report(modifier, usage))
    }

    /**
     * Sends release-all, retrying up to [RELEASE_RETRY_COUNT] times.
     * Requests disconnect if release keeps failing so the host drops held keys.
     */
    private suspend fun releaseAll(): Boolean {
        repeat(RELEASE_RETRY_COUNT + 1) { attempt ->
            if (sink.send(HidKeyboardDescriptor.RELEASE_REPORT)) return true
            if (attempt < RELEASE_RETRY_COUNT) {
                delayProvider.delayMillis(RELEASE_RETRY_DELAY_MS)
            }
        }
        sink.requestDisconnect()
        return false
    }

    private fun currentElapsedMillis(): Long {
        val start = activeSegmentStartMillis ?: return accumulatedActiveMillis
        val delta = (monotonicClock.elapsedMillis() - start).coerceAtLeast(0L)
        return accumulatedActiveMillis + delta
    }

    private fun freezeActiveElapsed() {
        accumulatedActiveMillis = currentElapsedMillis()
        activeSegmentStartMillis = null
    }

    private fun report(modifier: Int, usage: Int) =
        byteArrayOf(modifier.toByte(), 0, usage.toByte(), 0, 0, 0, 0, 0)

    companion object {
        const val START_DELAY_MS = 1_000L
        const val PRESS_RETRY_COUNT = 3
        const val PRESS_RETRY_DELAY_MS = 50L
        const val RELEASE_RETRY_COUNT = 5
        const val RELEASE_RETRY_DELAY_MS = 20L

        private const val MSG_PRESS_FAILED = "Could not send key press"
        private const val MSG_RELEASE_FAILED = "Key release failed; disconnected for safety"
    }
}
