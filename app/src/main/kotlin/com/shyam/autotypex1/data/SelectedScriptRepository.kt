package com.shyam.autotypex1.data

import kotlinx.coroutines.flow.StateFlow

/**
 * Stores only the selected script ID so Room remains the single source of truth for script data.
 */
interface SelectedScriptRepository {
    val selectedScriptId: StateFlow<Long?>

    fun select(scriptId: Long?)
    fun clear()
}
