package com.shyam.autotypex1.bluetooth

/**
 * Represents a Bluetooth device shown in discovery and connection UI.
 */
data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val deviceType: DeviceType = DeviceType.UNKNOWN
)

/**
 * Single source of truth for Bluetooth HID keyboard lifecycle and connection state.
 */
sealed interface ConnectionState {
    data object BluetoothOff : ConnectionState
    data object Preparing : ConnectionState
    data object Ready : ConnectionState
    data class Pairing(val device: BluetoothDeviceInfo) : ConnectionState
    data class Connecting(val device: BluetoothDeviceInfo) : ConnectionState
    data class Connected(val device: BluetoothDeviceInfo) : ConnectionState
    data object Disconnecting : ConnectionState
    data class Failed(
        val reason: String,
        val isPairedDeviceFailure: Boolean = false,
        val targetDevice: BluetoothDeviceInfo? = null,
        val isHidUnsupported: Boolean = false,
        val isHidInitializationFailure: Boolean = false
    ) : ConnectionState
}
