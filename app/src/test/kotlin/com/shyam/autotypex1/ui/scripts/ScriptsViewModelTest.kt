package com.shyam.autotypex1.ui.scripts

import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.data.SelectedScriptRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ScriptsViewModelTest {

    @Test
    fun `selection resolves against scripts and clears when selected script is deleted`() {
        val script1 = Script(id = 1L, title = "Alpha", content = "abc", createdAt = 1L, updatedAt = 10L)
        val script2 = Script(id = 2L, title = "Beta", content = "def", createdAt = 2L, updatedAt = 20L)
        val scriptRepo = FakeScriptRepository(listOf(script1, script2))
        val selectedRepo = FakeSelectedScriptRepository(initialId = 999L)
        val testScope = CoroutineScope(Dispatchers.Unconfined)
        val viewModel = ScriptsViewModel(scriptRepo, selectedRepo, testScope)

        val collectorJob = testScope.launch {
            viewModel.uiState.collect()
        }

        // Unknown stored ID resolves to null selection.
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.selectedScriptId)

        // Selecting script1 updates selection.
        viewModel.onScriptSelected(script1)
        assertEquals(1L, viewModel.uiState.value.selectedScriptId)

        // Deleting selected script clears stored ID.
        viewModel.onDeleteRequest(script1)
        viewModel.onConfirmDelete()
        assertNull(selectedRepo.selectedScriptId.value)
        assertNull(viewModel.uiState.value.selectedScriptId)

        collectorJob.cancel()
    }

    private class FakeScriptRepository(
        initial: List<Script>
    ) : ScriptRepository {
        private val scripts = MutableStateFlow(initial)

        override fun observeScripts(): Flow<List<Script>> = scripts
        override fun observeScript(id: Long): Flow<Script?> =
            scripts.map { list -> list.firstOrNull { it.id == id } }

        override suspend fun getScript(id: Long): Script? =
            scripts.value.firstOrNull { it.id == id }

        override suspend fun saveScript(script: Script): Long = script.id

        override suspend fun deleteScript(id: Long) {
            scripts.value = scripts.value.filterNot { it.id == id }
        }
    }

    private class FakeSelectedScriptRepository(
        initialId: Long?
    ) : SelectedScriptRepository {
        override val selectedScriptId = MutableStateFlow(initialId)

        override fun select(scriptId: Long?) {
            selectedScriptId.value = scriptId
        }

        override fun clear() {
            selectedScriptId.value = null
        }
    }
}
