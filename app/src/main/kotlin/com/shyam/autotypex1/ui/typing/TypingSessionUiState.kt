package com.shyam.autotypex1.ui.typing

import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.core.keyboard.UnsupportedCharacterReport
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.typing.TypingState

/**
 * Immutable UI state for the Typing Session screen.
 */
data class TypingSessionUiState(
    val isLoading: Boolean = true,
    val connectionState: ConnectionState = ConnectionState.Ready,
    val selectedScript: Script? = null,
    val typingState: TypingState = TypingState.Idle,
    val sessionDeviceAddress: String? = null,
    val unsupportedReport: UnsupportedCharacterReport = UnsupportedCharacterReport(emptyList(), 0)
) {
    val isConnected: Boolean get() = connectionState is ConnectionState.Connected
    val connectedAddress: String? get() = (connectionState as? ConnectionState.Connected)?.device?.address
    val isSameDevice: Boolean get() = connectedAddress != null && connectedAddress == sessionDeviceAddress
    val canStart: Boolean get() = isConnected && selectedScript != null && !isLoading
    val canResume: Boolean get() = isConnected && (sessionDeviceAddress == null || isSameDevice)
}
