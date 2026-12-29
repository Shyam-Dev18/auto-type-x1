package com.shyam.autotypex1.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Application Room database.
 */
@Database(
    entities = [ScriptEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AutoTypeDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
}
