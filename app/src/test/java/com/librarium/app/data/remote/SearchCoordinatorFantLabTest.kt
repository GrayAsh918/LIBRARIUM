package com.librarium.app.data.remote

import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.repository.CatalogueCache
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.CatalogueEdition
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SearchCoordinatorFantLabTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private val network = FakeNetworkStatus()
    private val diagnostics = RecordingDiagnostics()
    private val cache by lazy {
        CatalogueCache(db.catalogueCacheDao(), Json { ignoreUnknownKeys = true }, time)
    }

    private fun coordinator(vararg providers: FakeBookProvider) =
        SearchCoordinator(providers.toList(), cache, network, diagnostics, time)

    private fun fantLabBook(isbn: String, editionId: String) = sampleBook(
        provider = ExternalProvider.FANTLAB,
        id = "work:197819",
        title = "Страж",
        author = "Алексей Пехов",
        isbn13 = isbn,
    ).copy(
        originalTitle = null,
        editions = listOf(
            CatalogueEdition(
                provider = ExternalProvider.FANTLAB,
                externalId = editionId,
                title = "Страж",
                isbn13 = isbn,
                languageCode = "ru",
            ),
        ),
    )

    private fun openLibraryBook(isbn: String) = sampleBook(
        provider = ExternalProvider.OPEN_LIBRARY,
        id = "OL1W",
        title = "Страж",
        author = "Алексей Пехов",
        isbn13 = isbn,
    ).copy(
        editions = listOf(
            CatalogueEdition(
                provider = ExternalProvider.OPEN_LIBRARY,
                title = "Страж",
                isbn13 = isbn,
            ),
        ),
    )

    @Test
    fun `fantlab results survive when other providers are empty`() = runTest {
        val fantLab = FakeBookProvider(
            ExternalProvider.FANTLAB,
            listOf(successOutcome(ExternalProvider.FANTLAB, listOf(fantLabBook("9785992205916", "edition:45264")))),
        )
        val openLibrary = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(ProviderSearchOutcome(ExternalProvider.OPEN_LIBRARY, SearchProviderStatus.EMPTY)),
        )
        val final = coordinator(fantLab, openLibrary).search("Страж Пехов").toList().last()
        assertEquals(1, final.books.size)
        assertEquals("Страж", final.books.single().title)
        assertEquals(
            SearchProviderStatus.SUCCESS,
            final.providers.first { it.provider == ExternalProvider.FANTLAB }.status,
        )
    }

    @Test
    fun `open library keeps working when fantlab is unavailable`() = runTest {
        val fantLab = FakeBookProvider(
            ExternalProvider.FANTLAB,
            listOf(failureOutcome(ExternalProvider.FANTLAB)),
        )
        val openLibrary = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY, listOf(openLibraryBook("9785992205916")))),
        )
        val final = coordinator(fantLab, openLibrary).search("Страж").toList().last()
        assertEquals(1, final.books.size)
        assertEquals(
            SearchProviderStatus.UNAVAILABLE,
            final.providers.first { it.provider == ExternalProvider.FANTLAB }.status,
        )
    }

    @Test
    fun `fantlab and open library editions of one work are merged into one card`() = runTest {
        val fantLab = FakeBookProvider(
            ExternalProvider.FANTLAB,
            listOf(successOutcome(ExternalProvider.FANTLAB, listOf(fantLabBook("9785992205916", "edition:45264")))),
        )
        val openLibrary = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY, listOf(openLibraryBook("9785992207798")))),
        )
        val final = coordinator(fantLab, openLibrary).search("Страж").toList().last()
        assertEquals(1, final.books.size)
        val book = final.books.single()
        assertEquals(2, book.allEditions().size)
        assertTrue(book.allEditions().any { it.isbn13 == "9785992205916" })
        assertTrue(book.allEditions().any { it.isbn13 == "9785992207798" })
        assertEquals(2, book.allSources().size)
    }
}
