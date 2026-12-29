package com.shyam.autotypex1.ui.typing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.bluetooth.HidConnectionManager
import com.shyam.autotypex1.core.keyboard.UnsupportedCharacterAnalyzer
import com.shyam.autotypex1.core.keyboard.UnsupportedCharacterReport
import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.core.typing.TypingState
import com.shyam.autotypex1.data.SelectedScriptRepository
import com.shyam.autotypex1.service.TypingSessionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Observes live connection, script selection, and service-owned [TypingState] for [TypingSessionScreen].
 */
class TypingSessionViewModel(
    hidConnectionManager: HidConnectionManager,
    scriptRepository: ScriptRepository,
    selectedScriptRepository: SelectedScriptRepository,
    private val typingSessionController: TypingSessionController
) : ViewModel() {

    private data class ScriptAnalysis(
        val script: Script?,
        val unsupportedReport: UnsupportedCharacterReport
    )

    private val scriptAnalysis = combine(
        scriptRepository.observeScripts(),
        selectedScriptRepository.selectedScriptId
    ) { scripts, selectedId ->
        selectedId?.let { id -> scripts.firstOrNull { it.id == id } }
    }.map { script ->
        val report = withContext(Dispatchers.Default) {
            UnsupportedCharacterAnalyzer.analyze(script?.content.orEmpty())
        }
        ScriptAnalysis(script, report)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ScriptAnalysis(
            script = null,
            unsupportedReport = UnsupportedCharacterReport(emptyList(), 0)
        )
    )

    val uiState: StateFlow<TypingSessionUiState> = combine(
        hidConnectionManager.connectionState,
        scriptAnalysis,
        typingSessionController.typingState,
        typingSessionController.sessionDeviceAddress
    ) { connectionState, analysis, typingState, sessionAddr ->
        TypingSessionUiState(
            isLoading = false,
            connectionState = connectionState,
            selectedScript = analysis.script,
            typingState = typingState,
            sessionDeviceAddress = sessionAddr,
            unsupportedReport = analysis.unsupportedReport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = TypingSessionUiState(
            isLoading = true,
            connectionState = hidConnectionManager.connectionState.value,
            typingState = typingSessionController.typingState.value,
            sessionDeviceAddress = typingSessionController.sessionDeviceAddress.value,
            unsupportedReport = scriptAnalysis.value.unsupportedReport
        )
    )

    fun onStartClick() {
        val state = uiState.value
        if (!state.canStart) return
        val currentTyping = state.typingState
        if (currentTyping is TypingState.Starting || currentTyping is TypingState.Typing) return
        val script = state.selectedScript ?: return
        typingSessionController.start(script.content)
    }

    fun onPauseClick() {
        typingSessionController.pause()
    }

    fun onResumeClick() {
        if (!uiState.value.canResume) return
        typingSessionController.resume()
    }

    fun onRestartClick() {
        if (!uiState.value.isConnected) return
        typingSessionController.restart()
    }

    fun onStopClick() {
        typingSessionController.stop()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
