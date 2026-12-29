package com.shyam.autotypex1.bluetooth

import kotlinx.coroutines.flow.StateFlow

/**
 * Persisted record of a recently connected Bluetooth device.
 */
data class RecentDeviceEntry(
    val address: String,
    val name: String,
    val deviceType: DeviceType,
    val connectedAtMillis: Long
)

/**
 * Stores recently connected devices in newest-first order.
 */
interface RecentDeviceRepository {
    val recentDevices: StateFlow<List<RecentDeviceEntry>>

    fun recordConnected(
        device: BluetoothDeviceInfo,
        timestampMillis: Long = System.currentTimeMillis()
    )

    fun remove(address: String)
    fun pruneUnpaired(pairedAddresses: Set<String>)
}
