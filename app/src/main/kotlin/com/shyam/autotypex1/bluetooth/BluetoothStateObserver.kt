package com.shyam.autotypex1.bluetooth

import kotlinx.coroutines.flow.StateFlow

/**
 * Observes whether the device Bluetooth adapter is currently enabled.
 */
interface BluetoothStateObserver {
    val isBluetoothEnabled: StateFlow<Boolean>
    fun refresh()
}
