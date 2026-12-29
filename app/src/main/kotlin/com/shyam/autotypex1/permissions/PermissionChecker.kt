package com.shyam.autotypex1.permissions

/**
 * Runtime permissions tracked by AutoType X1.
 */
enum class AppPermission(
    val manifestName: String,
    val minApiLevel: Int,
    val isBlocking: Boolean
) {
    BLUETOOTH_SCAN(
        manifestName = "android.permission.BLUETOOTH_SCAN",
        minApiLevel = 31,
        isBlocking = true
    ),
    BLUETOOTH_CONNECT(
        manifestName = "android.permission.BLUETOOTH_CONNECT",
        minApiLevel = 31,
        isBlocking = true
    ),
    BLUETOOTH_ADVERTISE(
        manifestName = "android.permission.BLUETOOTH_ADVERTISE",
        minApiLevel = 31,
        isBlocking = true
    ),
    POST_NOTIFICATIONS(
        manifestName = "android.permission.POST_NOTIFICATIONS",
        minApiLevel = 33,
        isBlocking = false
    )
}

/**
 * Snapshot of a single permission's current state.
 */
data class PermissionItem(
    val permission: AppPermission,
    val isGranted: Boolean
)

/**
 * Aggregated state of all permissions applicable to the current OS version.
 */
data class PermissionSnapshot(
    val items: List<PermissionItem>,
    val missingPermissions: List<String>,
    val hasMissingBlockingPermissions: Boolean,
    val shouldOpenSettings: Boolean
)

/**
 * Checks runtime permission state and tracks whether the user has already been prompted.
 */
interface PermissionChecker {
    fun evaluatePermissions(canShowRationale: (String) -> Boolean): PermissionSnapshot
    fun markPermissionsRequested()
}
