package com.shyam.autotypex1.bluetooth

import kotlinx.coroutines.flow.StateFlow

/**
 * Manages Bluetooth HID device profile registration, pairing, connection, and report sending.
 */
interface HidConnectionManager {
    val connectionState: StateFlow<ConnectionState>
    val busyNotice: StateFlow<String?>

    suspend fun ensureRegistered(userInitiated: Boolean): Boolean
    fun connectToDevice(address: String)
    fun retry()
    fun disconnect()
    fun teardown()
    fun onTaskRemovedNotConnected()
    fun onBluetoothStateChanged(enabled: Boolean)
    fun onPermissionsRevoked()
    fun onDeviceUnpaired(address: String)
    fun clearBusyNotice()
    suspend fun sendHidReport(report: ByteArray): Boolean
    fun isCapsLockOn(): Boolean
}
