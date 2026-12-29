package com.shyam.autotypex1.ui.scripts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.core.keyboard.UnsupportedCharacterAnalyzer
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.core.validation.InputValidation
import com.shyam.autotypex1.data.ScriptDraftStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Loads an existing script or cache-file draft, analyzes unsupported characters off the main thread,
 * and persists validated scripts.
 */
class AddEditScriptViewModel(
    private val scriptRepository: ScriptRepository,
    private val draftStore: ScriptDraftStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddEditScriptUiState())
    val uiState: StateFlow<AddEditScriptUiState> = _uiState.asStateFlow()

    private var loadedScriptKey: Long? = Long.MIN_VALUE
    private var analyzeJob: Job? = null

    fun load(scriptId: Long?) {
        if (loadedScriptKey == scriptId) return
        loadedScriptKey = scriptId

        val cachedDraft = draftStore.loadDraft(scriptId)
        if (scriptId == null) {
            val title = cachedDraft?.title.orEmpty()
            val content = cachedDraft?.content.orEmpty()
            _uiState.value = AddEditScriptUiState(
                isLoading = false,
                scriptId = null,
                initialTitle = "",
                initialContent = "",
                draftTitle = title,
                draftContent = content
            )
            scheduleUnsupportedAnalysis(content)
            return
        }

        _uiState.value = AddEditScriptUiState(
            isLoading = true,
            scriptId = scriptId
        )
        viewModelScope.launch {
            val script = scriptRepository.getScript(scriptId)
            val origTitle = script?.title.orEmpty()
            val origContent = script?.content.orEmpty()
            val draftTitle = cachedDraft?.title ?: origTitle
            val draftContent = cachedDraft?.content ?: origContent
            _uiState.value = AddEditScriptUiState(
                isLoading = false,
                scriptId = script?.id ?: scriptId,
                initialTitle = origTitle,
                initialContent = origContent,
                draftTitle = draftTitle,
                draftContent = draftContent,
                createdAt = script?.createdAt ?: 0L
            )
            scheduleUnsupportedAnalysis(draftContent)
        }
    }

    fun onDraftChanged(title: String, content: String) {
        val current = _uiState.value
        if (current.isLoading) return
        draftStore.saveDraft(current.scriptId, title, content)
        scheduleUnsupportedAnalysis(content)
    }

    fun clearDraft() {
        draftStore.clearDraft(_uiState.value.scriptId)
    }

    fun save(title: String, content: String, onSaved: () -> Unit) {
        val current = _uiState.value
        if (current.isSaving) return

        val validTitle = InputValidation.validateAndNormalizeTitle(title).getOrElse { return }
        val validContent = InputValidation.validateAndNormalizeContent(content).getOrElse { return }

        _uiState.value = current.copy(isSaving = true)
        val now = System.currentTimeMillis()
        val script = Script(
            id = current.scriptId ?: 0L,
            title = validTitle,
            content = validContent,
            createdAt = if (current.createdAt > 0L) current.createdAt else now,
            updatedAt = now
        )

        viewModelScope.launch {
            scriptRepository.saveScript(script)
            draftStore.clearDraft(current.scriptId)
            _uiState.value = _uiState.value.copy(isSaving = false)
            onSaved()
        }
    }

    private fun scheduleUnsupportedAnalysis(content: String) {
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            delay(UNSUPPORTED_DEBOUNCE_MS)
            val report = withContext(Dispatchers.Default) {
                UnsupportedCharacterAnalyzer.analyze(content)
            }
            _uiState.value = _uiState.value.copy(unsupportedReport = report)
        }
    }

    private companion object {
        const val UNSUPPORTED_DEBOUNCE_MS = 300L
    }
}
