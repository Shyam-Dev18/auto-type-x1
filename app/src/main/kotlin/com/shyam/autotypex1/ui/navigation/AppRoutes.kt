package com.shyam.autotypex1.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation 3 routes.
 */
@Serializable
data object PermissionsRoute : NavKey

@Serializable
data object HomeRoute : NavKey

@Serializable
data object AddDeviceRoute : NavKey

@Serializable
data object ScriptsRoute : NavKey

@Serializable
data class AddEditScriptRoute(val scriptId: Long? = null) : NavKey

@Serializable
data object TypingSessionRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

@Serializable
data object AboutRoute : NavKey

@Serializable
data object PrivacyPolicyRoute : NavKey
