package com.shyam.autotypex1.ui.home

import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.DeviceType

enum class RecentDeviceStatus {
    CONNECTED,
    CONNECTING,
    TAP_TO_CONNECT,
    BLUETOOTH_OFF
}

data class RecentDeviceUiItem(
    val name: String,
    val address: String,
    val status: RecentDeviceStatus,
    val deviceType: DeviceType = DeviceType.UNKNOWN
)

data class ReconnectTarget(
    val name: String,
    val address: String
)

/**
 * Immutable UI state for the Home screen.
 */
data class HomeUiState(
    val isBluetoothEnabled: Boolean = true,
    val connectionState: ConnectionState = ConnectionState.Ready,
    val recentDevices: List<RecentDeviceUiItem> = emptyList(),
    val reconnectTarget: ReconnectTarget? = null,
    val pendingDeleteDevice: RecentDeviceUiItem? = null,
    val pendingSwitchDevice: RecentDeviceUiItem? = null,
    val isScriptsLoading: Boolean = true,
    val selectedScriptTitle: String? = null,
    val busyNotice: String? = null
)
