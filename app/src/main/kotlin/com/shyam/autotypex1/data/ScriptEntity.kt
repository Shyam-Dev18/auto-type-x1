package com.shyam.autotypex1.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.shyam.autotypex1.core.script.Script

/**
 * Room entity for stored typing scripts.
 */
@Entity(tableName = "scripts")
data class ScriptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toDomain(): Script {
        return Script(
            id = id,
            title = title,
            content = content,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    companion object {
        fun fromDomain(script: Script): ScriptEntity {
            return ScriptEntity(
                id = script.id,
                title = script.title,
                content = script.content,
                createdAt = script.createdAt,
                updatedAt = script.updatedAt
            )
        }
    }
}
