package com.shyam.autotypex1.bluetooth

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [BluetoothStateObserver] implementation backed by [BluetoothManager] and system state broadcasts.
 */
class AndroidBluetoothStateObserver(
    private val context: Context
) : BluetoothStateObserver {

    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val _isBluetoothEnabled = MutableStateFlow(readBluetoothEnabled())
    override val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            when (state) {
                BluetoothAdapter.STATE_ON -> _isBluetoothEnabled.value = true
                BluetoothAdapter.STATE_OFF -> _isBluetoothEnabled.value = false
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(
            context,
            stateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun refresh() {
        _isBluetoothEnabled.value = readBluetoothEnabled()
    }

    private fun readBluetoothEnabled(): Boolean {
        return bluetoothManager?.adapter?.isEnabled == true
    }
}
