package com.shyam.autotypex1.ui.adddevice

import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.BluetoothScanner
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.service.HidServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddDeviceViewModelTest {

    @Test
    fun `opening and closing screen manages service and scanner`() {
        val scanner = FakeBluetoothScanner()
        val manager = FakeHidConnectionManager()
        val controller = FakeHidServiceController()
        val viewModel = AddDeviceViewModel(scanner, manager, controller, Dispatchers.Unconfined)

        viewModel.onScreenOpened()
        assertTrue(controller.opened)
        assertEquals(1, scanner.loadPairedCalls)

        viewModel.onScreenClosed()
        assertFalse(controller.opened)
        assertEquals(1, scanner.stopScanCalls)
    }

    @Test
    fun `opening screen while already connected does not emit navigate home`() {
        val device = BluetoothDeviceInfo("fedora", "34:6F:24:E7:C4:E2", true)
        val scanner = FakeBluetoothScanner()
        val manager = FakeHidConnectionManager(ConnectionState.Connected(device))
        val controller = FakeHidServiceController()
        val viewModel = AddDeviceViewModel(scanner, manager, controller, Dispatchers.Unconfined)

        var navigated = false
        val job = CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.navigateHomeEvents.first()
            navigated = true
        }

        viewModel.onScreenOpened()
        assertFalse(navigated)
        job.cancel()
    }

    @Test
    fun `tapping device stops scan and emits navigate home when connected`() {
        val scanner = FakeBluetoothScanner()
        val manager = FakeHidConnectionManager()
        val controller = FakeHidServiceController()
        val viewModel = AddDeviceViewModel(scanner, manager, controller, Dispatchers.Unconfined)
        val device = BluetoothDeviceInfo("fedora", "34:6F:24:E7:C4:E2", true)

        var navigated = false
        val job = CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.navigateHomeEvents.first()
            navigated = true
        }

        viewModel.onScreenOpened()
        viewModel.onDeviceClick(device)
        assertEquals(1, scanner.stopScanCalls)
        assertEquals("34:6F:24:E7:C4:E2", manager.lastConnectedAddress)
        assertFalse(navigated)

        manager.connectionState.value = ConnectionState.Connected(device)
        assertTrue(navigated)
        job.cancel()
    }

    private class FakeBluetoothScanner : BluetoothScanner {
        override val devices = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
        override val isScanning = MutableStateFlow(false)
        var loadPairedCalls = 0
        var stopScanCalls = 0

        override fun loadPairedDevices() {
            loadPairedCalls++
        }

        override fun startScan(): Boolean {
            isScanning.value = true
            return true
        }

        override fun stopScan() {
            stopScanCalls++
            isScanning.value = false
        }
    }

    private class FakeHidConnectionManager(
        initialState: ConnectionState = ConnectionState.Ready
    ) : HidConnectionManager {
        override val connectionState = MutableStateFlow(initialState)
        override val busyNotice = MutableStateFlow<String?>(null)
        var lastConnectedAddress: String? = null

        override suspend fun ensureRegistered(userInitiated: Boolean): Boolean = true
        override fun connectToDevice(address: String) {
            lastConnectedAddress = address
        }
        override fun retry() = Unit
        override fun disconnect() = Unit
        override fun teardown() = Unit
        override fun onTaskRemovedNotConnected() = Unit
        override fun onBluetoothStateChanged(enabled: Boolean) = Unit
        override fun onPermissionsRevoked() = Unit
        override fun onDeviceUnpaired(address: String) = Unit
        override fun clearBusyNotice() = Unit
        override suspend fun sendHidReport(report: ByteArray): Boolean = true
        override fun isCapsLockOn(): Boolean = false
    }

    private class FakeHidServiceController : HidServiceController {
        override var isAppInForeground: Boolean = true
        override var isAddDeviceOpen: Boolean = false
        var opened = false

        override fun onAppForegrounded() = Unit
        override fun onAppBackgrounded() = Unit

        override fun onAddDeviceOpened() {
            opened = true
            isAddDeviceOpen = true
        }

        override fun onAddDeviceClosed() {
            opened = false
            isAddDeviceOpen = false
        }

        override fun onTaskRemovedNotConnected() {
            opened = false
            isAddDeviceOpen = false
        }
    }
}
