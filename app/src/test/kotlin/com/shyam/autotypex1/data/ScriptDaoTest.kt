package com.shyam.autotypex1.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScriptDaoTest {

    private lateinit var database: AutoTypeDatabase
    private lateinit var dao: ScriptDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AutoTypeDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.scriptDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert update observe and delete script`() = runBlocking {
        val id1 = dao.upsert(
            ScriptEntity(title = "First", content = "hello", createdAt = 100L, updatedAt = 100L)
        )
        val id2 = dao.upsert(
            ScriptEntity(title = "Second", content = "world", createdAt = 200L, updatedAt = 200L)
        )

        val all = dao.observeAll().first()
        assertEquals(listOf(id2, id1), all.map { it.id })

        val loaded = dao.getById(id1)
        assertEquals("First", loaded?.title)

        dao.upsert(loaded!!.copy(title = "First Updated", updatedAt = 300L))
        val reordered = dao.observeAll().first()
        assertEquals(listOf(id1, id2), reordered.map { it.id })
        assertEquals("First Updated", reordered.first().title)

        dao.deleteById(id1)
        assertNull(dao.getById(id1))
    }
}
