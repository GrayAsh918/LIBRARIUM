package com.librarium.app.data.repository

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.data.remote.FakeTimeProvider
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkTypePersistenceTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private val persistence by lazy {
        WorkPersistence(
            db = db,
            workDao = db.workDao(),
            authorDao = db.authorDao(),
            workAuthorDao = db.workAuthorDao(),
            coverDao = db.coverDao(),
            coverStorage = CoverStorage(ApplicationProvider.getApplicationContext()),
            time = time,
        )
    }

    @Test
    fun `manual default is novel`() {
        assertEquals(WorkType.NOVEL, WorkDraft(title = "Книга").workType)
    }

    @Test
    fun `selected type is saved and survives reopening`() = runBlocking {
        val id = persistence.save(
            WorkDraft(
                title = "Дюна",
                workType = WorkType.STORY_COLLECTION,
            ),
        )
        val stored = requireNotNull(db.workDao().getById(id))
        assertEquals(WorkType.STORY_COLLECTION, stored.workType)
        assertEquals(WorkType.STORY_COLLECTION, stored.toDomain().workType)
    }

    @Test
    fun `type can be changed on an existing work`() = runBlocking {
        val id = persistence.save(WorkDraft(title = "Дюна", workType = WorkType.NOVEL))
        persistence.save(WorkDraft(id = id, title = "Дюна", workType = WorkType.ESSAY))
        assertEquals(WorkType.ESSAY, requireNotNull(db.workDao().getById(id)).workType)
    }

    @Test
    fun `all supported types round-trip through Room`() = runBlocking {
        WorkType.entries.forEachIndexed { index, type ->
            val id = persistence.save(
                WorkDraft(
                    title = "Книга $index",
                    workType = type,
                ),
            )
            assertEquals(type, requireNotNull(db.workDao().getById(id)).workType)
        }
    }

    @Test
    fun `legacy stored value keeps its meaning`() = runBlocking {
        val id = persistence.save(WorkDraft(title = "Книга", workType = WorkType.POETRY))
        assertEquals(WorkType.POETRY, requireNotNull(db.workDao().getById(id)).workType)
    }

    @Test
    fun `unknown stored value falls back to other when read`() = runBlocking {
        val id = persistence.save(WorkDraft(title = "Книга", workType = WorkType.NOVEL))
        db.openHelper.writableDatabase.execSQL(
            "UPDATE works SET workType = 'UNKNOWN_FUTURE_TYPE' WHERE id = ?",
            arrayOf(id),
        )
        assertEquals(WorkType.OTHER, requireNotNull(db.workDao().getById(id)).workType)
    }
}
