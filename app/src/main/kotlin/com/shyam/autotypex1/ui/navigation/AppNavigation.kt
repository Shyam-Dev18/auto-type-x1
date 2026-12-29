package com.shyam.autotypex1.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.shyam.autotypex1.BuildConfig
import com.shyam.autotypex1.di.AppContainer
import com.shyam.autotypex1.ui.adddevice.AddDeviceScreen
import com.shyam.autotypex1.ui.adddevice.AddDeviceViewModel
import com.shyam.autotypex1.ui.home.HomeScreen
import com.shyam.autotypex1.ui.home.HomeViewModel
import com.shyam.autotypex1.ui.permissions.PermissionsScreen
import com.shyam.autotypex1.ui.permissions.PermissionsViewModel
import com.shyam.autotypex1.ui.scripts.AddEditScriptScreen
import com.shyam.autotypex1.ui.scripts.AddEditScriptViewModel
import com.shyam.autotypex1.ui.scripts.ScriptsScreen
import com.shyam.autotypex1.ui.scripts.ScriptsViewModel
import com.shyam.autotypex1.ui.settings.AboutScreen
import com.shyam.autotypex1.ui.settings.PrivacyPolicyScreen
import com.shyam.autotypex1.ui.settings.SettingsScreen
import com.shyam.autotypex1.ui.settings.SettingsViewModel
import com.shyam.autotypex1.ui.typing.TypingSessionScreen
import com.shyam.autotypex1.ui.typing.TypingSessionViewModel

/**
 * Root Navigation 3 host using a single [AppNavigator] to guard all stack mutations.
 */
