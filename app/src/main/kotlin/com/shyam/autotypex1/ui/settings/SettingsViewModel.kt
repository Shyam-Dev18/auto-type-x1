package com.shyam.autotypex1.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shyam.autotypex1.core.typing.TypingPreset
import com.shyam.autotypex1.core.typing.TypingSettings
import com.shyam.autotypex1.data.ThemeMode
import com.shyam.autotypex1.data.ThemeRepository
import com.shyam.autotypex1.data.TypingSettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Immutable UI state for Settings screen.
 */
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val typingSettings: TypingSettings = TypingSettings(),
    val activePreset: TypingPreset? = TypingSettings().matchingPreset()
)

/**
 * Exposes and updates theme and human typing settings.
 */
class SettingsViewModel(
    private val themeRepository: ThemeRepository,
    private val typingSettingsRepository: TypingSettingsRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        themeRepository.themeMode,
        typingSettingsRepository.settings
    ) { theme, typing ->
        SettingsUiState(
            themeMode = theme,
            typingSettings = typing,
            activePreset = typing.matchingPreset()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = SettingsUiState(
            themeMode = themeRepository.themeMode.value,
            typingSettings = typingSettingsRepository.settings.value,
            activePreset = typingSettingsRepository.settings.value.matchingPreset()
        )
    )

    fun onThemeSelected(mode: ThemeMode) {
        themeRepository.setThemeMode(mode)
    }

    fun onPresetSelected(preset: TypingPreset) {
        typingSettingsRepository.update(preset.settings)
    }

    fun onTypingSettingsChanged(settings: TypingSettings) {
        typingSettingsRepository.update(settings)
    }

    fun onResetToDefaults() {
        typingSettingsRepository.resetToDefaults()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
