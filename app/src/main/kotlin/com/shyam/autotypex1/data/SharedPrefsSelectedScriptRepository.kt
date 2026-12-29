package com.shyam.autotypex1.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [SharedPreferences]-backed [SelectedScriptRepository].
 */
class SharedPrefsSelectedScriptRepository(
    context: Context
) : SelectedScriptRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _selectedScriptId = MutableStateFlow(loadSelectedId())
    override val selectedScriptId: StateFlow<Long?> = _selectedScriptId.asStateFlow()

    override fun select(scriptId: Long?) {
        if (scriptId == null) {
            clear()
            return
        }
        prefs.edit().putLong(KEY_SELECTED_SCRIPT_ID, scriptId).apply()
        _selectedScriptId.value = scriptId
    }

    override fun clear() {
        prefs.edit().remove(KEY_SELECTED_SCRIPT_ID).apply()
        _selectedScriptId.value = null
    }

    private fun loadSelectedId(): Long? {
        return if (prefs.contains(KEY_SELECTED_SCRIPT_ID)) {
            prefs.getLong(KEY_SELECTED_SCRIPT_ID, -1L).takeIf { it > 0L }
        } else {
            null
        }
    }

    private companion object {
        const val PREFS_NAME = "autotype_selected_script_prefs"
        const val KEY_SELECTED_SCRIPT_ID = "selected_script_id"
    }
}
