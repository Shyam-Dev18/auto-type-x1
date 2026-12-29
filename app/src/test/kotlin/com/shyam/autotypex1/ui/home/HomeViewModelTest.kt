package com.shyam.autotypex1.ui.home

import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.BluetoothScanner
import com.shyam.autotypex1.bluetooth.BluetoothStateObserver
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.DeviceType
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.bluetooth.RecentDeviceEntry
import com.shyam.autotypex1.bluetooth.RecentDeviceRepository
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.core.typing.TypingState
import com.shyam.autotypex1.data.SelectedScriptRepository
import com.shyam.autotypex1.service.TypingSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {

    @Test
    fun `initial state reflects bluetooth observer and connection manager`() {
        val observer = FakeBluetoothStateObserver(initialEnabled = false)
        val connectionManager = FakeHidConnectionManager(ConnectionState.BluetoothOff)
        val scanner = FakeBluetoothScanner()
        val recentRepo = FakeRecentDeviceRepository()
        val scriptRepo = FakeScriptRepository()
        val selectedRepo = FakeSelectedScriptRepository()
        val typingController = FakeTypingSessionController()
        val viewModel = HomeViewModel(
            observer, connectionManager, scanner, recentRepo, scriptRepo, selectedRepo, typingController
        )

        assertFalse(viewModel.uiState.value.isBluetoothEnabled)
        assertEquals(ConnectionState.BluetoothOff, viewModel.uiState.value.connectionState)
        assertTrue(viewModel.uiState.value.isScriptsLoading)
    }

    @Test
    fun `device ordering puts connected first and selects newest paired as reconnect target`() {
        val observer = FakeBluetoothStateObserver(initialEnabled = true)
        val devA = BluetoothDeviceInfo("Laptop A", "AA:AA:AA:AA:AA:AA", true)
        val devB = BluetoothDeviceInfo("Desktop B", "BB:BB:BB:BB:BB:BB", true)
        val connectionManager = FakeHidConnectionManager(ConnectionState.Connected(devA))
        val scanner = FakeBluetoothScanner(listOf(devA, devB))
        val recentRepo = FakeRecentDeviceRepository(
            listOf(
                RecentDeviceEntry("BB:BB:BB:BB:BB:BB", "Desktop B", DeviceType.DESKTOP, 200L), // newest
                RecentDeviceEntry("AA:AA:AA:AA:AA:AA", "Laptop A", DeviceType.LAPTOP, 100L)  // older, but connected
            )
        )
        val scriptRepo = FakeScriptRepository()
        val selectedRepo = FakeSelectedScriptRepository()
        val typingController = FakeTypingSessionController()
        val testScope = CoroutineScope(Dispatchers.Unconfined)
        val viewModel = HomeViewModel(
            observer, connectionManager, scanner, recentRepo, scriptRepo, selectedRepo, typingController, testScope
        )
        val job = testScope.launch { viewModel.uiState.collect() }

        // Connected device A is ordered first, even though B is newer.
        assertEquals(listOf("AA:AA:AA:AA:AA:AA", "BB:BB:BB:BB:BB:BB"), viewModel.uiState.value.recentDevices.map { it.address })
        // Reconnect target is newest paired entry (B).
        assertEquals("BB:BB:BB:BB:BB:BB", viewModel.uiState.value.reconnectTarget?.address)

        // When disconnected, Reconnect targets newest paired entry (B).
        connectionManager.connectionState.value = ConnectionState.Ready
        viewModel.onReconnectClick()
        assertEquals("BB:BB:BB:BB:BB:BB", connectionManager.lastConnectedAddress)

        // Deleting a device removes it from repository.
        val itemA = viewModel.uiState.value.recentDevices.first { it.address == "AA:AA:AA:AA:AA:AA" }
        viewModel.onRequestDeleteRecentDevice(itemA)
        viewModel.onConfirmDeleteRecentDevice()
        assertEquals(listOf("AA:AA:AA:AA:AA:AA"), recentRepo.removedAddresses)
        assertNull(viewModel.uiState.value.pendingDeleteDevice)

        job.cancel()
    }

    @Test
    fun `adapter off with empty bonded list keeps all saved devices`() {
        val observer = FakeBluetoothStateObserver(initialEnabled = false)
        val connectionManager = FakeHidConnectionManager(ConnectionState.BluetoothOff)
        val scanner = FakeBluetoothScanner(emptyList())
        val recentRepo = FakeRecentDeviceRepository(
            listOf(
                RecentDeviceEntry("BB:BB:BB:BB:BB:BB", "Desktop B", DeviceType.DESKTOP, 200L),
                RecentDeviceEntry("AA:AA:AA:AA:AA:AA", "Laptop A", DeviceType.LAPTOP, 100L)
            )
        )
        val scriptRepo = FakeScriptRepository()
        val selectedRepo = FakeSelectedScriptRepository()
        val typingController = FakeTypingSessionController()
        val testScope = CoroutineScope(Dispatchers.Unconfined)
        val viewModel = HomeViewModel(
            observer, connectionManager, scanner, recentRepo, scriptRepo, selectedRepo, typingController, testScope
        )
        val job = testScope.launch { viewModel.uiState.collect() }

        val items = viewModel.uiState.value.recentDevices
        assertEquals(2, items.size)
        assertEquals("Desktop B", items[0].name)
        assertEquals(DeviceType.DESKTOP, items[0].deviceType)
        assertEquals(RecentDeviceStatus.BLUETOOTH_OFF, items[0].status)
        assertEquals("Laptop A", items[1].name)
        assertEquals(DeviceType.LAPTOP, items[1].deviceType)
        assertEquals(RecentDeviceStatus.BLUETOOTH_OFF, items[1].status)

        // Tapping while Bluetooth is off does not attempt connection.
        viewModel.onRecentDeviceClick(items[0])
        assertNull(connectionManager.lastConnectedAddress)

        job.cancel()
    }

    private class FakeBluetoothStateObserver(
        initialEnabled: Boolean
    ) : BluetoothStateObserver {
        private val _isBluetoothEnabled = MutableStateFlow(initialEnabled)
        override val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled
        var refreshCalls = 0
            private set

        override fun refresh() {
            refreshCalls++
        }
    }

    private class FakeBluetoothScanner(
        initialDevices: List<BluetoothDeviceInfo> = emptyList()
    ) : BluetoothScanner {
        override val devices = MutableStateFlow(initialDevices)
        override val isScanning = MutableStateFlow(false)
        var loadPairedCalls = 0

        override fun loadPairedDevices() {
            loadPairedCalls++
        }

        override fun startScan(): Boolean = true
        override fun stopScan() = Unit
    }

    private class FakeRecentDeviceRepository(
        initial: List<RecentDeviceEntry> = emptyList()
    ) : RecentDeviceRepository {
        override val recentDevices = MutableStateFlow(initial)
        val removedAddresses = mutableListOf<String>()

        override fun recordConnected(device: BluetoothDeviceInfo, timestampMillis: Long) = Unit
        override fun remove(address: String) {
            removedAddresses.add(address)
            recentDevices.value = recentDevices.value.filterNot { it.address == address }
        }
        override fun pruneUnpaired(pairedAddresses: Set<String>) = Unit
    }

    private class FakeScriptRepository : ScriptRepository {
        private val scripts = MutableStateFlow<List<Script>>(emptyList())
        override fun observeScripts(): Flow<List<Script>> = scripts
        override fun observeScript(id: Long): Flow<Script?> = scripts.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun getScript(id: Long): Script? = scripts.value.firstOrNull { it.id == id }
        override suspend fun saveScript(script: Script): Long = 1L
        override suspend fun deleteScript(id: Long) = Unit
    }

    private class FakeSelectedScriptRepository : SelectedScriptRepository {
        override val selectedScriptId = MutableStateFlow<Long?>(null)
        override fun select(scriptId: Long?) {
            selectedScriptId.value = scriptId
        }
        override fun clear() {
            selectedScriptId.value = null
        }
    }

    private class FakeTypingSessionController : TypingSessionController {
        override val typingState = MutableStateFlow<TypingState>(TypingState.Idle)
        override val sessionDeviceAddress = MutableStateFlow<String?>(null)
        override fun start(scriptText: String) = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun restart() = Unit
        override fun stop() = Unit
        override fun reset() = Unit
    }

    private class FakeHidConnectionManager(
        initialState: ConnectionState
    ) : HidConnectionManager {
        override val connectionState = MutableStateFlow(initialState)
        override val busyNotice = MutableStateFlow<String?>(null)
        val bluetoothStateChanges = mutableListOf<Boolean>()
        var disconnectCalls = 0
            private set
        var lastConnectedAddress: String? = null

        override suspend fun ensureRegistered(userInitiated: Boolean): Boolean = true
        override fun connectToDevice(address: String) {
            lastConnectedAddress = address
        }
        override fun retry() = Unit
        override fun disconnect() {
            disconnectCalls++
        }
        override fun teardown() = Unit
        override fun onTaskRemovedNotConnected() = Unit
        override fun onBluetoothStateChanged(enabled: Boolean) {
            bluetoothStateChanges.add(enabled)
        }
        override fun onPermissionsRevoked() = Unit
        override fun onDeviceUnpaired(address: String) = Unit
        override fun clearBusyNotice() = Unit
        override suspend fun sendHidReport(report: ByteArray): Boolean = true
        override fun isCapsLockOn(): Boolean = false
    }
}
