package com.librarium.app.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.librarium.app.domain.model.SeriesSyncStatus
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SeriesCatalogueMigrationTest {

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
    fun `migration 2 to 3 keeps old series and adds catalogue storage`() {
        createVersionTwoDatabase()
        val room = Room.databaseBuilder(context, LibrariumDatabase::class.java, TEST_DB)
            .addMigrations(*LibrariumDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        try {
            room.openHelper.writableDatabase
            val series = runBlocking { room.seriesDao().getAll() }
            assertEquals(1, series.size)
            assertEquals("Хроники Амбера", series.single().name)
            assertEquals(SeriesSyncStatus.NOT_LOADED, series.single().syncStatus)
            assertEquals(null, series.single().externalId)
            val links = runBlocking { room.seriesWorkDao().getForSeries(series.single().id) }
            assertEquals(1, links.size)
            assertEquals("w1", links.single().workId)
            assertTrue(runBlocking { room.seriesCatalogueItemDao().getForSeries(series.single().id) }.isEmpty())
        } finally {
            room.close()
        }
    }

    private fun createVersionTwoDatabase() {
        val schemaText = requireNotNull(
            javaClass.classLoader?.getResourceAsStream(
                "com.librarium.app.core.database.LibrariumDatabase/2.json",
            ),
        ) { "Exported v2 schema is missing from test resources" }.bufferedReader().use { it.readText() }
        val entities = Json.parseToJsonElement(schemaText)
            .jsonObject["database"]!!.jsonObject["entities"]!!.jsonArray
        val statements = entities.flatMap { entity ->
            val value = entity.jsonObject
            val table = value["tableName"]!!.jsonPrimitive.content
            fun sql(text: String) = text.replace("\${TABLE_NAME}", table)
            buildList {
                add(sql(value["createSql"]!!.jsonPrimitive.content))
                value["indices"]?.jsonArray?.forEach { index ->
                    add(sql(index.jsonObject["createSql"]!!.jsonPrimitive.content))
                }
            }
        }
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(TEST_DB)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) = statements.forEach { db.execSQL(it) }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(configuration).use { helper ->
            val db = helper.writableDatabase
            db.execSQL(
                """
                INSERT INTO works
                (id, title, subtitle, description, publicationYear, languageCode, workType,
                 pageCount, sortTitle, coverId, createdAt, updatedAt)
                VALUES ('w1', 'Девять принцев Амбера', NULL, NULL, 1970, 'ru', 'NOVEL', 320, 'девять', NULL, 1, 1)
                """.trimIndent(),
            )
            db.execSQL(
                "INSERT INTO series (id, name, description, coverId, createdAt, updatedAt) " +
                    "VALUES ('s1', 'Хроники Амбера', NULL, NULL, 1, 1)",
            )
            db.execSQL(
                "INSERT INTO series_works (seriesId, workId, position, positionLabel, addedAt) " +
                    "VALUES ('s1', 'w1', 1.0, NULL, 1)",
            )
        }
    }

    private companion object {
        const val TEST_DB = "series-catalogue-migration-test"
    }
}
