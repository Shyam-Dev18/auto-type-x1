package com.shyam.autotypex1.permissions

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Android implementation of [PermissionChecker] backed by [ContextCompat] and [SharedPreferences].
 */
class AndroidPermissionChecker(
    private val context: Context,
    private val apiLevel: Int = Build.VERSION.SDK_INT
) : PermissionChecker {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun evaluatePermissions(canShowRationale: (String) -> Boolean): PermissionSnapshot {
        val applicable = AppPermission.entries.filter { apiLevel >= it.minApiLevel }
        val items = applicable.map { permission ->
            val granted = ContextCompat.checkSelfPermission(
                context,
                permission.manifestName
            ) == PackageManager.PERMISSION_GRANTED
            PermissionItem(permission = permission, isGranted = granted)
        }

        val missingItems = items.filterNot { it.isGranted }
        val missingBlocking = missingItems.filter { it.permission.isBlocking }
        val wasRequested = prefs.getBoolean(KEY_PERMISSIONS_REQUESTED, false)

        // Rationale is false both before the first prompt and after permanent denial;
        // tracking the first prompt disambiguates the two.
        val permanentlyDenied = wasRequested && missingBlocking.any { item ->
            !canShowRationale(item.permission.manifestName)
        }

        return PermissionSnapshot(
            items = items,
            missingPermissions = missingItems.map { it.permission.manifestName },
            hasMissingBlockingPermissions = missingBlocking.isNotEmpty(),
            shouldOpenSettings = permanentlyDenied
        )
    }

    override fun markPermissionsRequested() {
        prefs.edit().putBoolean(KEY_PERMISSIONS_REQUESTED, true).apply()
    }

    private companion object {
        const val PREFS_NAME = "autotype_permissions_prefs"
        const val KEY_PERMISSIONS_REQUESTED = "permissions_requested"
    }
}