@Composable
fun AppNavigation(
    appContainer: AppContainer,
    permissionsViewModel: PermissionsViewModel,
    homeViewModel: HomeViewModel,
    addDeviceViewModel: AddDeviceViewModel,
    openTypingSessionSignal: Int,
    onGrantPermissionsClick: (List<String>) -> Unit,
    onOpenSettingsClick: () -> Unit,
    onTurnOnBluetoothClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit,
    onScanWithLocationCheck: (onAllowed: () -> Unit) -> Unit,
    onMakePhoneVisibleClick: () -> Unit
) {
    val permissionsUiState by permissionsViewModel.uiState.collectAsStateWithLifecycle()
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val addDeviceUiState by addDeviceViewModel.uiState.collectAsStateWithLifecycle()

    val initialRoute = if (permissionsUiState.hasMissingBlockingPermissions) {
        PermissionsRoute
    } else {
        HomeRoute
    }
    val backStack = rememberNavBackStack(initialRoute)
    val navigator = remember(backStack) { AppNavigator(backStack) }

    LaunchedEffect(permissionsUiState.hasMissingBlockingPermissions) {
        navigator.enforcePermissionGate(permissionsUiState.hasMissingBlockingPermissions)
    }

    LaunchedEffect(openTypingSessionSignal) {
        if (openTypingSessionSignal > 0 && !permissionsUiState.hasMissingBlockingPermissions) {
            navigator.openTypingSession()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = { navigator.pop() },
            transitionSpec = {
                if (initialState.key == PermissionsRoute || targetState.key == PermissionsRoute) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> fullWidth } togetherWith slideOutHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> -fullWidth / 3 }
                }
            },
            popTransitionSpec = {
                if (initialState.key == PermissionsRoute || targetState.key == PermissionsRoute) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> -fullWidth / 3 } togetherWith slideOutHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> fullWidth }
                }
            },
            predictivePopTransitionSpec = {
                if (initialState.key == PermissionsRoute || targetState.key == PermissionsRoute) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> -fullWidth / 3 } togetherWith slideOutHorizontally(
                        animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
                    ) { fullWidth -> fullWidth }
                }
            },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator()
            ),
            entryProvider = entryProvider {
            entry<PermissionsRoute> {
                PermissionsScreen(
                    uiState = permissionsUiState,
                    onGrantPermissionsClick = {
                        onGrantPermissionsClick(permissionsUiState.missingPermissions)
                    },
                    onOpenSettingsClick = onOpenSettingsClick
                )
            }
            entry<HomeRoute> {
                HomeScreen(
                    uiState = homeUiState,
                    onBluetoothIconClick = {
                        if (homeUiState.isBluetoothEnabled) {
                            onOpenBluetoothSettingsClick()
                        } else {
                            onTurnOnBluetoothClick()
                        }
                    },
                    onAddDeviceClick = {
                        if (homeUiState.isBluetoothEnabled) {
                            navigator.pushFrom(HomeRoute, AddDeviceRoute)
                        } else {
                            onTurnOnBluetoothClick()
                        }
                    },
                    onScriptsClick = { navigator.pushFrom(HomeRoute, ScriptsRoute) },
                    onSettingsClick = { navigator.pushFrom(HomeRoute, SettingsRoute) },
                    onDisconnectClick = homeViewModel::onDisconnectClick,
                    onReconnectClick = homeViewModel::onReconnectClick,
                    onRetryClick = homeViewModel::onRetryClick,
                    onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick,
                    onRecentDeviceClick = homeViewModel::onRecentDeviceClick,
                    onRequestDeleteRecentDevice = homeViewModel::onRequestDeleteRecentDevice,
                    onConfirmDeleteRecentDevice = homeViewModel::onConfirmDeleteRecentDevice,
                    onDismissDeleteRecentDevice = homeViewModel::onDismissDeleteRecentDevice,
                    onConfirmSwitchDevice = homeViewModel::onConfirmSwitchDevice,
                    onDismissSwitchDevice = homeViewModel::onDismissSwitchDevice,
                    onBusyNoticeShown = homeViewModel::onBusyNoticeShown,
                    onStartTypingClick = { navigator.pushFrom(HomeRoute, TypingSessionRoute) }
                )
            }
            entry<AddDeviceRoute> {
                AddDeviceScreen(
                    uiState = addDeviceUiState,
                    navigateHomeEvents = addDeviceViewModel.navigateHomeEvents,
                    onScreenOpened = addDeviceViewModel::onScreenOpened,
                    onScreenClosed = addDeviceViewModel::onScreenClosed,
                    onBackClick = { navigator.popFrom(AddDeviceRoute) },
                    onScanClick = {
                        onScanWithLocationCheck {
                            addDeviceViewModel.onScanClick(canScanWithLocation = true)
                        }
                    },
                    onMakeVisibleClick = onMakePhoneVisibleClick,
                    onDeviceClick = addDeviceViewModel::onDeviceClick,
                    onRetryClick = addDeviceViewModel::onRetryClick,
                    onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick,
                    onBusyNoticeShown = addDeviceViewModel::onBusyNoticeShown,
                    onConnectedNavigateHome = { navigator.popFrom(AddDeviceRoute) }
                )
            }
            entry<ScriptsRoute> {
                val scriptsViewModel: ScriptsViewModel = viewModel {
                    appContainer.createScriptsViewModel()
                }
                val scriptsUiState by scriptsViewModel.uiState.collectAsStateWithLifecycle()
                ScriptsScreen(
                    uiState = scriptsUiState,
                    onBackClick = { navigator.popFrom(ScriptsRoute) },
                    onScriptClick = { script ->
                        scriptsViewModel.onScriptSelected(script)
                        navigator.popFrom(ScriptsRoute)
                    },
                    onEditClick = { script ->
                        navigator.pushFrom(ScriptsRoute, AddEditScriptRoute(scriptId = script.id))
                    },
                    onDeleteClick = scriptsViewModel::onDeleteRequest,
                    onConfirmDelete = scriptsViewModel::onConfirmDelete,
                    onDismissDelete = scriptsViewModel::onDismissDelete,
                    onAddClick = { navigator.pushFrom(ScriptsRoute, AddEditScriptRoute(scriptId = null)) }
                )
            }
            entry<AddEditScriptRoute> { route ->
                val addEditViewModel: AddEditScriptViewModel = viewModel {
                    appContainer.createAddEditScriptViewModel()
                }
                val addEditUiState by addEditViewModel.uiState.collectAsStateWithLifecycle()
                AddEditScriptScreen(
                    scriptId = route.scriptId,
                    uiState = addEditUiState,
                    onLoad = addEditViewModel::load,
                    onDraftChanged = addEditViewModel::onDraftChanged,
                    onClearDraft = addEditViewModel::clearDraft,
                    onSaveClick = { title, content ->
                        addEditViewModel.save(title, content) {
                            navigator.popFrom(route)
                        }
                    },
                    onBackConfirmed = { navigator.popFrom(route) }
                )
            }
            entry<TypingSessionRoute> {
                val typingViewModel: TypingSessionViewModel = viewModel {
                    appContainer.createTypingSessionViewModel()
                }
                val typingUiState by typingViewModel.uiState.collectAsStateWithLifecycle()
                TypingSessionScreen(
                    uiState = typingUiState,
                    onBackClick = { navigator.popFrom(TypingSessionRoute) },
                    onStartClick = typingViewModel::onStartClick,
                    onPauseClick = typingViewModel::onPauseClick,
                    onResumeClick = typingViewModel::onResumeClick,
                    onRestartClick = typingViewModel::onRestartClick,
                    onStopClick = typingViewModel::onStopClick
                )
            }
            entry<SettingsRoute> {
                val settingsViewModel: SettingsViewModel = viewModel {
                    appContainer.createSettingsViewModel()
                }
                val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = settingsUiState,
                    onThemeSelected = settingsViewModel::onThemeSelected,
                    onPresetSelected = settingsViewModel::onPresetSelected,
                    onTypingSettingsChanged = settingsViewModel::onTypingSettingsChanged,
                    onResetToDefaults = settingsViewModel::onResetToDefaults,
                    onAboutClick = { navigator.pushFrom(SettingsRoute, AboutRoute) },
                    onPrivacyPolicyClick = { navigator.pushFrom(SettingsRoute, PrivacyPolicyRoute) },
                    onBackClick = { navigator.popFrom(SettingsRoute) }
                )
            }
            entry<AboutRoute> {
                AboutScreen(
                    appVersionName = BuildConfig.VERSION_NAME,
                    onBackClick = { navigator.popFrom(AboutRoute) }
                )
            }
            entry<PrivacyPolicyRoute> {
                PrivacyPolicyScreen(
                    onBackClick = { navigator.popFrom(PrivacyPolicyRoute) }
                )
            }
        }
        )
    }
}

private const val TRANSITION_DURATION_MS = 300
