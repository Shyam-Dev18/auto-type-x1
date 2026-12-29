package com.shyam.autotypex1.ui.permissions

import com.shyam.autotypex1.permissions.AppPermission
import com.shyam.autotypex1.permissions.PermissionChecker
import com.shyam.autotypex1.permissions.PermissionItem
import com.shyam.autotypex1.permissions.PermissionSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsViewModelTest {

    @Test
    fun `refresh exposes missing blocking permissions and does not open settings before first request`() {
        val checker = FakePermissionChecker(
            grantedPermissions = emptySet()
        )
        val viewModel = PermissionsViewModel(checker)

        viewModel.refresh { false }

        val state = viewModel.uiState.value
        assertTrue(state.hasMissingBlockingPermissions)
        assertFalse(state.shouldOpenSettings)
        assertEquals(4, state.items.size)
    }

    @Test
    fun `denying permanently after request sets shouldOpenSettings`() {
        val checker = FakePermissionChecker(
            grantedPermissions = emptySet()
        )
        val viewModel = PermissionsViewModel(checker)

        viewModel.onPermissionsRequested()
        viewModel.onPermissionResult { false }

        val state = viewModel.uiState.value
        assertTrue(state.hasMissingBlockingPermissions)
        assertTrue(state.shouldOpenSettings)
    }

    @Test
    fun `granting all blocking permissions clears hasMissingBlockingPermissions`() {
        val checker = FakePermissionChecker(
            grantedPermissions = setOf(
                AppPermission.BLUETOOTH_SCAN,
                AppPermission.BLUETOOTH_CONNECT,
                AppPermission.BLUETOOTH_ADVERTISE
            )
        )
        val viewModel = PermissionsViewModel(checker)

        viewModel.refresh { false }

        val state = viewModel.uiState.value
        assertFalse(state.hasMissingBlockingPermissions)
        assertFalse(state.shouldOpenSettings)
        assertEquals(listOf(AppPermission.POST_NOTIFICATIONS.manifestName), state.missingPermissions)
    }

    private class FakePermissionChecker(
        private val grantedPermissions: Set<AppPermission>
    ) : PermissionChecker {
        private var wasRequested = false

        override fun evaluatePermissions(canShowRationale: (String) -> Boolean): PermissionSnapshot {
            val items = AppPermission.entries.map { permission ->
                PermissionItem(
                    permission = permission,
                    isGranted = permission in grantedPermissions
                )
            }
            val missing = items.filterNot { it.isGranted }
            val missingBlocking = missing.filter { it.permission.isBlocking }
            val permanentlyDenied = wasRequested && missingBlocking.any {
                !canShowRationale(it.permission.manifestName)
            }
            return PermissionSnapshot(
                items = items,
                missingPermissions = missing.map { it.permission.manifestName },
                hasMissingBlockingPermissions = missingBlocking.isNotEmpty(),
                shouldOpenSettings = permanentlyDenied
            )
        }

        override fun markPermissionsRequested() {
            wasRequested = true
        }
    }
}
