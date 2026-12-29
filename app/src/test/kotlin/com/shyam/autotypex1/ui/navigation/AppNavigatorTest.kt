package com.shyam.autotypex1.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class AppNavigatorTest {

    @Test
    fun `pop never empties root and ignores stale expectedTop`() {
        val stack = mutableListOf<NavKey>(HomeRoute, ScriptsRoute)
        val navigator = AppNavigator(stack)

        navigator.popFrom(AddDeviceRoute)
        assertEquals(listOf(HomeRoute, ScriptsRoute), stack)

        navigator.popFrom(ScriptsRoute)
        assertEquals(listOf(HomeRoute), stack)

        // Rapid extra pops never empty the root.
        navigator.pop()
        navigator.popFrom(HomeRoute)
        assertEquals(listOf(HomeRoute), stack)
    }

    @Test
    fun `pushFrom ignores duplicate destination and stale source`() {
        val stack = mutableListOf<NavKey>(HomeRoute)
        val navigator = AppNavigator(stack)

        navigator.pushFrom(ScriptsRoute, AddEditScriptRoute())
        assertEquals(listOf(HomeRoute), stack)

        navigator.pushFrom(HomeRoute, SettingsRoute)
        navigator.pushFrom(HomeRoute, SettingsRoute)
        assertEquals(listOf(HomeRoute, SettingsRoute), stack)
    }
}
