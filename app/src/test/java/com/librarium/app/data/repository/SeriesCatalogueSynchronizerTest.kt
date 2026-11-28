package com.librarium.app.data.repository

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.WorkEntity
import com.librarium.app.data.remote.FakeTimeProvider
import com.librarium.app.data.remote.FantLabCycleItem
import com.librarium.app.data.remote.FantLabCycleResult
import com.librarium.app.data.remote.SeriesCatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.model.WorkType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SeriesCatalogueSynchronizerTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private lateinit var server: MockWebServer

    @Before
    fun setUpServer() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun stopServer() {
        server.shutdown()
    }

    private class FakeSource(var result: FantLabCycleResult?) : SeriesCatalogueSource {
        var calls = 0
        override suspend fun fetchCycle(cycleId: Int): FantLabCycleResult? {
            calls++
            return result
        }
    }

    private fun createSeries(): String = runBlocking {
        db.seriesDao().upsert(
            SeriesEntity(
                id = "s1", name = "Хроники Амбера", description = null, coverId = null,
                createdAt = 1, updatedAt = 1, provider = ExternalProvider.FANTLAB,
                externalId = "series:72",
            ),
        )
        "s1"
    }

    private fun synchronizer(source: SeriesCatalogueSource) = SeriesCatalogueSynchronizer(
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

    private fun item(id: Int, title: String, position: Int, cover: String? = null) = FantLabCycleItem(
        externalId = "work:$id",
        title = title,
        originalTitle = null,
        altTitles = emptyList(),
        authors = "Роджер Желязны",
        position = position,
        year = 1970,
        description = null,
        coverUrl = cover,
        status = SeriesCatalogueStatus.AVAILABLE,
    )

    private fun result(items: List<FantLabCycleItem>, complete: Boolean = true) = FantLabCycleResult(
        cycleId = 72,
        title = "Хроники Амбера",
        originalTitle = "The Chronicles of Amber",
        authors = "Роджер Желязны",
        items = items,
        complete = complete,
    )

    @Test
    fun `full composition is stored independently and existing work is linked`() = runBlocking {
        val seriesId = createSeries()
        db.workDao().upsert(
            WorkEntity(
                id = "w1", title = "Девять принцев Амбера", subtitle = null, description = null,
                publicationYear = 1970, languageCode = "ru", workType = WorkType.NOVEL,
                pageCount = 320, sortTitle = "девять", coverId = null, createdAt = 1, updatedAt = 1,
            ),
        )
        db.externalReferenceDao().upsert(
            ExternalReferenceEntity(
                provider = ExternalProvider.FANTLAB, externalId = "work:18", id = "r1",
                workId = "w1", editionId = null, externalUrl = null, lastFetchedAt = 1,
            ),
        )
        val source = FakeSource(result(listOf(item(18, "Девять принцев Амбера", 1), item(22, "Ружья Авалона", 2))))
        synchronizer(source).sync(seriesId, 72)

        val items = db.seriesCatalogueItemDao().getForSeries(seriesId)
        assertEquals(2, items.size)
        assertEquals(listOf(1.0, 2.0), items.map { it.position })
        assertEquals("w1", items.first { it.externalId == "work:18" }.workId)
        assertNull(items.first { it.externalId == "work:22" }.workId)
        assertEquals(1, db.workDao().getAll().size)
        assertEquals(SeriesSyncStatus.COMPLETE, db.seriesDao().getById(seriesId)?.syncStatus)
        assertEquals(1, db.seriesWorkDao().getForSeries(seriesId).size)
    }

    @Test
    fun `partial refresh keeps old items and marks series partial`() = runBlocking {
        val seriesId = createSeries()
        val source = FakeSource(result(listOf(item(18, "Девять принцев", 1), item(22, "Ружья Авалона", 2))))
        synchronizer(source).sync(seriesId, 72)

        source.result = result(listOf(item(18, "Девять принцев", 1)), complete = false)
        synchronizer(source).sync(seriesId, 72)

        assertEquals(2, db.seriesCatalogueItemDao().getForSeries(seriesId).size)
        assertEquals(SeriesSyncStatus.PARTIAL, db.seriesDao().getById(seriesId)?.syncStatus)
    }

    @Test
    fun `cycle failure preserves existing items and marks failed`() = runBlocking {
        val seriesId = createSeries()
        val source = FakeSource(result(listOf(item(18, "Девять принцев", 1))))
        synchronizer(source).sync(seriesId, 72)

        source.result = null
        synchronizer(source).sync(seriesId, 72)

        assertEquals(1, db.seriesCatalogueItemDao().getForSeries(seriesId).size)
        assertEquals(SeriesSyncStatus.FAILED, db.seriesDao().getById(seriesId)?.syncStatus)
    }


    @Test
    fun `repeated synchronization updates without duplicates`() = runBlocking {
        val seriesId = createSeries()
        val source = FakeSource(result(listOf(item(18, "Девять принцев", 1), item(22, "Ружья Авалона", 2))))
        val synchronizer = synchronizer(source)
        synchronizer.sync(seriesId, 72)
        source.result = result(listOf(item(18, "Девять принцев Амбера", 1), item(22, "Ружья Авалона", 2)))
        synchronizer.sync(seriesId, 72)

        val items = db.seriesCatalogueItemDao().getForSeries(seriesId)
        assertEquals(2, items.size)
        assertEquals("Девять принцев Амбера", items.first().title)
        assertEquals(2, source.calls)
    }

    @Test
    fun `cover is downloaded to a local cover`() = runBlocking {
        val seriesId = createSeries()
        val png = ByteArrayOutputStream().use { out ->
            Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody(okio.Buffer().write(png)),
        )
        val source = FakeSource(
            result(listOf(item(18, "Девять принцев", 1, server.url("/cover.png").toString()))),
        )
        synchronizer(source).sync(seriesId, 72)

        val item = db.seriesCatalogueItemDao().getForSeries(seriesId).single()
        assertTrue(item.coverId != null)
        assertTrue(db.coverDao().getAll().isNotEmpty())
    }

    @Test
    fun `sync preserves custom order and does not restore a removed item`() = runBlocking {
        val seriesId = createSeries()
        val source = FakeSource(
            result(listOf(item(18, "Девять принцев", 1), item(22, "Ружья Авалона", 2))),
        )
        synchronizer(source).sync(seriesId, 72)

        val initial = db.seriesCatalogueItemDao().getForSeries(seriesId)
        val removed = initial.first { it.externalId == "work:18" }
        val kept = initial.first { it.externalId == "work:22" }
        db.seriesCatalogueItemDao().upsert(
            removed.copy(status = SeriesCatalogueStatus.MISSING, position = 9.0),
        )
        db.seriesCatalogueItemDao().upsert(kept.copy(position = 5.0))

        synchronizer(source).sync(seriesId, 72)

        val after = db.seriesCatalogueItemDao().getForSeries(seriesId)
        assertEquals(SeriesCatalogueStatus.MISSING, after.first { it.id == removed.id }.status)
        assertEquals(9.0, after.first { it.id == removed.id }.position)
        assertEquals(5.0, after.first { it.id == kept.id }.position)
    }

    @Test
    fun `cancellation is propagated`() = runBlocking {
        val seriesId = createSeries()
        val source = object : SeriesCatalogueSource {
            override suspend fun fetchCycle(cycleId: Int): FantLabCycleResult? {
                throw CancellationException("cancelled")
            }
        }
        var cancelled = false
        try {
            synchronizer(source).sync(seriesId, 72)
        } catch (expected: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }
}

