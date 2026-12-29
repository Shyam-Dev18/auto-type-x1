package com.shyam.autotypex1.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.shyam.autotypex1.core.keyboard.HidKeyboardDescriptor
import com.shyam.autotypex1.core.validation.InputValidation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/**
 * Android [BluetoothHidDevice] implementation of [HidConnectionManager].
 */
class AndroidHidConnectionManager(
    private val context: Context,
    private val onEnsureForegroundService: () -> Unit = {},
    private val onExternalUnpair: (String) -> Unit = {}
) : HidConnectionManager {

    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callbackExecutor = Executors.newSingleThreadExecutor()
    private val registrationMutex = Mutex()
    private val sendReportMutex = Mutex()

    private val _connectionState = MutableStateFlow(initialState())
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _busyNotice = MutableStateFlow<String?>(null)
    override val busyNotice: StateFlow<String?> = _busyNotice.asStateFlow()

    private var hidDevice: BluetoothHidDevice? = null
    private var isLiveRegistered = false
    private var connectedDevice: BluetoothDevice? = null
    private var ledState: Byte = 0

    private var proxyDeferred: CompletableDeferred<BluetoothHidDevice?>? = null
    private var registerDeferred: CompletableDeferred<Boolean>? = null
    private var disconnectDeferred: CompletableDeferred<Boolean>? = null

    // Monotonic token to ignore stale timeouts or late callbacks from superseded attempts.
    private var activeAttemptId = 0L
    private var timeoutJob: Job? = null
    private var pendingPairAddress: String? = null
    private var lastTargetAddress: String? = null
    private val pairedFailureCounts = mutableMapOf<String, Int>()
    private var isBondReceiverRegistered = false

    private val bondReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
            val device = IntentCompat.getParcelableExtra(
                intent,
                BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice::class.java
            ) ?: return
            val prevState = intent.getIntExtra(
                BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE,
                BluetoothDevice.BOND_NONE
            )
            val newState = intent.getIntExtra(
                BluetoothDevice.EXTRA_BOND_STATE,
                BluetoothDevice.BOND_NONE
            )

            if (prevState == BluetoothDevice.BOND_BONDED &&
                newState == BluetoothDevice.BOND_NONE &&
                adapter?.state == BluetoothAdapter.STATE_ON
            ) {
                onExternalUnpair(device.address)
                onDeviceUnpaired(device.address)
                return
            }

            if (device.address != pendingPairAddress) return
            if (_connectionState.value !is ConnectionState.Pairing) return

            if (prevState == BluetoothDevice.BOND_BONDING && newState == BluetoothDevice.BOND_BONDED) {
                cancelTimeout()
                pendingPairAddress = null
                startConnect(device, activeAttemptId)
            } else if (prevState == BluetoothDevice.BOND_BONDING && newState == BluetoothDevice.BOND_NONE) {
                cancelTimeout()
                pendingPairAddress = null
                _connectionState.value = ConnectionState.Failed(
                    reason = MSG_PAIR_FAILED,
                    targetDevice = device.toInfo(isPaired = false)
                )
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            Log.d(TAG, "onServiceConnected profile=$profile state=${_connectionState.value}")
            if (profile != BluetoothProfile.HID_DEVICE) return
            val hid = proxy as? BluetoothHidDevice
            hidDevice = hid
            proxyDeferred?.complete(hid)
        }

        override fun onServiceDisconnected(profile: Int) {
            Log.d(TAG, "onServiceDisconnected profile=$profile state=${_connectionState.value}")
            if (profile != BluetoothProfile.HID_DEVICE) return
            clearProxyAndRegistrationState()
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.d(
                TAG,
                "onAppStatusChanged plugged=${pluggedDevice?.address} registered=$registered state=${_connectionState.value}"
            )
            scope.launch {
                isLiveRegistered = registered
                if (registered) {
                    registerDeferred?.complete(true)
                    if (_connectionState.value is ConnectionState.Preparing ||
                        _connectionState.value is ConnectionState.Failed
                    ) {
                        _connectionState.value = ConnectionState.Ready
                    }
                } else {
                    registerDeferred?.complete(false)
                    clearRegistrationOnlyState()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.d(
                TAG,
                "onConnectionStateChanged device=${device.address} state=$state current=${_connectionState.value}"
            )
            scope.launch {
                val info = device.toInfo(isPaired = true)
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        cancelTimeout()
                        onEnsureForegroundService()
                        connectedDevice = device
                        pairedFailureCounts.remove(device.address)
                        scope.launch {
                            sendHidReport(HidKeyboardDescriptor.RELEASE_REPORT)
                        }
                        _connectionState.value = ConnectionState.Connected(info)
                    }
                    BluetoothProfile.STATE_CONNECTING -> {
                        onEnsureForegroundService()
                        if (_connectionState.value is ConnectionState.Ready) {
                            _connectionState.value = ConnectionState.Connecting(info)
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        val current = _connectionState.value
                        connectedDevice = null
                        disconnectDeferred?.complete(true)
                        when (current) {
                            is ConnectionState.Connecting -> {
                                if (current.device.address == device.address) {
                                    cancelTimeout()
                                    failConnectForPairedDevice(info)
                                }
                            }
                            is ConnectionState.Connected,
                            is ConnectionState.Disconnecting -> {
                                _connectionState.value = if (hidDevice != null && isLiveRegistered) {
                                    ConnectionState.Ready
                                } else {
                                    initialState()
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            val hid = hidDevice ?: return
            val payload = if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT) {
                byteArrayOf(ledState)
            } else {
                HidKeyboardDescriptor.RELEASE_REPORT
            }
            try {
                hid.replyReport(device, type, id, payload)
            } catch (_: SecurityException) {
                onPermissionsRevoked()
            }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) {
            if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT && data != null && data.isNotEmpty()) {
                ledState = data[0]
            }
        }

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray?) {
            if (data != null && data.isNotEmpty()) {
                ledState = data[0]
            }
        }

        override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) = Unit

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            scope.launch {
                connectedDevice = null
                cancelTimeout()
                _connectionState.value = if (hidDevice != null && isLiveRegistered) {
                    ConnectionState.Ready
                } else {
                    initialState()
                }
            }
        }
    }

    init {
        registerBondReceiver()
    }

    override suspend fun ensureRegistered(userInitiated: Boolean): Boolean = registrationMutex.withLock {
        val currentAdapter = adapter
        if (currentAdapter == null || !currentAdapter.isEnabled) {
            _connectionState.value = ConnectionState.BluetoothOff
            return false
        }

        if (hidDevice != null && isLiveRegistered) {
            if (_connectionState.value is ConnectionState.Failed ||
                _connectionState.value is ConnectionState.Preparing ||
                _connectionState.value is ConnectionState.BluetoothOff
            ) {
                _connectionState.value = if (connectedDevice != null) {
                    ConnectionState.Connected(connectedDevice!!.toInfo(isPaired = true))
                } else {
                    ConnectionState.Ready
                }
            }
            return true
        }

        val currentState = _connectionState.value
        if (currentState is ConnectionState.Failed &&
            (currentState.isHidUnsupported || !userInitiated)
        ) {
            return false
        }

        val firstSuccess = attemptRegistration(currentAdapter)
        if (firstSuccess) {
            _connectionState.value = ConnectionState.Ready
            return true
        }

        if (_connectionState.value !is ConnectionState.Failed) {
            failHidInitialization()
        }
        return false
    }

    @SuppressLint("MissingPermission")
    private suspend fun attemptRegistration(currentAdapter: BluetoothAdapter): Boolean {
        if (_connectionState.value !is ConnectionState.Connected) {
            _connectionState.value = ConnectionState.Preparing
        }

        val hid = hidDevice ?: run {
            val deferred = CompletableDeferred<BluetoothHidDevice?>()
            proxyDeferred = deferred
            val requested = try {
                currentAdapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
            } catch (_: SecurityException) {
                proxyDeferred = null
                onPermissionsRevoked()
                return false
            }
            Log.d(TAG, "getProfileProxy(HID_DEVICE) accepted=$requested")
            if (!requested) {
                proxyDeferred = null
                Log.w(TAG, "HID_DEVICE profile proxy request was rejected")
                _connectionState.value = ConnectionState.Failed(
                    reason = MSG_DEVICE_NOT_SUPPORTED,
                    isHidUnsupported = true
                )
                return false
            }
            val result = withTimeoutOrNull(PROXY_TIMEOUT_MS) { deferred.await() }
            proxyDeferred = null
            if (result == null) {
                Log.w(TAG, "Timed out waiting for the HID_DEVICE profile proxy")
                failHidInitialization()
                return false
            }
            result
        }

        if (isLiveRegistered) return true

        val regDeferred = CompletableDeferred<Boolean>()
        registerDeferred = regDeferred
        val sdp = BluetoothHidDeviceAppSdpSettings(
            APP_NAME,
            APP_DESCRIPTION,
            APP_PROVIDER,
            BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            HidKeyboardDescriptor.DESCRIPTOR
        )
        val started = try {
            hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        } catch (_: SecurityException) {
            registerDeferred = null
            onPermissionsRevoked()
            return false
        }
        Log.d(TAG, "registerApp returned=$started")
        if (!started) {
            registerDeferred = null
            failHidInitialization()
            return false
        }

        val registered = withTimeoutOrNull(REGISTER_TIMEOUT_MS) { regDeferred.await() } ?: false
        registerDeferred = null
        if (!registered || !isLiveRegistered) {
            Log.w(TAG, "HID_DEVICE registration did not complete successfully")
            if (_connectionState.value !is ConnectionState.Failed) {
                failHidInitialization()
            }
            return false
        }
        return true
    }

    @SuppressLint("MissingPermission")
    override fun connectToDevice(address: String) {
        val current = _connectionState.value
        val busyMessage = when (current) {
            ConnectionState.Preparing -> MSG_BUSY_PREPARING
            is ConnectionState.Pairing -> "Already pairing with ${current.device.name}"
            is ConnectionState.Connecting -> "Already connecting to ${current.device.name}"
            ConnectionState.Disconnecting -> MSG_BUSY_DISCONNECTING
            else -> null
        }
        if (busyMessage != null) {
            _busyNotice.value = busyMessage
            return
        }

        scope.launch {
            onEnsureForegroundService()
            val currentAdapter = adapter
            if (currentAdapter == null || !currentAdapter.isEnabled) {
                _connectionState.value = ConnectionState.BluetoothOff
                return@launch
            }

            if (!ensureRegistered(userInitiated = true)) {
                return@launch
            }

            val activeConnected = connectedDevice
            if (activeConnected != null && activeConnected.address != address) {
                disconnectAndWait()
            } else if (activeConnected != null && activeConnected.address == address) {
                _busyNotice.value = "Already connected to ${activeConnected.toInfo(true).name}"
                return@launch
            }

            lastTargetAddress = address
            val device = try {
                currentAdapter.getRemoteDevice(address)
            } catch (_: IllegalArgumentException) {
                _connectionState.value = ConnectionState.Failed(MSG_CONNECT_FAILED)
                return@launch
            }

            try {
                if (currentAdapter.isDiscovering) {
                    currentAdapter.cancelDiscovery()
                }
            } catch (_: SecurityException) {
                onPermissionsRevoked()
                return@launch
            }

            val attemptId = nextAttemptId()
            val bondState = try {
                device.bondState
            } catch (_: SecurityException) {
                onPermissionsRevoked()
                return@launch
            }

            if (bondState == BluetoothDevice.BOND_BONDED) {
                startConnect(device, attemptId)
            } else {
                val info = device.toInfo(isPaired = false)
                pendingPairAddress = device.address
                _connectionState.value = ConnectionState.Pairing(info)
                startTimeout(attemptId, PAIR_TIMEOUT_MS) {
                    pendingPairAddress = null
                    _connectionState.value = ConnectionState.Failed(
                        reason = MSG_PAIR_FAILED,
                        targetDevice = info
                    )
                }
                val started = try {
                    device.createBond()
                } catch (_: SecurityException) {
                    cancelTimeout()
                    pendingPairAddress = null
                    onPermissionsRevoked()
                    return@launch
                }
                if (!started) {
                    cancelTimeout()
                    pendingPairAddress = null
                    _connectionState.value = ConnectionState.Failed(
                        reason = MSG_PAIR_FAILED,
                        targetDevice = info
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun disconnectAndWait() {
        val hid = hidDevice ?: return
        val device = connectedDevice ?: return
        releaseAllKeys(hid, device)
        val deferred = CompletableDeferred<Boolean>()
        disconnectDeferred = deferred
        _connectionState.value = ConnectionState.Disconnecting
        val started = try {
            hid.disconnect(device)
        } catch (_: SecurityException) {
            disconnectDeferred = null
            onPermissionsRevoked()
            return
        }
        if (started) {
            withTimeoutOrNull(DISCONNECT_TIMEOUT_MS) { deferred.await() }
        }
        disconnectDeferred = null
        connectedDevice = null
        _connectionState.value = if (hidDevice != null && isLiveRegistered) {
            ConnectionState.Ready
        } else {
            initialState()
        }
    }

    override fun retry() {
        val current = _connectionState.value
        if ((current as? ConnectionState.Failed)?.isHidUnsupported == true) return
        val target = (current as? ConnectionState.Failed)?.targetDevice
        if (hidDevice == null || !isLiveRegistered) {
            scope.launch {
                if (ensureRegistered(userInitiated = true) && target != null) {
                    connectToDevice(target.address)
                }
            }
        } else if (target != null) {
            connectToDevice(target.address)
        } else if (lastTargetAddress != null) {
            connectToDevice(lastTargetAddress!!)
        } else {
            _connectionState.value = ConnectionState.Ready
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        val hid = hidDevice ?: return
        val device = connectedDevice ?: return
        releaseAllKeys(hid, device)
        _connectionState.value = ConnectionState.Disconnecting
        try {
            if (!hid.disconnect(device)) {
                connectedDevice = null
                _connectionState.value = if (isLiveRegistered) ConnectionState.Ready else initialState()
            }
        } catch (_: SecurityException) {
            onPermissionsRevoked()
        }
    }

    override fun onTaskRemovedNotConnected() {
        teardown()
        _connectionState.value = initialState()
    }

    @SuppressLint("MissingPermission")
    override fun teardown() {
        nextAttemptId()
        cancelTimeout()
        pendingPairAddress = null
        proxyDeferred?.cancel()
        proxyDeferred = null
        registerDeferred?.cancel()
        registerDeferred = null

        val hid = hidDevice
        val device = connectedDevice
        if (hid != null && device != null) {
            releaseAllKeys(hid, device)
            try {
                hid.disconnect(device)
            } catch (_: SecurityException) {
                // Best-effort cleanup during teardown.
            }
        }
        connectedDevice = null

        if (hid != null && isLiveRegistered) {
            try {
                hid.unregisterApp()
            } catch (_: SecurityException) {
                // Best-effort cleanup during teardown.
            }
        }
        isLiveRegistered = false

        if (hid != null) {
            safeCloseProxy(hid)
        }
        hidDevice = null
    }

    override fun onBluetoothStateChanged(enabled: Boolean) {
        if (!enabled) {
            teardown()
            _connectionState.value = ConnectionState.BluetoothOff
        } else if (_connectionState.value is ConnectionState.BluetoothOff) {
            scope.launch {
                ensureRegistered(userInitiated = false)
            }
        }
    }

    override fun onPermissionsRevoked() {
        teardown()
        _connectionState.value = ConnectionState.Failed(MSG_PERMISSION_REVOKED)
    }

    @SuppressLint("MissingPermission")
    override fun onDeviceUnpaired(address: String) {
        pairedFailureCounts.remove(address)
        val current = _connectionState.value
        val activeConnected = connectedDevice
        if (activeConnected?.address == address) {
            val hid = hidDevice
            if (hid != null) {
                releaseAllKeys(hid, activeConnected)
                try {
                    hid.disconnect(activeConnected)
                } catch (_: SecurityException) {
                    // Best-effort disconnect on unpair.
                }
            }
            connectedDevice = null
            cancelTimeout()
            _connectionState.value = if (hidDevice != null && isLiveRegistered) {
                ConnectionState.Ready
            } else {
                initialState()
            }
            return
        }

        val inProgressAddress = when (current) {
            is ConnectionState.Pairing -> current.device.address
            is ConnectionState.Connecting -> current.device.address
            else -> null
        }
        if (inProgressAddress == address) {
            cancelTimeout()
            pendingPairAddress = null
            _connectionState.value = if (hidDevice != null && isLiveRegistered) {
                ConnectionState.Ready
            } else {
                initialState()
            }
        }
    }

    override fun clearBusyNotice() {
        _busyNotice.value = null
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendHidReport(report: ByteArray): Boolean = sendReportMutex.withLock {
        val hid = hidDevice ?: return@withLock false
        val device = connectedDevice ?: return@withLock false
        return@withLock try {
            hid.sendReport(device, 0, report)
        } catch (_: SecurityException) {
            onPermissionsRevoked()
            false
        }
    }

    override fun isCapsLockOn(): Boolean {
        return HidKeyboardDescriptor.isCapsLockOn(ledState)
    }

    @SuppressLint("MissingPermission")
    private fun startConnect(device: BluetoothDevice, attemptId: Long) {
        val hid = hidDevice
        if (hid == null || !isLiveRegistered) {
            _connectionState.value = ConnectionState.Failed(MSG_SETUP_FAILED)
            return
        }
        val info = device.toInfo(isPaired = true)
        _connectionState.value = ConnectionState.Connecting(info)
        startTimeout(attemptId, CONNECT_TIMEOUT_MS) {
            failConnectForPairedDevice(info)
        }
        val started = try {
            hid.connect(device)
        } catch (_: SecurityException) {
            cancelTimeout()
            onPermissionsRevoked()
            return
        }
        if (!started) {
            cancelTimeout()
            failConnectForPairedDevice(info)
        }
    }

    private fun failConnectForPairedDevice(info: BluetoothDeviceInfo) {
        val failures = (pairedFailureCounts[info.address] ?: 0) + 1
        pairedFailureCounts[info.address] = failures
        val repeated = failures >= REPEATED_FAILURE_THRESHOLD
        _connectionState.value = ConnectionState.Failed(
            reason = if (repeated) MSG_REPEATED_PAIRED_FAILURE else MSG_CONNECT_FAILED,
            isPairedDeviceFailure = repeated,
            targetDevice = info
        )
    }

    private fun clearProxyAndRegistrationState() {
        val hadProfile = hidDevice != null || isLiveRegistered
        hidDevice = null
        clearRegistrationOnlyState()
        if (!hadProfile) return
        _connectionState.value = if (adapter?.isEnabled == true) {
            initializationFailure()
        } else {
            ConnectionState.BluetoothOff
        }
    }

    private fun failHidInitialization() {
        _connectionState.value = initializationFailure()
    }

    private fun initializationFailure() = ConnectionState.Failed(
        reason = MSG_HID_INITIALIZATION_FAILED,
        isHidInitializationFailure = true
    )

    private fun clearRegistrationOnlyState() {
        isLiveRegistered = false
        connectedDevice = null
        pendingPairAddress = null
        cancelTimeout()
        val current = _connectionState.value
        if (current is ConnectionState.Preparing ||
            current is ConnectionState.Pairing ||
            current is ConnectionState.Connecting ||
            current is ConnectionState.Connected ||
            current is ConnectionState.Disconnecting
        ) {
            _connectionState.value = initialState()
        }
    }

    @SuppressLint("MissingPermission")
    private fun releaseAllKeys(hid: BluetoothHidDevice, device: BluetoothDevice) {
        try {
            hid.sendReport(device, 0, HidKeyboardDescriptor.RELEASE_REPORT)
        } catch (_: SecurityException) {
            // Ignore during cleanup.
        }
    }

    private fun safeCloseProxy(proxy: BluetoothProfile) {
        try {
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
        } catch (_: SecurityException) {
            // Ignore during cleanup.
        }
    }

    private fun registerBondReceiver() {
        if (isBondReceiverRegistered) return
        val filter = IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        ContextCompat.registerReceiver(
            context,
            bondReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        isBondReceiverRegistered = true
    }

    private fun nextAttemptId(): Long {
        activeAttemptId += 1
        return activeAttemptId
    }

    private fun startTimeout(attemptId: Long, timeoutMs: Long, onTimeout: () -> Unit) {
        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(timeoutMs)
            if (attemptId == activeAttemptId) {
                activeAttemptId += 1
                onTimeout()
            }
        }
    }

    private fun cancelTimeout() {
        timeoutJob?.cancel()
        timeoutJob = null
    }

    private fun initialState(): ConnectionState {
        return if (adapter?.isEnabled == true) ConnectionState.Ready else ConnectionState.BluetoothOff
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toInfo(isPaired: Boolean): BluetoothDeviceInfo {
        val rawName = try {
            name
        } catch (_: SecurityException) {
            null
        }
        val safeType = try {
            DeviceType.fromBluetoothClass(bluetoothClass)
        } catch (_: SecurityException) {
            DeviceType.UNKNOWN
        }
        return BluetoothDeviceInfo(
            name = InputValidation.sanitizeDeviceName(rawName),
            address = address,
            isPaired = isPaired,
            deviceType = safeType
        )
    }

    companion object {
        const val PROXY_TIMEOUT_MS = 5_000L
        const val REGISTER_TIMEOUT_MS = 5_000L
        const val PAIR_TIMEOUT_MS = 30_000L
        const val CONNECT_TIMEOUT_MS = 15_000L
        private const val DISCONNECT_TIMEOUT_MS = 3_000L

        private const val REPEATED_FAILURE_THRESHOLD = 2

        private const val APP_NAME = "AutoTypeX1"
        private const val APP_DESCRIPTION = "Bluetooth Keyboard Emulator"
        private const val APP_PROVIDER = "AutoTypeX1"
        private const val UNKNOWN_DEVICE_NAME = "Unknown device"
        private const val TAG = "AutoTypeHid"

        const val MSG_SETUP_FAILED =
            "Keyboard setup failed. Turn Bluetooth off and on, then retry."
        const val MSG_DEVICE_NOT_SUPPORTED =
            "This device does not currently support the required Bluetooth HID keyboard functionality."
        const val MSG_HID_INITIALIZATION_FAILED =
            "Could not initialize the Bluetooth HID keyboard profile. Check Bluetooth and retry."
        const val MSG_PAIR_FAILED = "Pairing failed or was cancelled"
        const val MSG_CONNECT_FAILED = "Could not connect. Check the computer's Bluetooth"
        const val MSG_REPEATED_PAIRED_FAILURE =
            "Remove the pairing on both devices and pair again"
        const val MSG_PERMISSION_REVOKED = "Bluetooth permissions are required"
        const val MSG_BUSY_PREPARING = "Preparing keyboard mode, please wait"
        const val MSG_BUSY_DISCONNECTING = "Disconnecting, please wait"
    }
}
