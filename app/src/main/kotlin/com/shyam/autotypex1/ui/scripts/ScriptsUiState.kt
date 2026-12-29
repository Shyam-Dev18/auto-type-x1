package com.shyam.autotypex1.ui.scripts

import com.shyam.autotypex1.core.script.Script

/**
 * Immutable UI state for the Scripts list screen.
 */
data class ScriptsUiState(
    val isLoading: Boolean = true,
    val scripts: List<Script> = emptyList(),
    val selectedScriptId: Long? = null,
    val pendingDeleteScript: Script? = null
)
