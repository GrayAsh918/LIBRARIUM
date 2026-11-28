package com.librarium.app.data.repository

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.remote.FakeTimeProvider
import com.librarium.app.data.remote.FantLabCycleResult
import com.librarium.app.data.remote.SeriesCatalogueSource
import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.WorkType
import com.librarium.app.domain.repository.CatalogueRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
class SeriesRepositoryTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()

    private class FakeCatalogueRepository(var nextWorkId: String = "w2") : CatalogueRepository {
        override fun search(query: String, page: Int): Flow<CatalogueSearchSnapshot> = flowOf()
        override suspend fun importBook(book: CatalogueBook): String = nextWorkId
    }

    private fun repository(): SeriesRepositoryImpl {
        val store = LibraryDataStore(
            workDao = db.workDao(),
            authorDao = db.authorDao(),
            workAuthorDao = db.workAuthorDao(),
            seriesDao = db.seriesDao(),
            seriesWorkDao = db.seriesWorkDao(),
            seriesCatalogueItemDao = db.seriesCatalogueItemDao(),
            collectionDao = db.collectionDao(),
            collectionItemDao = db.collectionItemDao(),
            readingRecordDao = db.readingRecordDao(),
            readingSessionDao = db.readingSessionDao(),
            editionDao = db.editionDao(),
            coverDao = db.coverDao(),
        )
        val source = object : SeriesCatalogueSource {
            override suspend fun fetchCycle(cycleId: Int): FantLabCycleResult? = null
        }
        val synchronizer = SeriesCatalogueSynchronizer(
            db = db,
            seriesDao = db.seriesDao(),
            seriesWorkDao = db.seriesWorkDao(),
            catalogueItemDao = db.seriesCatalogueItemDao(),
            externalReferenceDao = db.externalReferenceDao(),
            workDao = db.workDao(),
            coverDao = db.coverDao(),
            coverStorage = CoverStorage(ApplicationProvider.getApplicationContext()),
            source = source,
            client = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true },
            time = time,
        )
        return SeriesRepositoryImpl(
            db = db,
            seriesDao = db.seriesDao(),
            seriesWorkDao = db.seriesWorkDao(),
            catalogueItemDao = db.seriesCatalogueItemDao(),
            coverDao = db.coverDao(),
            coverStorage = CoverStorage(ApplicationProvider.getApplicationContext()),
            dataStore = store,
            catalogueRepository = FakeCatalogueRepository(),
            synchronizer = synchronizer,
            json = Json { ignoreUnknownKeys = true },
            time = time,
        )
    }

    private fun work(id: String, title: String): WorkEntity = WorkEntity(
        id = id, title = title, subtitle = null, description = null, publicationYear = 1970,
        languageCode = "ru", workType = WorkType.NOVEL, pageCount = 300, sortTitle = title,
        coverId = null, createdAt = 1, updatedAt = 1,
    )

    @Test
    fun `catalogue items show linked work and unlinked item`() = runBlocking {
        db.coverDao().upsert(
            com.librarium.app.data.local.entity.CoverEntity(
                id = "c1", relativePath = "covers/c1.jpg", thumbnailRelativePath = null,
                mimeType = "image/jpeg", width = 100, height = 150, sha256 = "x",
                sourceProvider = "FANTLAB", sourceUrl = null, createdAt = 1,
            ),
        )
        db.workDao().upsert(work("w1", "Девять принцев Амбера").copy(coverId = "c1"))
        db.workDao().upsert(work("w2", "Ружья Авалона"))
        db.seriesDao().upsert(
            SeriesEntity(
                id = "s1", name = "Хроники Амбера", description = null, coverId = null,
                createdAt = 1, updatedAt = 1, provider = ExternalProvider.FANTLAB,
                externalId = "series:72",
            ),
        )
        db.seriesWorkDao().upsert(SeriesWorkEntity("s1", "w1", 1.0, null, 1))
        db.seriesCatalogueItemDao().upsert(
            SeriesCatalogueItemEntity(
                id = "i1", seriesId = "s1", provider = ExternalProvider.FANTLAB,
                externalId = "work:18", title = "Стороннее название", authors = "Роджер Желязны",
                position = 1.0, positionLabel = "1", year = 1970, workId = "w1",
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 1,
            ),
        )
        db.seriesCatalogueItemDao().upsert(
            SeriesCatalogueItemEntity(
                id = "i2", seriesId = "s1", provider = ExternalProvider.FANTLAB,
                externalId = "work:22", title = "Ружья Авалона", authors = "Роджер Желязны",
                position = 2.0, positionLabel = "2", year = 1972,
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 1,
            ),
        )

        val details = requireNotNull(repository().observeDetails("s1").first())
        assertEquals(2, details.catalogueItems.size)
        assertEquals("Девять принцев Амбера", details.catalogueItems[0].title)
        assertEquals("w1", details.catalogueItems[0].workId)
        assertTrue(details.catalogueItems[0].inLibrary)
        assertNotNull(details.catalogueItems[0].cover)
        assertTrue(!details.catalogueItems[1].inLibrary)
        assertEquals(1, details.inLibraryWorks)
        assertEquals(2, details.totalWorks)
    }

    @Test
    fun `import catalogue item links existing item and creates no duplicate`() = runBlocking {
        db.workDao().upsert(work("w2", "Ружья Авалона"))
        db.seriesDao().upsert(
            SeriesEntity(
                id = "s1", name = "Хроники Амбера", description = null, coverId = null,
                createdAt = 1, updatedAt = 1, provider = ExternalProvider.FANTLAB,
                externalId = "series:72",
            ),
        )
        db.seriesCatalogueItemDao().upsert(
            SeriesCatalogueItemEntity(
                id = "i2", seriesId = "s1", provider = ExternalProvider.FANTLAB,
                externalId = "work:22", title = "Ружья Авалона", authors = "Роджер Желязны",
                position = 2.0, positionLabel = "2", year = 1972,
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 1,
            ),
        )
        val repository = repository()

        val workId = repository.importCatalogueItem("s1", "i2")
        val second = repository.importCatalogueItem("s1", "i2")

        assertEquals("w2", workId)
        assertEquals(workId, second)
        assertEquals("w2", db.seriesCatalogueItemDao().getById("i2")?.workId)
        assertEquals(1, db.seriesWorkDao().getForSeries("s1").size)
        assertEquals(1, db.seriesCatalogueItemDao().getForSeries("s1").size)
    }

    @Test
    fun `catalogue cover is not removed as unreferenced`() = runBlocking {
        db.coverDao().upsert(
            com.librarium.app.data.local.entity.CoverEntity(
                id = "c2", relativePath = "covers/c2.jpg", thumbnailRelativePath = null,
                mimeType = "image/jpeg", width = 100, height = 150, sha256 = "y",
                sourceProvider = "FANTLAB", sourceUrl = null, createdAt = 1,
            ),
        )
        db.seriesDao().upsert(
            SeriesEntity(
                id = "s1", name = "Цикл", description = null, coverId = null,
                createdAt = 1, updatedAt = 1, provider = ExternalProvider.FANTLAB,
                externalId = "series:72",
            ),
        )
        db.seriesCatalogueItemDao().upsert(
            SeriesCatalogueItemEntity(
                id = "i1", seriesId = "s1", provider = ExternalProvider.FANTLAB,
                externalId = "work:18", title = "Книга", authors = "Автор", coverId = "c2",
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 1,
            ),
        )
        db.coverDao().deleteUnreferenced()
        assertNotNull(db.coverDao().getById("c2"))
    }

    @Test
    fun `manual catalogue work can be added and removed without deleting the library work`() = runBlocking {
        db.seriesDao().upsert(SeriesEntity("s1", "Цикл", null, null, 1, 1))
        db.workDao().upsert(work("w1", "Книга"))
        val repository = repository()

        repository.addCatalogueWork("s1", "w1")
        val added = requireNotNull(repository.observeDetails("s1").first())
        val item = added.catalogueItems.single()
        assertEquals("w1", item.workId)
        assertEquals("s1", item.seriesId)

        repository.removeCatalogueItem("s1", item.id)
        val removed = requireNotNull(repository.observeDetails("s1").first())
        assertTrue(removed.catalogueItems.isEmpty())
        assertNotNull(db.workDao().getById("w1"))
    }

    @Test
    fun `catalogue reorder survives repository recreation`() = runBlocking {
        db.seriesDao().upsert(SeriesEntity("s1", "Цикл", null, null, 1, 1))
        db.workDao().upsert(work("w1", "Первая"))
        db.workDao().upsert(work("w2", "Вторая"))
        val repository = repository()
        repository.addCatalogueWork("s1", "w1")
        repository.addCatalogueWork("s1", "w2")

        val firstItems = requireNotNull(repository.observeDetails("s1").first()).catalogueItems
        repository.reorderCatalogue("s1", firstItems.reversed().map { it.id })

        val recreated = repository()
        val reordered = requireNotNull(recreated.observeDetails("s1").first()).catalogueItems
        assertEquals(listOf("Вторая", "Первая"), reordered.map { it.title })
        assertEquals(listOf(1.0, 2.0), reordered.map { it.position })
    }

    @Test
    fun `existing series keeps working with synthetic local item`() = runBlocking {
        db.seriesDao().upsert(SeriesEntity("legacy", "Старый цикл", null, null, 1, 1))
        db.workDao().upsert(work("w1", "Книга"))
        db.seriesWorkDao().upsert(SeriesWorkEntity("legacy", "w1", 1.0, null, 1))
        val details = requireNotNull(repository().observeDetails("legacy").first())
        assertEquals(1, details.members.size)
        assertEquals(1, details.catalogueItems.size)
        assertEquals("local:legacy:w1", details.catalogueItems.single().id)
        assertNotNull(details.members.single().work)
    }

    @Test
    fun `import rejects catalogue item that belongs to another series`() = runBlocking {
        db.seriesDao().upsert(SeriesEntity("s1", "Цикл 1", null, null, 1, 1))
        db.seriesDao().upsert(SeriesEntity("s2", "Цикл 2", null, null, 1, 1))
        db.seriesCatalogueItemDao().upsert(
            SeriesCatalogueItemEntity(
                id = "i2", seriesId = "s2", provider = ExternalProvider.FANTLAB,
                externalId = "work:22", title = "Ружья Авалона", authors = "Роджер Желязны",
                status = SeriesCatalogueStatus.AVAILABLE, lastUpdatedAt = 1,
            ),
        )

        var error: DomainError? = null
        try {
            repository().importCatalogueItem("s1", "i2")
        } catch (exception: DomainException) {
            error = exception.error
        }

        assertEquals(DomainError.GROUP_NOT_FOUND, error)
        assertEquals(null, db.seriesCatalogueItemDao().getById("i2")?.workId)
        assertEquals(0, db.workDao().getAll().size)
    }
}

