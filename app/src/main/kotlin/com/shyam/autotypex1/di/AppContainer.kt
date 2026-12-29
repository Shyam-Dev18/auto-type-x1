package com.shyam.autotypex1.di

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.room.Room
import com.shyam.autotypex1.bluetooth.AndroidBluetoothScanner
import com.shyam.autotypex1.bluetooth.AndroidBluetoothStateObserver
import com.shyam.autotypex1.bluetooth.AndroidHidConnectionManager
import com.shyam.autotypex1.bluetooth.BluetoothScanner
import com.shyam.autotypex1.bluetooth.BluetoothStateObserver
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.bluetooth.RecentDeviceRepository
import com.shyam.autotypex1.bluetooth.SharedPrefsRecentDeviceRepository
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.data.AutoTypeDatabase
import com.shyam.autotypex1.data.CacheFileScriptDraftStore
import com.shyam.autotypex1.data.RoomScriptRepository
import com.shyam.autotypex1.data.ScriptDraftStore
import com.shyam.autotypex1.data.SelectedScriptRepository
import com.shyam.autotypex1.data.SharedPrefsSelectedScriptRepository
import com.shyam.autotypex1.data.SharedPrefsThemeRepository
import com.shyam.autotypex1.data.SharedPrefsTypingSettingsRepository
import com.shyam.autotypex1.data.ThemeRepository
import com.shyam.autotypex1.data.TypingSettingsRepository
import com.shyam.autotypex1.permissions.AndroidPermissionChecker
import com.shyam.autotypex1.permissions.PermissionChecker
import com.shyam.autotypex1.service.AndroidHidServiceController
import com.shyam.autotypex1.service.AndroidTypingSessionController
import com.shyam.autotypex1.service.HidConnectionService
import com.shyam.autotypex1.service.HidServiceController
import com.shyam.autotypex1.service.TypingSessionController
import com.shyam.autotypex1.service.TypingSessionStateHolder
import com.shyam.autotypex1.ui.adddevice.AddDeviceViewModel
import com.shyam.autotypex1.ui.home.HomeViewModel
import com.shyam.autotypex1.ui.permissions.PermissionsViewModel
import com.shyam.autotypex1.ui.scripts.AddEditScriptViewModel
import com.shyam.autotypex1.ui.scripts.ScriptsViewModel
import com.shyam.autotypex1.ui.settings.SettingsViewModel
import com.shyam.autotypex1.ui.typing.TypingSessionViewModel

/**
 * Manual dependency container for application-scoped dependencies and ViewModel factories.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val database: AutoTypeDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            AutoTypeDatabase::class.java,
            DATABASE_NAME
        ).build()
    }

    val scriptRepository: ScriptRepository by lazy {
        RoomScriptRepository(database.scriptDao())
    }

    val selectedScriptRepository: SelectedScriptRepository by lazy {
        SharedPrefsSelectedScriptRepository(appContext)
    }

    val themeRepository: ThemeRepository by lazy {
        SharedPrefsThemeRepository(appContext)
    }

    val typingSettingsRepository: TypingSettingsRepository by lazy {
        SharedPrefsTypingSettingsRepository(appContext)
    }

    val scriptDraftStore: ScriptDraftStore by lazy {
        CacheFileScriptDraftStore(appContext)
    }

    val typingSessionStateHolder: TypingSessionStateHolder by lazy {
        TypingSessionStateHolder()
    }

    val typingSessionController: TypingSessionController by lazy {
        AndroidTypingSessionController(appContext, typingSessionStateHolder)
    }

    val permissionChecker: PermissionChecker by lazy {
        AndroidPermissionChecker(appContext)
    }

    val bluetoothStateObserver: BluetoothStateObserver by lazy {
        AndroidBluetoothStateObserver(appContext)
    }

    val recentDeviceRepository: RecentDeviceRepository by lazy {
        SharedPrefsRecentDeviceRepository(appContext)
    }

    val hidConnectionManager: HidConnectionManager by lazy {
        AndroidHidConnectionManager(
            context = appContext,
            onEnsureForegroundService = {
                ContextCompat.startForegroundService(
                    appContext,
                    Intent(appContext, HidConnectionService::class.java)
                )
            },
            onExternalUnpair = { address ->
                recentDeviceRepository.remove(address)
            }
        )
    }

    val bluetoothScanner: BluetoothScanner by lazy {
        AndroidBluetoothScanner(
            context = appContext,
            onPairedDevicesSnapshot = { bondedAddresses ->
                recentDeviceRepository.pruneUnpaired(bondedAddresses)
            },
            onDeviceUnpaired = { address ->
                recentDeviceRepository.remove(address)
                hidConnectionManager.onDeviceUnpaired(address)
            }
        )
    }

    val hidServiceController: HidServiceController by lazy {
        AndroidHidServiceController(appContext, hidConnectionManager)
    }

    fun createPermissionsViewModel(): PermissionsViewModel {
        return PermissionsViewModel(permissionChecker)
    }

    fun createHomeViewModel(): HomeViewModel {
        return HomeViewModel(
            bluetoothStateObserver = bluetoothStateObserver,
            hidConnectionManager = hidConnectionManager,
            bluetoothScanner = bluetoothScanner,
            recentDeviceRepository = recentDeviceRepository,
            scriptRepository = scriptRepository,
            selectedScriptRepository = selectedScriptRepository,
            typingSessionController = typingSessionController
        )
    }

    fun createAddDeviceViewModel(): AddDeviceViewModel {
        return AddDeviceViewModel(bluetoothScanner, hidConnectionManager, hidServiceController)
    }

    fun createScriptsViewModel(): ScriptsViewModel {
        return ScriptsViewModel(scriptRepository, selectedScriptRepository)
    }

    fun createAddEditScriptViewModel(): AddEditScriptViewModel {
        return AddEditScriptViewModel(scriptRepository, scriptDraftStore)
    }

    fun createTypingSessionViewModel(): TypingSessionViewModel {
        return TypingSessionViewModel(
            hidConnectionManager = hidConnectionManager,
            scriptRepository = scriptRepository,
            selectedScriptRepository = selectedScriptRepository,
            typingSessionController = typingSessionController
        )
    }

    fun createSettingsViewModel(): SettingsViewModel {
        return SettingsViewModel(themeRepository, typingSettingsRepository)
    }

    private companion object {
        const val DATABASE_NAME = "autotypex1.db"
    }
}
