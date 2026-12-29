package com.shyam.autotypex1.data

import android.content.Context
import java.io.File

/**
 * Stores unsaved script drafts in app cache files to avoid [android.os.TransactionTooLargeException].
 */
interface ScriptDraftStore {
    data class Draft(val title: String, val content: String)

    fun saveDraft(scriptId: Long?, title: String, content: String)
    fun loadDraft(scriptId: Long?): Draft?
    fun clearDraft(scriptId: Long?)
}

class CacheFileScriptDraftStore(
    context: Context
) : ScriptDraftStore {

    private val draftDir = File(context.cacheDir, DRAFTS_DIR).apply { mkdirs() }

    override fun saveDraft(scriptId: Long?, title: String, content: String) {
        val titleFile = titleFile(scriptId)
        val contentFile = contentFile(scriptId)
        titleFile.writeText(title)
        contentFile.writeText(content)
    }

    override fun loadDraft(scriptId: Long?): ScriptDraftStore.Draft? {
        val titleFile = titleFile(scriptId)
        val contentFile = contentFile(scriptId)
        if (!titleFile.exists() && !contentFile.exists()) return null
        val title = if (titleFile.exists()) titleFile.readText() else ""
        val content = if (contentFile.exists()) contentFile.readText() else ""
        return ScriptDraftStore.Draft(title = title, content = content)
    }

    override fun clearDraft(scriptId: Long?) {
        titleFile(scriptId).delete()
        contentFile(scriptId).delete()
    }

    private fun key(scriptId: Long?): String = scriptId?.toString() ?: NEW_DRAFT_KEY
    private fun titleFile(scriptId: Long?): File = File(draftDir, "draft_${key(scriptId)}_title.txt")
    private fun contentFile(scriptId: Long?): File = File(draftDir, "draft_${key(scriptId)}_content.txt")

    private companion object {
        const val DRAFTS_DIR = "script_drafts"
        const val NEW_DRAFT_KEY = "new"
    }
}
