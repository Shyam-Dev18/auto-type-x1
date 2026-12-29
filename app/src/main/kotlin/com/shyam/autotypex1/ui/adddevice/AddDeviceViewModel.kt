package com.shyam.autotypex1.ui.adddevice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.BluetoothScanner
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.service.HidServiceController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Coordinates Bluetooth discovery and HID pairing/connection on the Add Device screen.
 */
class AddDeviceViewModel(
    private val bluetoothScanner: BluetoothScanner,
    private val hidConnectionManager: HidConnectionManager,
    private val hidServiceController: HidServiceController,
    observerDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {

    private val showLocationHint = MutableStateFlow(false)
    private val _navigateHomeEvents = Channel<Unit>(Channel.BUFFERED)
    val navigateHomeEvents: Flow<Unit> = _navigateHomeEvents.receiveAsFlow()

    private var isScreenVisible = false
    private var pendingScreenConnectionAddress: String? = null
    private var awaitingDiscoverableConnection = false

    val uiState: StateFlow<AddDeviceUiState> = combine(
        bluetoothScanner.devices,
        bluetoothScanner.isScanning,
        hidConnectionManager.connectionState,
        hidConnectionManager.busyNotice,
        showLocationHint
    ) { devices, isScanning, connectionState, busyNotice, locationHint ->
        AddDeviceUiState(
            devices = devices,
            isScanning = isScanning,
            connectionState = connectionState,
            busyNotice = busyNotice,
            showLocationHint = locationHint
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = AddDeviceUiState(
            devices = bluetoothScanner.devices.value,
            isScanning = bluetoothScanner.isScanning.value,
            connectionState = hidConnectionManager.connectionState.value
        )
    )

    init {
        viewModelScope.launch(observerDispatcher) {
            hidConnectionManager.connectionState.collect { state ->
                when (state) {
                    is ConnectionState.Connected -> {
                        val matchesPending = state.device.address == pendingScreenConnectionAddress
                        if (isScreenVisible && (matchesPending || awaitingDiscoverableConnection)) {
                            pendingScreenConnectionAddress = null
                            awaitingDiscoverableConnection = false
                            _navigateHomeEvents.trySend(Unit)
                        }
                    }
                    is ConnectionState.Failed -> {
                        pendingScreenConnectionAddress = null
                    }
                    else -> Unit
                }
            }
        }
    }

    fun onScreenOpened() {
        isScreenVisible = true
        pendingScreenConnectionAddress = null
        awaitingDiscoverableConnection = false
        hidServiceController.onAddDeviceOpened()
        bluetoothScanner.loadPairedDevices()
    }

    fun onScreenClosed() {
        isScreenVisible = false
        pendingScreenConnectionAddress = null
        awaitingDiscoverableConnection = false
        bluetoothScanner.stopScan()
        hidServiceController.onAddDeviceClosed()
    }

    fun onScanClick(canScanWithLocation: Boolean) {
        if (bluetoothScanner.isScanning.value) {
            bluetoothScanner.stopScan()
            return
        }
        if (!canScanWithLocation) {
            showLocationHint.value = true
            return
        }
        showLocationHint.value = false
        bluetoothScanner.startScan()
    }

    fun onMakePhoneVisibleStarted() {
        awaitingDiscoverableConnection = true
    }

    fun onDeviceClick(device: BluetoothDeviceInfo) {
        bluetoothScanner.stopScan()
        val currentConnected = hidConnectionManager.connectionState.value as? ConnectionState.Connected
        if (currentConnected?.device?.address != device.address) {
            pendingScreenConnectionAddress = device.address
        }
        hidConnectionManager.connectToDevice(device.address)
    }

    fun onRetryClick() {
        val failedTarget = (hidConnectionManager.connectionState.value as? ConnectionState.Failed)?.targetDevice
        if (failedTarget != null) {
            pendingScreenConnectionAddress = failedTarget.address
        }
        hidConnectionManager.retry()
    }

    fun onBusyNoticeShown() {
        hidConnectionManager.clearBusyNotice()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
