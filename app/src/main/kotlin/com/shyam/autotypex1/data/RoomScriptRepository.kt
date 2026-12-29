package com.shyam.autotypex1.data

import com.shyam.autotypex1.core.script.Script
import com.shyam.autotypex1.core.script.ScriptRepository
import com.shyam.autotypex1.core.validation.InputValidation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed [ScriptRepository] implementation.
 */
class RoomScriptRepository(
    private val scriptDao: ScriptDao
) : ScriptRepository {

    override fun observeScripts(): Flow<List<Script>> {
        return scriptDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeScript(id: Long): Flow<Script?> {
        return scriptDao.observeById(id).map { it?.toDomain() }
    }

    override suspend fun getScript(id: Long): Script? {
        return scriptDao.getById(id)?.toDomain()
    }

    override suspend fun saveScript(script: Script): Long {
        val validTitle = InputValidation.validateAndNormalizeTitle(script.title).getOrThrow()
        val validContent = InputValidation.validateAndNormalizeContent(script.content).getOrThrow()
        return scriptDao.upsert(
            ScriptEntity.fromDomain(
                script.copy(title = validTitle, content = validContent)
            )
        )
    }

    override suspend fun deleteScript(id: Long) {
        scriptDao.deleteById(id)
    }
}
