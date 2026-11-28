package com.librarium.app.data.remote

import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.repository.CatalogueCache
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SearchCoordinatorTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private val network = FakeNetworkStatus()
    private val diagnostics = RecordingDiagnostics()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cache by lazy { CatalogueCache(db.catalogueCacheDao(), json, time) }

    private fun coordinator(vararg providers: FakeBookProvider): SearchCoordinator =
        SearchCoordinator(providers.toList(), cache, network, diagnostics, time)

    @Test
    fun `partial results are returned when one provider fails`() = runTest {
        val openLibrary = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        val google = FakeBookProvider(
            ExternalProvider.GOOGLE_BOOKS,
            listOf(failureOutcome(ExternalProvider.GOOGLE_BOOKS, SearchProviderStatus.RATE_LIMITED)),
        )
        val snapshots = coordinator(openLibrary, google).search("Dune").toList()
        val final = snapshots.last()
        assertEquals(1, final.books.size)
        assertTrue(final.isComplete)
        assertFalse(final.allProvidersUnavailable)
        assertEquals(
            SearchProviderStatus.SUCCESS,
            final.providers.first { it.provider == ExternalProvider.OPEN_LIBRARY }.status,
        )
        assertEquals(
            SearchProviderStatus.RATE_LIMITED,
            final.providers.first { it.provider == ExternalProvider.GOOGLE_BOOKS }.status,
        )
        assertTrue(snapshots.size > 1)
    }

    @Test
    fun `all unavailable providers produce an explicit all-unavailable state`() = runTest {
        val first = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(failureOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        val second = FakeBookProvider(
            ExternalProvider.WIKIDATA,
            listOf(failureOutcome(ExternalProvider.WIKIDATA, SearchProviderStatus.TIMEOUT)),
        )
        val final = coordinator(first, second).search("Dune").toList().last()
        assertTrue(final.books.isEmpty())
        assertTrue(final.allProvidersUnavailable)
        assertEquals(2, first.calls) // one transient retry
        assertEquals(2, second.calls)
    }

    @Test
    fun `rate limited provider is not retried`() = runTest {
        val google = FakeBookProvider(
            ExternalProvider.GOOGLE_BOOKS,
            listOf(failureOutcome(ExternalProvider.GOOGLE_BOOKS, SearchProviderStatus.RATE_LIMITED)),
        )
        val final = coordinator(google).search("Dune").toList().last()
        assertEquals(SearchProviderStatus.RATE_LIMITED, final.providers.single().status)
        assertEquals(1, google.calls)
    }

    @Test
    fun `transient failure is retried once and can succeed`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(
                failureOutcome(ExternalProvider.OPEN_LIBRARY),
                successOutcome(ExternalProvider.OPEN_LIBRARY),
            ),
        )
        val final = coordinator(provider).search("Dune").toList().last()
        assertEquals(SearchProviderStatus.SUCCESS, final.providers.single().status)
        assertEquals(2, provider.calls)
    }
}
