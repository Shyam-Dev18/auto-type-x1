package com.shyam.autotypex1.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.shyam.autotypex1.core.validation.InputValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android implementation of [BluetoothScanner] backed by [BluetoothAdapter] discovery.
 */
class AndroidBluetoothScanner(
    private val context: Context,
    private val onPairedDevicesSnapshot: (Set<String>) -> Unit = {},
    private val onDeviceUnpaired: (String) -> Unit = {}
) : BluetoothScanner {

    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val deviceMap = LinkedHashMap<String, BluetoothDeviceInfo>()
    private val _devices = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
    override val devices: StateFlow<List<BluetoothDeviceInfo>> = _devices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    override val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }
                BluetoothDevice.ACTION_FOUND,
                BluetoothDevice.ACTION_NAME_CHANGED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    ) ?: return
                    upsertDevice(device)
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    ) ?: return
                    val newState = intent.getIntExtra(
                        BluetoothDevice.EXTRA_BOND_STATE,
                        BluetoothDevice.BOND_NONE
                    )
                    if (newState == BluetoothDevice.BOND_NONE && adapter?.state == BluetoothAdapter.STATE_ON) {
                        onDeviceUnpaired(device.address)
                    }
                    upsertDevice(device)
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            discoveryReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    @SuppressLint("MissingPermission")
    override fun loadPairedDevices() {
        val currentAdapter = adapter ?: return
        if (currentAdapter.state != BluetoothAdapter.STATE_ON) {
            return
        }
        if (!hasConnectPermission()) {
            return
        }
        val bonded = try {
            currentAdapter.bondedDevices
        } catch (_: SecurityException) {
            return
        } ?: return

        val bondedAddresses = bonded.mapTo(HashSet()) { it.address }
        deviceMap.entries.removeAll { (_, info) -> info.isPaired && info.address !in bondedAddresses }
        bonded.forEach { device ->
            upsertDevice(device, emitImmediately = false)
        }
        onPairedDevicesSnapshot(bondedAddresses)
        emitList()
    }

    private fun hasConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    override fun startScan(): Boolean {
        loadPairedDevices()
        val currentAdapter = adapter ?: return false
        return try {
            if (currentAdapter.isDiscovering) {
                currentAdapter.cancelDiscovery()
            }
            val started = currentAdapter.startDiscovery()
            _isScanning.value = started
            started
        } catch (_: SecurityException) {
            _isScanning.value = false
            false
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopScan() {
        try {
            if (adapter?.isDiscovering == true) {
                adapter?.cancelDiscovery()
            }
        } catch (_: SecurityException) {
            // Ignore when permission is missing.
        } finally {
            _isScanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    private fun upsertDevice(device: BluetoothDevice, emitImmediately: Boolean = true) {
        val rawName = try {
            device.name
        } catch (_: SecurityException) {
            null
        }
        val name = InputValidation.sanitizeDeviceName(rawName)
        val isPaired = try {
            device.bondState == BluetoothDevice.BOND_BONDED
        } catch (_: SecurityException) {
            false
        }
        val deviceType = try {
            DeviceType.fromBluetoothClass(device.bluetoothClass)
        } catch (_: SecurityException) {
            DeviceType.UNKNOWN
        }
        val existing = deviceMap[device.address]
        val resolvedName = if (name == InputValidation.UNKNOWN_DEVICE_NAME && existing != null) {
            existing.name
        } else {
            name
        }
        val resolvedType = if (deviceType == DeviceType.UNKNOWN && existing != null) {
            existing.deviceType
        } else {
            deviceType
        }
        deviceMap[device.address] = BluetoothDeviceInfo(
            name = resolvedName,
            address = device.address,
            isPaired = isPaired,
            deviceType = resolvedType
        )
        if (emitImmediately) {
            emitList()
        }
    }

    private fun emitList() {
        _devices.value = deviceMap.values.sortedByDescending { it.isPaired }
    }

    private companion object {
        const val UNKNOWN_DEVICE_NAME = "Unknown device"
    }
}
