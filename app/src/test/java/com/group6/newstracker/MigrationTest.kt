package com.group6.newstracker

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.group6.newstracker.data.local.NewsDatabase
import com.group6.newstracker.data.local.toDomain
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Открывает базу версии 1 новым кодом: Room сам сверяет схему после миграции. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val id = article("a").id

    @Test
    fun `migration 1 to 2 keeps bookmark and adds empty note`() = runBlocking {
        createVersion1()
        val database = NewsDatabase.create(context)
        try {
            val dao = database.newsDao()
            val saved = dao.observeBookmarks().first().single().toDomain()
            assertEquals(id, saved.id)
            assertTrue(saved.isRead)
            assertEquals("", saved.note)

            dao.updateBookmarkNote(id, "после миграции")
            assertEquals("после миграции", dao.observeBookmarks().first().single().note)
        } finally {
            database.close()
        }
    }

    /** Таблицы создаются по схеме 1.json, которую Room сохранил для первой версии. */
    private fun createVersion1() {
        val schema = JSONObject(File("schemas/${NewsDatabase::class.java.name}/1.json").readText())
            .getJSONObject("database")
        val file = context.getDatabasePath("news.db")
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema.getJSONArray("entities").objects().forEach { entity ->
                val table = entity.getString("tableName")
                val indices = entity.optJSONArray("indices")?.objects().orEmpty()
                (listOf(entity) + indices).forEach {
                    db.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { db.execSQL(setup.getString(it)) }

            db.execSQL("INSERT INTO articles VALUES('$id', 'Статья', '', '', NULL, 'Источник', 1)")
            db.execSQL("INSERT INTO bookmarks VALUES('$id', 123)")
            db.execSQL("INSERT INTO read_marks VALUES('$id', 456)")
            db.version = 1
        }
    }

    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
}
