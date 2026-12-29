package com.shyam.autotypex1.ui.adddevice

import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.ConnectionState

/**
 * Immutable UI state for the Add Device screen.
 */
data class AddDeviceUiState(
    val devices: List<BluetoothDeviceInfo> = emptyList(),
    val isScanning: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.Ready,
    val busyNotice: String? = null,
    val showLocationHint: Boolean = false
)
