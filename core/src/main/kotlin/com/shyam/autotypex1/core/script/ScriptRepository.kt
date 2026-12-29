package com.shyam.autotypex1.core.script

import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for persisted [Script] entities.
 */
interface ScriptRepository {
    fun observeScripts(): Flow<List<Script>>
    fun observeScript(id: Long): Flow<Script?>
    suspend fun getScript(id: Long): Script?
    suspend fun saveScript(script: Script): Long
    suspend fun deleteScript(id: Long)
}
