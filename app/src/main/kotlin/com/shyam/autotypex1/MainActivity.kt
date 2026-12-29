package com.shyam.autotypex1

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.core.typing.TypingState
import com.shyam.autotypex1.data.ThemeMode
import com.shyam.autotypex1.service.HidConnectionService
import com.shyam.autotypex1.ui.adddevice.AddDeviceViewModel
import com.shyam.autotypex1.ui.home.HomeViewModel
import com.shyam.autotypex1.ui.navigation.AppNavigation
import com.shyam.autotypex1.ui.permissions.PermissionsViewModel
import com.shyam.autotypex1.ui.theme.AutoTypeX1Theme
import kotlinx.coroutines.launch

/**
 * Single activity hosting the Navigation 3 graph and system permission/Bluetooth launchers.
 */
class MainActivity : ComponentActivity() {

    private lateinit var permissionsViewModel: PermissionsViewModel
    private lateinit var homeViewModel: HomeViewModel
    private lateinit var addDeviceViewModel: AddDeviceViewModel
    private var pendingScanAction: (() -> Unit)? = null
    private var openTypingSessionSignal by mutableIntStateOf(0)

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionsViewModel.onPermissionResult(::canShowPermissionRationale)
    }

    private val requestLocationPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it } && isLocationEnabled()
        if (granted) {
            pendingScanAction?.invoke()
        } else {
            addDeviceViewModel.onScanClick(canScanWithLocation = false)
        }
        pendingScanAction = null
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        homeViewModel.onResume()
    }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as AutoTypeApplication).appContainer
        permissionsViewModel = appContainer.createPermissionsViewModel()
        homeViewModel = appContainer.createHomeViewModel()
        addDeviceViewModel = appContainer.createAddDeviceViewModel()

        permissionsViewModel.refresh(::canShowPermissionRationale)
        handleLaunchIntent(intent)

        lifecycleScope.launch {
            appContainer.bluetoothStateObserver.isBluetoothEnabled.collect { enabled ->
                appContainer.hidConnectionManager.onBluetoothStateChanged(enabled)
                if (enabled) {
                    appContainer.bluetoothScanner.loadPairedDevices()
                }
            }
        }

        lifecycleScope.launch {
            appContainer.hidConnectionManager.connectionState.collect { state ->
                if (state is ConnectionState.Connected) {
                    appContainer.recentDeviceRepository.recordConnected(state.device)
                }
            }
        }

        setContent {
            val themeMode by appContainer.themeRepository.themeMode.collectAsStateWithLifecycle()
            val isDark = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            SideEffect {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                window.setBackgroundDrawable(
                    ColorDrawable(
                        if (isDark) android.graphics.Color.BLACK else LIGHT_WINDOW_COLOR
                    )
                )
            }

            AutoTypeX1Theme(themeMode = themeMode) {
                AppNavigation(
                    appContainer = appContainer,
                    permissionsViewModel = permissionsViewModel,
                    homeViewModel = homeViewModel,
                    addDeviceViewModel = addDeviceViewModel,
                    openTypingSessionSignal = openTypingSessionSignal,
                    onGrantPermissionsClick = ::launchPermissionRequest,
                    onOpenSettingsClick = ::openAppSettings,
                    onTurnOnBluetoothClick = ::requestEnableBluetooth,
                    onOpenBluetoothSettingsClick = ::openBluetoothSettings,
                    onScanWithLocationCheck = ::handleScanWithLocationCheck,
                    onMakePhoneVisibleClick = ::requestDiscoverable
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val appContainer = (application as AutoTypeApplication).appContainer
        permissionsViewModel.refresh(::canShowPermissionRationale)
        handleLaunchIntent(intent)
        if (permissionsViewModel.uiState.value.hasMissingBlockingPermissions) {
            appContainer.hidConnectionManager.onPermissionsRevoked()
        } else if (appContainer.bluetoothStateObserver.isBluetoothEnabled.value) {
            appContainer.hidServiceController.onAppForegrounded()
        }
        homeViewModel.onResume()
    }

    override fun onStop() {
        super.onStop()
        val appContainer = (application as AutoTypeApplication).appContainer
        appContainer.hidServiceController.onAppBackgrounded()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(HidConnectionService.EXTRA_FROM_NOTIFICATION, false) != true) {
            return
        }
        val appContainer = (application as AutoTypeApplication).appContainer
        val typingState = appContainer.typingSessionController.typingState.value
        val isActiveSession = typingState is TypingState.Starting ||
            typingState is TypingState.Typing ||
            typingState is TypingState.Paused ||
            typingState is TypingState.Interrupted
        if (isActiveSession) {
            openTypingSessionSignal += 1
        }
    }

    private fun canShowPermissionRationale(permission: String): Boolean {
        return ActivityCompat.shouldShowRequestPermissionRationale(this, permission)
    }

    private fun launchPermissionRequest(permissions: List<String>) {
        if (permissions.isEmpty()) return
        permissionsViewModel.onPermissionsRequested()
        requestPermissionsLauncher.launch(permissions.toTypedArray())
    }

    private fun handleScanWithLocationCheck(onAllowed: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            onAllowed()
            return
        }
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            pendingScanAction = onAllowed
            requestLocationPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }

        if (!isLocationEnabled()) {
            addDeviceViewModel.onScanClick(canScanWithLocation = false)
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            return
        }

        onAllowed()
    }

    private fun isLocationEnabled(): Boolean {
        val locationManager = getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(locationManager)
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts(SCHEME_PACKAGE, packageName, null)
        )
        startActivity(intent)
    }

    private fun openBluetoothSettings() {
        startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    private fun requestEnableBluetooth() {
        enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
    }

    private fun requestDiscoverable() {
        val appContainer = (application as AutoTypeApplication).appContainer
        lifecycleScope.launch {
            if (appContainer.hidConnectionManager.ensureRegistered(userInitiated = true)) {
                addDeviceViewModel.onMakePhoneVisibleStarted()
                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                    putExtra(
                        BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,
                        DISCOVERABLE_DURATION_SECONDS
                    )
                }
                discoverableLauncher.launch(intent)
            }
        }
    }

    private companion object {
        const val SCHEME_PACKAGE = "package"
        const val DISCOVERABLE_DURATION_SECONDS = 120
        const val LIGHT_WINDOW_COLOR = 0xFFF4F6FA.toInt()
    }
}
