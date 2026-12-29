package com.shyam.autotypex1.bluetooth

import kotlinx.coroutines.flow.StateFlow

/**
 * Discovers nearby Bluetooth devices and tracks paired devices.
 */
interface BluetoothScanner {
    val devices: StateFlow<List<BluetoothDeviceInfo>>
    val isScanning: StateFlow<Boolean>

    fun loadPairedDevices()
    fun startScan(): Boolean
    fun stopScan()
}
