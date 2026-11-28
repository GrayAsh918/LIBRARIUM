package com.librarium.app.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Builds a real version-1 database from the exported schema, then opens Room v2 with the
 * production migration. This validates the migration without a device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CatalogueCacheMigrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun `migration 1 to 2 adds cache table and keeps existing library data`() {
        createVersionOneDatabase()
        val room = Room.databaseBuilder(context, LibrariumDatabase::class.java, TEST_DB)
            .addMigrations(*LibrariumDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            room.openHelper.writableDatabase
            val works = runBlocking { room.workDao().getAll() }
            assertEquals(1, works.size)
            assertEquals("Дюна", works.single().title)
            assertEquals(WorkType.NOVEL, works.single().workType)

            val cache = runBlocking { room.catalogueCacheDao().getForQuery("dune", 0) }
            assertTrue(cache.isEmpty())

            room.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'catalogue_cache'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            room.close()
        }
    }

    private fun createVersionOneDatabase() {
        val schemaText = requireNotNull(
            javaClass.classLoader?.getResourceAsStream(
                "com.librarium.app.core.database.LibrariumDatabase/1.json",
            ),
        ) { "Exported v1 schema is missing from test resources" }.bufferedReader().use { it.readText() }
        val entities = Json.parseToJsonElement(schemaText)
            .jsonObject["database"]!!.jsonObject["entities"]!!.jsonArray
        val createStatements = entities.flatMap { entity ->
            val objectValue = entity.jsonObject
            val tableName = objectValue["tableName"]!!.jsonPrimitive.content
            fun sql(text: String) = text.replace("\${TABLE_NAME}", tableName)
            buildList {
                add(sql(objectValue["createSql"]!!.jsonPrimitive.content))
                objectValue["indices"]?.jsonArray?.forEach { index ->
                    add(sql(index.jsonObject["createSql"]!!.jsonPrimitive.content))
                }
            }
        }

        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(TEST_DB)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    createStatements.forEach { db.execSQL(it) }
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(configuration).use { helper ->
            helper.writableDatabase.execSQL(
                """
                INSERT INTO works
                (id, title, subtitle, description, publicationYear, languageCode, workType,
                 pageCount, sortTitle, coverId, createdAt, updatedAt)
                VALUES ('w1', 'Дюна', NULL, NULL, 1965, 'ru', 'NOVEL', 412, 'дюна', NULL, 1, 1)
                """.trimIndent(),
            )
        }
    }

    private companion object {
        const val TEST_DB = "catalogue-cache-migration-test"
    }
}
