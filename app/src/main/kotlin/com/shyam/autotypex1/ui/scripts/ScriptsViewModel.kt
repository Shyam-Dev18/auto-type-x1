package com.shyam.autotypex1.ui.scripts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.data.SelectedScriptRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Coordinates the Scripts list, selection, and deletion against [ScriptRepository] and [SelectedScriptRepository].
 */
class ScriptsViewModel(
    private val scriptRepository: ScriptRepository,
    private val selectedScriptRepository: SelectedScriptRepository,
    scopeOverride: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = scopeOverride ?: viewModelScope
    private val pendingDeleteScript = MutableStateFlow<Script?>(null)

    val uiState: StateFlow<ScriptsUiState> = combine(
        scriptRepository.observeScripts(),
        selectedScriptRepository.selectedScriptId,
        pendingDeleteScript
    ) { scripts, selectedId, pendingDelete ->
        val resolvedSelectedId = selectedId?.takeIf { id -> scripts.any { it.id == id } }
        ScriptsUiState(
            isLoading = false,
            scripts = scripts,
            selectedScriptId = resolvedSelectedId,
            pendingDeleteScript = pendingDelete
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ScriptsUiState(isLoading = true)
    )

    fun onScriptSelected(script: Script) {
        selectedScriptRepository.select(script.id)
    }

    fun onDeleteRequest(script: Script) {
        pendingDeleteScript.value = script
    }

    fun onDismissDelete() {
        pendingDeleteScript.value = null
    }

    fun onConfirmDelete() {
        val target = pendingDeleteScript.value ?: return
        pendingDeleteScript.value = null
        scope.launch {
            scriptRepository.deleteScript(target.id)
            if (selectedScriptRepository.selectedScriptId.value == target.id) {
                selectedScriptRepository.clear()
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
