package com.shyam.autotypex1.ui.scripts

import com.shyam.autotypex1.core.keyboard.UnsupportedCharacterReport

/**
 * Immutable UI state for Add/Edit Script screen.
 */
data class AddEditScriptUiState(
    val isLoading: Boolean = false,
    val scriptId: Long? = null,
    val initialTitle: String = "",
    val initialContent: String = "",
    val draftTitle: String = "",
    val draftContent: String = "",
    val createdAt: Long = 0L,
    val isSaving: Boolean = false,
    val unsupportedReport: UnsupportedCharacterReport = UnsupportedCharacterReport(emptyList(), 0)
)
