package com.shyam.autotypex1.ui.navigation

import androidx.navigation3.runtime.NavKey

/**
 * Single owner of back stack mutations, preventing empty-stack crashes and duplicate/stale transitions.
 */
class AppNavigator(
    private val backStack: MutableList<NavKey>
) {
    val currentTop: NavKey? get() = backStack.lastOrNull()

    fun push(destination: NavKey) {
        if (backStack.lastOrNull() == destination) return
        backStack.add(destination)
    }

    fun pushFrom(expectedTop: NavKey, destination: NavKey) {
        if (backStack.lastOrNull() != expectedTop) return
        if (backStack.lastOrNull() == destination) return
        backStack.add(destination)
    }

    fun pop() {
        if (backStack.size <= 1) return
        backStack.removeAt(backStack.lastIndex)
    }

    fun popFrom(expectedTop: NavKey) {
        if (backStack.size <= 1) return
        if (backStack.lastOrNull() != expectedTop) return
        backStack.removeAt(backStack.lastIndex)
    }

    fun openTypingSession() {
        if (backStack.lastOrNull() == PermissionsRoute) return
        if (backStack.lastOrNull() == TypingSessionRoute) return
        backStack.clear()
        backStack.add(HomeRoute)
        backStack.add(TypingSessionRoute)
    }

    fun enforcePermissionGate(hasMissingBlockingPermissions: Boolean) {
        if (hasMissingBlockingPermissions) {
            if (backStack.size != 1 || backStack.firstOrNull() != PermissionsRoute) {
                backStack.clear()
                backStack.add(PermissionsRoute)
            }
        } else if (backStack.contains(PermissionsRoute)) {
            backStack.clear()
            backStack.add(HomeRoute)
        }
    }
}
