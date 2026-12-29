package com.shyam.autotypex1.core.script

/**
 * Domain model representing a user-saved typing script.
 */
data class Script(
    val id: Long = 0L,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)
