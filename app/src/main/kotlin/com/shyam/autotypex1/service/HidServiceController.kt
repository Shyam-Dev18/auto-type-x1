package com.shyam.autotypex1.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Coordinates [HidConnectionService] lifecycle with app foregrounding and Add Device visibility.
 */
interface HidServiceController {
    val isAppInForeground: Boolean
    val isAddDeviceOpen: Boolean
    fun onAppForegrounded()
    fun onAppBackgrounded()
    fun onAddDeviceOpened()
    fun onAddDeviceClosed()
    fun onTaskRemovedNotConnected()
}

class AndroidHidServiceController(
    private val context: Context,
    private val hidConnectionManager: HidConnectionManager
) : HidServiceController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    override var isAppInForeground: Boolean = false
        private set

    @Volatile
    override var isAddDeviceOpen: Boolean = false
        private set

    override fun onAppForegrounded() {
        isAppInForeground = true
        ContextCompat.startForegroundService(
            context,
            Intent(context, HidConnectionService::class.java)
        )
        scope.launch {
            hidConnectionManager.ensureRegistered(userInitiated = false)
        }
    }

    override fun onAppBackgrounded() {
        isAppInForeground = false
        stopServiceIfIdle()
    }

    override fun onAddDeviceOpened() {
        isAddDeviceOpen = true
        ContextCompat.startForegroundService(
            context,
            Intent(context, HidConnectionService::class.java)
        )
        scope.launch {
            hidConnectionManager.ensureRegistered(userInitiated = false)
        }
    }

    override fun onAddDeviceClosed() {
        isAddDeviceOpen = false
        stopServiceIfIdle()
    }

    override fun onTaskRemovedNotConnected() {
        isAppInForeground = false
        isAddDeviceOpen = false
    }

    private fun stopServiceIfIdle() {
        if (isAppInForeground || isAddDeviceOpen) return
        val state = hidConnectionManager.connectionState.value
        val active = when (state) {
            ConnectionState.Preparing,
            is ConnectionState.Pairing,
            is ConnectionState.Connecting,
            is ConnectionState.Connected,
            ConnectionState.Disconnecting -> true
            ConnectionState.BluetoothOff,
            ConnectionState.Ready,
            is ConnectionState.Failed -> false
        }
        if (!active) {
            context.stopService(Intent(context, HidConnectionService::class.java))
        }
    }
}
