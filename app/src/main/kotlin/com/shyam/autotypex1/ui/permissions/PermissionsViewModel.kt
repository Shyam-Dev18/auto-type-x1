package com.shyam.autotypex1.ui.permissions

import androidx.lifecycle.ViewModel
import com.shyam.autotypex1.permissions.PermissionChecker
import com.shyam.autotypex1.permissions.PermissionItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Immutable UI state for the Permissions screen and permission gate.
 */
data class PermissionsUiState(
    val items: List<PermissionItem> = emptyList(),
    val missingPermissions: List<String> = emptyList(),
    val hasMissingBlockingPermissions: Boolean = false,
    val shouldOpenSettings: Boolean = false
)

/**
 * Coordinates permission evaluation and request state for [PermissionsScreen].
 */
class PermissionsViewModel(
    private val permissionChecker: PermissionChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(PermissionsUiState())
    val uiState: StateFlow<PermissionsUiState> = _uiState.asStateFlow()

    fun refresh(canShowRationale: (String) -> Boolean) {
        val snapshot = permissionChecker.evaluatePermissions(canShowRationale)
        _uiState.value = PermissionsUiState(
            items = snapshot.items,
            missingPermissions = snapshot.missingPermissions,
            hasMissingBlockingPermissions = snapshot.hasMissingBlockingPermissions,
            shouldOpenSettings = snapshot.shouldOpenSettings
        )
    }

    fun onPermissionsRequested() {
        permissionChecker.markPermissionsRequested()
    }

    fun onPermissionResult(canShowRationale: (String) -> Boolean) {
        refresh(canShowRationale)
    }
}
