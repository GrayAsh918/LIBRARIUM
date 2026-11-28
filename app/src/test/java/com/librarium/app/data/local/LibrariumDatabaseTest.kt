package com.librarium.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.database.LibrariumDatabase
import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.runBlocking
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
class LibrariumDatabaseTest {

    private lateinit var db: LibrariumDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LibrariumDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private fun work(id: String) = WorkEntity(
        id = id,
        title = "Книга $id",
        subtitle = null,
        description = null,
        publicationYear = null,
        languageCode = null,
        workType = WorkType.NOVEL,
        pageCount = null,
        sortTitle = "книга $id",
        coverId = null,
        createdAt = 0,
        updatedAt = 0,
    )

    @Test
    fun `work belongs to multiple series and collections without duplication`() = runBlocking {
        db.workDao().upsert(work("w1"))
        db.seriesDao().upsert(SeriesEntity("s1", "Амбер", null, null, 0, 0))
        db.seriesDao().upsert(SeriesEntity("s2", "Хроники", null, null, 0, 0))
        db.collectionDao().upsert(CollectionEntity("c1", "Амбер, том 1", null, null, null, null, null, null, 0, 0))
        db.collectionDao().upsert(CollectionEntity("c2", "Фэнтези", null, null, null, null, null, null, 0, 0))

        db.seriesWorkDao().upsert(SeriesWorkEntity("s1", "w1", 1.0, null, 0))
        db.seriesWorkDao().upsert(SeriesWorkEntity("s2", "w1", 2.0, null, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c1", "w1", 0, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c2", "w1", 0, 0))

        assertEquals(1, db.workDao().count())
        assertEquals(2, db.seriesWorkDao().getForWork("w1").size)
        assertEquals(2, db.collectionItemDao().getForWork("w1").size)
    }

    @Test
    fun `authors keep display order`() = runBlocking {
        db.workDao().upsert(work("w1"))
        db.authorDao().upsert(AuthorEntity("a1", "Первый Автор", "первый автор"))
        db.authorDao().upsert(AuthorEntity("a2", "Второй Автор", "второй автор"))
        db.workAuthorDao().upsert(WorkAuthorEntity("w1", "a1", 0))
        db.workAuthorDao().upsert(WorkAuthorEntity("w1", "a2", 1))

        assertEquals(listOf("Первый Автор", "Второй Автор"), db.authorDao().getAuthorNames("w1"))
        assertEquals(1, db.workDao().count())
    }

    @Test
    fun `collection membership is unique per work`() = runBlocking {
        db.workDao().upsert(work("w1"))
        db.collectionDao().upsert(CollectionEntity("c1", "Сборник", null, null, null, null, null, null, 0, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c1", "w1", 0, 0))
        var failed = false
        try {
            db.collectionItemDao().insert(CollectionItemEntity("c1", "w1", 1, 0))
        } catch (exception: SQLiteConstraintException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(1, db.collectionItemDao().getForCollection("c1").size)
    }

    @Test
    fun `collection items keep insertion order`() = runBlocking {
        listOf("w1", "w2", "w3").forEach { db.workDao().upsert(work(it)) }
        db.collectionDao().upsert(CollectionEntity("c1", "Сборник", null, null, null, null, null, null, 0, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c1", "w1", 0, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c1", "w2", 1, 0))
        db.collectionItemDao().upsert(CollectionItemEntity("c1", "w3", 2, 0))
        assertEquals(listOf("w1", "w2", "w3"), db.collectionItemDao().getForCollection("c1").map { it.workId })
    }
}
