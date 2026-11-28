package com.librarium.app.data.remote

import com.librarium.app.data.local.DatabaseTestBase
import com.librarium.app.data.repository.CatalogueCache
import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SearchCoordinatorCacheTest : DatabaseTestBase() {

    private val time = FakeTimeProvider()
    private val network = FakeNetworkStatus()
    private val diagnostics = RecordingDiagnostics()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val cache by lazy { CatalogueCache(db.catalogueCacheDao(), json, time) }

    private fun coordinator(vararg providers: FakeBookProvider): SearchCoordinator =
        SearchCoordinator(providers.toList(), cache, network, diagnostics, time)

    @Test
    fun `offline search returns fresh cached results without network calls`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        coordinator(provider).search("Dune").toList()
        assertEquals(1, provider.calls)

        network.online = false
        val final = coordinator(provider).search("Dune").toList().last()
        assertTrue(final.offline)
        assertTrue(final.fromCache)
        assertEquals(1, final.books.size)
        assertEquals(1, provider.calls)
    }

    @Test
    fun `provider failure falls back to fresh cache`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        coordinator(provider).search("Dune").toList()

        val failing = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(failureOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        val final = coordinator(failing).search("Dune").toList().last()
        assertEquals(1, final.books.size)
        assertEquals(SearchProviderStatus.UNAVAILABLE, final.providers.single().status)
        assertTrue(final.providers.single().fromCache)
    }

    @Test
    fun `failure is not cached as an empty result`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(failureOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        coordinator(provider).search("Dune").toList()

        network.online = false
        val final = coordinator(provider).search("Dune").toList().last()
        assertTrue(final.books.isEmpty())
        assertTrue(final.allProvidersUnavailable)
        assertFalse(final.providers.any { it.fromCache })
    }

    @Test
    fun `stale cache older than seven days is ignored online`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY)),
        )
        coordinator(provider).search("Dune").toList()

        time.advanceDays(8)
        val emptyProvider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(ProviderSearchOutcome(ExternalProvider.OPEN_LIBRARY, SearchProviderStatus.EMPTY)),
        )
        val final = coordinator(emptyProvider).search("Dune").toList().last()
        assertTrue(final.books.isEmpty())
        assertEquals(SearchProviderStatus.EMPTY, final.providers.single().status)
        assertFalse(final.fromCache)
    }

    @Test
    fun `collector cancellation is propagated without crashing`() = runTest {
        val provider = FakeBookProvider(
            ExternalProvider.OPEN_LIBRARY,
            listOf(successOutcome(ExternalProvider.OPEN_LIBRARY)),
            responseDelayMillis = 10_000,
        )
        val result = withTimeoutOrNull(100) {
            coordinator(provider).search("Dune").toList()
        }
        assertNull(result)
    }

    @Test
    fun `empty cache and no providers yields empty snapshot`() = runTest {
        val final = coordinator().search("Dune").toList().last()
        assertTrue(final.books.isEmpty())
        assertTrue(final.isComplete)
        assertFalse(final.allProvidersUnavailable)
    }
}
