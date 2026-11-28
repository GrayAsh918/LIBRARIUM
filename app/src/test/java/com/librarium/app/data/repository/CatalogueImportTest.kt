package com.librarium.app.data.repository

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.diagnostics.CatalogueDiagnostics
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.core.network.NetworkStatus
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.remote.FakeTimeProvider
import com.librarium.app.data.remote.SearchCoordinator
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.Author
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueEdition
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.Cover
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.Work
import com.librarium.app.domain.model.WorkDetails
import com.librarium.app.domain.model.WorkDraft
import com.librarium.app.domain.model.WorkSummary
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.WorkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CatalogueImportTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()

    private class FakeWorkRepository(
        private val persistence: WorkPersistence,
    ) : WorkRepository {
        override fun observeLibrary(): Flow<List<WorkSummary>> = flowOf(emptyList())
        override fun observeWorkDetails(workId: String): Flow<WorkDetails?> = flowOf(null)
        override fun observeWorkSummariesByIds(workIds: Flow<List<String>>): Flow<List<WorkSummary>> = flowOf(emptyList())
        override suspend fun getWork(workId: String): Work? = null
        override suspend fun getAllWorks(): List<Work> = emptyList()
        override suspend fun saveWork(draft: WorkDraft): String = persistence.save(draft)
        override suspend fun deleteWork(workId: String) = Unit
        override fun observeAuthors(): Flow<List<Author>> = flowOf(emptyList())
        override suspend fun getCover(id: String): Cover? = null
    }

    private fun repository(workRepository: WorkRepository): CatalogueRepositoryImpl {
        val cache = CatalogueCache(db.catalogueCacheDao(), Json { ignoreUnknownKeys = true }, time)
        val coordinator = SearchCoordinator(
            providers = emptyList(),
            cache = cache,
            networkStatus = object : NetworkStatus {
                override fun isOnline(): Boolean = true
            },
            diagnostics = object : CatalogueDiagnostics {
                override fun providerResult(
                    provider: ExternalProvider,
                    status: SearchProviderStatus,
                    httpCode: Int?,
                    message: String?,
                ) = Unit
            },
            time = time,
        )
        return CatalogueRepositoryImpl(
            coordinator = coordinator,
            workRepository = workRepository,
            coverStorage = CoverStorage(ApplicationProvider.getApplicationContext()),
            client = OkHttpClient(),
            db = db,
            editionDao = db.editionDao(),
            externalReferenceDao = db.externalReferenceDao(),
            seriesDao = db.seriesDao(),
            seriesWorkDao = db.seriesWorkDao(),
            time = time,
        )
    }

    private val fantLabBook = CatalogueBook(
        provider = ExternalProvider.FANTLAB,
        externalId = "work:197819",
        title = "Страж",
        subtitle = null,
        authors = listOf("Алексей Пехов", "Елена Бычкова"),
        description = null,
        publishedYear = 2010,
        languageCode = "ru",
        pageCount = 416,
        publisher = "Альфа-книга",
        isbn10 = null,
        isbn13 = "9785992205916",
        coverUrl = null,
        sources = listOf(
            CatalogueSource(ExternalProvider.FANTLAB, "work:197819", "https://fantlab.ru/work197819"),
        ),
        workType = WorkType.NOVEL,
        editions = listOf(
            CatalogueEdition(
                provider = ExternalProvider.FANTLAB,
                externalId = "edition:45264",
                title = "Страж",
                publisher = "Альфа-книга",
                year = 2010,
                isbn13 = "9785992205916",
                pageCount = 416,
                languageCode = "ru",
                sourceUrl = "https://fantlab.ru/edition45264",
            ),
            CatalogueEdition(
                provider = ExternalProvider.FANTLAB,
                externalId = "edition:53686",
                title = "Страж",
                publisher = "Альфа-книга",
                year = 2011,
                isbn13 = "9785992207798",
                pageCount = 416,
                languageCode = "ru",
                sourceUrl = "https://fantlab.ru/edition53686",
            ),
        ),
        seriesTitle = "Страж",
        seriesExternalId = "series:204782",
        seriesPosition = 1,
    )

    private val catalogueBook = CatalogueBook(
        provider = ExternalProvider.OPEN_LIBRARY,
        externalId = "/works/OL1W",
        title = "Дюна",
        subtitle = null,
        authors = listOf("Фрэнк Герберт"),
        description = null,
        publishedYear = 1965,
        languageCode = "ru",
        pageCount = 412,
        publisher = "АСТ",
        isbn10 = null,
        isbn13 = "9785170000000",
        coverUrl = null,
        sources = listOf(
            CatalogueSource(ExternalProvider.OPEN_LIBRARY, "/works/OL1W"),
            CatalogueSource(ExternalProvider.WIKIDATA, "Q190192", "https://www.wikidata.org/wiki/Q190192"),
        ),
    )

    @Test
    fun `import creates work edition and all external references`() = runBlocking {
        val persistence = WorkPersistence(
            db, db.workDao(), db.authorDao(), db.workAuthorDao(), db.coverDao(),
            CoverStorage(ApplicationProvider.getApplicationContext()), time,
        )
        val repository = repository(FakeWorkRepository(persistence))

        val workId = repository.importBook(catalogueBook)

        val work = requireNotNull(db.workDao().getById(workId))
        assertEquals("Дюна", work.title)
        assertEquals(WorkType.OTHER, work.workType)
        val editions = db.editionDao().getForWork(workId)
        assertEquals(1, editions.size)
        assertEquals("9785170000000", editions.single().isbn13)
        assertEquals("АСТ", editions.single().publisher)
        assertEquals(412, editions.single().pageCount)
        assertNotNull(editions.single().id)

        val references = db.externalReferenceDao().getAll().filter { it.workId == workId }
        assertEquals(2, references.size)
        assertTrue(references.any { it.provider == ExternalProvider.WIKIDATA && it.externalId == "Q190192" })
    }

    @Test
    fun `importing the same isbn does not duplicate work edition or references`() = runBlocking {
        val persistence = WorkPersistence(
            db, db.workDao(), db.authorDao(), db.workAuthorDao(), db.coverDao(),
            CoverStorage(ApplicationProvider.getApplicationContext()), time,
        )
        val repository = repository(FakeWorkRepository(persistence))

        val first = repository.importBook(catalogueBook)
        val second = repository.importBook(catalogueBook)

        assertEquals(first, second)
        assertEquals(1, db.workDao().getAll().size)
        assertEquals(1, db.editionDao().getForWork(first).size)
        assertEquals(2, db.externalReferenceDao().getAll().count { it.workId == first })
    }

    @Test
    fun `fantlab import stores multiple editions series and references`() = runBlocking {
        val persistence = WorkPersistence(
            db, db.workDao(), db.authorDao(), db.workAuthorDao(), db.coverDao(),
            CoverStorage(ApplicationProvider.getApplicationContext()), time,
        )
        val repository = repository(FakeWorkRepository(persistence))

        val workId = repository.importBook(fantLabBook)

        val work = requireNotNull(db.workDao().getById(workId))
        assertEquals("Страж", work.title)
        assertEquals(WorkType.NOVEL, work.workType)
        val editions = db.editionDao().getForWork(workId)
        assertEquals(2, editions.size)
        assertTrue(editions.any { it.isbn13 == "9785992205916" && it.publisher == "Альфа-книга" })
        assertTrue(editions.any { it.isbn13 == "9785992207798" })
        val references = db.externalReferenceDao().getAll().filter { it.workId == workId }
        assertTrue(references.any { it.provider == ExternalProvider.FANTLAB && it.externalId == "work:197819" })
        assertTrue(references.any { it.externalId == "edition:45264" && it.editionId != null })
        assertTrue(references.any { it.externalId == "edition:53686" && it.editionId != null })
        assertTrue(references.any { it.externalId == "series:204782" })
        val series = db.seriesDao().getAll()
        assertEquals(1, series.size)
        assertEquals("Страж", series.single().name)
        assertEquals(1, db.seriesWorkDao().getForWork(workId).size)
    }

    @Test
    fun `repeated fantlab import does not duplicate editions or series`() = runBlocking {
        val persistence = WorkPersistence(
            db, db.workDao(), db.authorDao(), db.workAuthorDao(), db.coverDao(),
            CoverStorage(ApplicationProvider.getApplicationContext()), time,
        )
        val repository = repository(FakeWorkRepository(persistence))

        val first = repository.importBook(fantLabBook)
        val second = repository.importBook(fantLabBook)

        assertEquals(first, second)
        assertEquals(1, db.workDao().getAll().size)
        assertEquals(2, db.editionDao().getForWork(first).size)
        assertEquals(1, db.seriesDao().getAll().size)
        assertEquals(1, db.seriesWorkDao().getForWork(first).size)
    }

    @Test
    fun `fantlab import merges into existing open library work by isbn and adds editions`() = runBlocking {
        val persistence = WorkPersistence(
            db, db.workDao(), db.authorDao(), db.workAuthorDao(), db.coverDao(),
            CoverStorage(ApplicationProvider.getApplicationContext()), time,
        )
        val repository = repository(FakeWorkRepository(persistence))

        val openLibrary = catalogueBook.copy(
            isbn13 = "9785992205916",
            title = "Страж",
            authors = listOf("Алексей Пехов"),
            publisher = "Альфа-книга",
            pageCount = 416,
        )
        val existing = repository.importBook(openLibrary)
        val merged = repository.importBook(fantLabBook)

        assertEquals(existing, merged)
        assertEquals(1, db.workDao().getAll().size)
        val editions = db.editionDao().getForWork(existing)
        assertTrue(editions.size >= 2)
        assertTrue(editions.any { it.isbn13 == "9785992207798" })
    }
}

