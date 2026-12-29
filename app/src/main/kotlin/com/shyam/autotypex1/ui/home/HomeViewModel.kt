package com.shyam.autotypex1.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.BluetoothScanner
import com.shyam.autotypex1.bluetooth.BluetoothStateObserver
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.bluetooth.RecentDeviceEntry
import com.shyam.autotypex1.bluetooth.RecentDeviceRepository
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.core.typing.TypingState
import com.shyam.autotypex1.data.SelectedScriptRepository
import com.shyam.autotypex1.service.TypingSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Exposes [HomeUiState] derived from Bluetooth, recent devices, scripts, and typing state.
 */
class HomeViewModel(
    private val bluetoothStateObserver: BluetoothStateObserver,
    private val hidConnectionManager: HidConnectionManager,
    private val bluetoothScanner: BluetoothScanner,
    private val recentDeviceRepository: RecentDeviceRepository,
    scriptRepository: ScriptRepository,
    selectedScriptRepository: SelectedScriptRepository,
    private val typingSessionController: TypingSessionController,
    scopeOverride: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = scopeOverride ?: viewModelScope
    private val pendingDeleteDevice = MutableStateFlow<RecentDeviceUiItem?>(null)
    private val pendingSwitchDevice = MutableStateFlow<RecentDeviceUiItem?>(null)

    private val scriptsOrLoading: Flow<List<Script>?> = scriptRepository.observeScripts()
        .map<List<Script>, List<Script>?> { it }
        .onStart { emit(null) }

    val uiState: StateFlow<HomeUiState> = combine(
        bluetoothStateObserver.isBluetoothEnabled,
        hidConnectionManager.connectionState,
        hidConnectionManager.busyNotice,
        bluetoothScanner.devices,
        recentDeviceRepository.recentDevices,
        scriptsOrLoading,
        selectedScriptRepository.selectedScriptId,
        pendingDeleteDevice,
        pendingSwitchDevice
    ) { values ->
        val btEnabled = values[0] as Boolean
        val connectionState = values[1] as ConnectionState
        val busyNotice = values[2] as String?
        @Suppress("UNCHECKED_CAST")
        val scannedDevices = values[3] as List<BluetoothDeviceInfo>
        @Suppress("UNCHECKED_CAST")
        val recentEntries = values[4] as List<RecentDeviceEntry>
        @Suppress("UNCHECKED_CAST")
        val scripts = values[5] as List<Script>?
        val selectedScriptId = values[6] as Long?
        val deleteDialogDevice = values[7] as RecentDeviceUiItem?
        val switchDialogDevice = values[8] as RecentDeviceUiItem?

        val pairedByAddress = scannedDevices.filter { it.isPaired }.associateBy { it.address }
        val connectedAddress = (connectionState as? ConnectionState.Connected)?.device?.address
        val connectingAddress = when (connectionState) {
            is ConnectionState.Connecting -> connectionState.device.address
            is ConnectionState.Pairing -> connectionState.device.address
            else -> null
        }

        val mappedRecent = recentEntries.map { entry ->
            val paired = pairedByAddress[entry.address]
            val status = when {
                !btEnabled -> RecentDeviceStatus.BLUETOOTH_OFF
                entry.address == connectedAddress -> RecentDeviceStatus.CONNECTED
                entry.address == connectingAddress -> RecentDeviceStatus.CONNECTING
                else -> RecentDeviceStatus.TAP_TO_CONNECT
            }
            RecentDeviceUiItem(
                name = paired?.name ?: entry.name,
                address = entry.address,
                status = status,
                deviceType = paired?.deviceType ?: entry.deviceType
            )
        }

        // Connected device first, then the rest by most recent connection.
        val orderedRecent = if (connectedAddress != null) {
            val connected = mappedRecent.filter { it.address == connectedAddress }
            val others = mappedRecent.filterNot { it.address == connectedAddress }
            connected + others
        } else {
            mappedRecent
        }

        val reconnectTarget = mappedRecent.firstOrNull()?.let {
            ReconnectTarget(name = it.name, address = it.address)
        }

        val isScriptsLoading = scripts == null
        val selectedScriptTitle = if (scripts != null && selectedScriptId != null) {
            scripts.firstOrNull { it.id == selectedScriptId }?.title
        } else {
            null
        }

        HomeUiState(
            isBluetoothEnabled = btEnabled,
            connectionState = connectionState,
            recentDevices = orderedRecent,
            reconnectTarget = reconnectTarget,
            pendingDeleteDevice = deleteDialogDevice,
            pendingSwitchDevice = switchDialogDevice,
            isScriptsLoading = isScriptsLoading,
            selectedScriptTitle = selectedScriptTitle,
            busyNotice = busyNotice
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = HomeUiState(
            isBluetoothEnabled = bluetoothStateObserver.isBluetoothEnabled.value,
            connectionState = hidConnectionManager.connectionState.value,
            isScriptsLoading = true
        )
    )

    fun onResume() {
        bluetoothStateObserver.refresh()
        bluetoothScanner.loadPairedDevices()
        hidConnectionManager.onBluetoothStateChanged(bluetoothStateObserver.isBluetoothEnabled.value)
    }

    fun onRecentDeviceClick(device: RecentDeviceUiItem) {
        if (!uiState.value.isBluetoothEnabled || device.status == RecentDeviceStatus.BLUETOOTH_OFF) {
            return
        }
        val currentConn = hidConnectionManager.connectionState.value
        val isDifferentDevice = (currentConn as? ConnectionState.Connected)?.device?.address != device.address
        val typingState = typingSessionController.typingState.value
        val isTypingActive = typingState is TypingState.Starting ||
            typingState is TypingState.Typing ||
            typingState is TypingState.Paused

        if (isTypingActive && isDifferentDevice) {
            pendingSwitchDevice.value = device
            return
        }
        hidConnectionManager.connectToDevice(device.address)
    }

    fun onConfirmSwitchDevice() {
        val target = pendingSwitchDevice.value ?: return
        pendingSwitchDevice.value = null
        typingSessionController.stop()
        hidConnectionManager.connectToDevice(target.address)
    }

    fun onDismissSwitchDevice() {
        pendingSwitchDevice.value = null
    }

    fun onReconnectClick() {
        val target = uiState.value.reconnectTarget ?: return
        if (!uiState.value.isBluetoothEnabled) return
        hidConnectionManager.connectToDevice(target.address)
    }

    fun onRequestDeleteRecentDevice(device: RecentDeviceUiItem) {
        pendingDeleteDevice.value = device
    }

    fun onConfirmDeleteRecentDevice() {
        val target = pendingDeleteDevice.value ?: return
        pendingDeleteDevice.value = null
        val connectedAddress = (hidConnectionManager.connectionState.value as? ConnectionState.Connected)?.device?.address
        if (connectedAddress == target.address) {
            val typingState = typingSessionController.typingState.value
            if (typingState is TypingState.Starting ||
                typingState is TypingState.Typing ||
                typingState is TypingState.Paused
            ) {
                typingSessionController.stop()
            }
            hidConnectionManager.disconnect()
        }
        recentDeviceRepository.remove(target.address)
    }

    fun onDismissDeleteRecentDevice() {
        pendingDeleteDevice.value = null
    }

    fun onDisconnectClick() {
        val typingState = typingSessionController.typingState.value
        if (typingState is TypingState.Starting ||
            typingState is TypingState.Typing ||
            typingState is TypingState.Paused
        ) {
            typingSessionController.stop()
        }
        hidConnectionManager.disconnect()
    }

    fun onRetryClick() {
        hidConnectionManager.retry()
    }

    fun onBusyNoticeShown() {
        hidConnectionManager.clearBusyNotice()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
