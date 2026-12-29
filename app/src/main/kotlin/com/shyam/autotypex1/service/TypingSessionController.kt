package com.shyam.autotypex1.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.shyam.autotypex1.core.typing.TypingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared state holder updated by [HidConnectionService] and observed by UI.
 */
class TypingSessionStateHolder {
    private val _typingState = MutableStateFlow<TypingState>(TypingState.Idle)
    val typingState: StateFlow<TypingState> = _typingState.asStateFlow()

    private val _sessionDeviceAddress = MutableStateFlow<String?>(null)
    val sessionDeviceAddress: StateFlow<String?> = _sessionDeviceAddress.asStateFlow()

    fun update(state: TypingState, deviceAddress: String?) {
        _typingState.value = state
        _sessionDeviceAddress.value = deviceAddress
    }
}

/**
 * Sends typing session commands to [HidConnectionService] and exposes observed [TypingState].
 */
interface TypingSessionController {
    val typingState: StateFlow<TypingState>
    val sessionDeviceAddress: StateFlow<String?>
    fun start(scriptText: String)
    fun pause()
    fun resume()
    fun restart()
    fun stop()
    fun reset()
}

class AndroidTypingSessionController(
    private val context: Context,
    stateHolder: TypingSessionStateHolder
) : TypingSessionController {

    override val typingState: StateFlow<TypingState> = stateHolder.typingState
    override val sessionDeviceAddress: StateFlow<String?> = stateHolder.sessionDeviceAddress

    override fun start(scriptText: String) {
        val intent = Intent(context, HidConnectionService::class.java).apply {
            action = HidConnectionService.ACTION_START_TYPING
            putExtra(HidConnectionService.EXTRA_SCRIPT_TEXT, scriptText)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    override fun pause() = sendAction(HidConnectionService.ACTION_PAUSE_TYPING)
    override fun resume() = sendAction(HidConnectionService.ACTION_RESUME_TYPING)
    override fun restart() = sendAction(HidConnectionService.ACTION_RESTART_TYPING)
    override fun stop() = sendAction(HidConnectionService.ACTION_STOP_TYPING)
    override fun reset() = sendAction(HidConnectionService.ACTION_RESET_TYPING)

    private fun sendAction(action: String) {
        val intent = Intent(context, HidConnectionService::class.java).apply {
            this.action = action
        }
        ContextCompat.startForegroundService(context, intent)
    }
}
