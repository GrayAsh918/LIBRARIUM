package com.librarium.app.data.remote

import com.librarium.app.domain.catalogue.SearchProviderStatus
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OpenLibraryProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: OpenLibraryProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        provider = OpenLibraryProvider(
            client = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true },
            baseUrl = server.url("/").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `success response is normalized`() = kotlinx.coroutines.runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"numFound":2,"start":0,"docs":[{
                "key":"/works/OL1W","title":"Dune","author_name":["Frank Herbert"],
                "first_publish_year":1965,"isbn":["9780441013593","0441013597"],
                "cover_i":123,"language":["eng"],"number_of_pages_median":412,
                "publisher":["Chilton"]}]}
                """.trimIndent(),
            ).addHeader("Content-Type", "application/json"),
        )
        val outcome = provider.search("Dune", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        assertTrue(outcome.hasMore)
        val book = outcome.books.single()
        assertEquals("Dune", book.title)
        assertEquals(listOf("Frank Herbert"), book.authors)
        assertEquals(1965, book.publishedYear)
        assertEquals("9780441013593", book.isbn13)
        assertEquals("0441013597", book.isbn10)
        assertEquals("en", book.languageCode)
        assertEquals("https://covers.openlibrary.org/b/id/123-L.jpg", book.coverUrl)
        assertEquals("https://openlibrary.org/works/OL1W", book.sources.single().url)
    }

    @Test
    fun `empty docs is EMPTY`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"numFound":0,"start":0,"docs":[]}"""))
        assertEquals(SearchProviderStatus.EMPTY, provider.search("ничего", 0).status)
    }

    @Test
    fun `http errors map to provider states`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(SearchProviderStatus.RATE_LIMITED, provider.search("Dune", 0).status)
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
    }

    @Test
    fun `invalid json is UNAVAILABLE`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("not json"))
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
    }

    @Test
    fun `pagination uses one-based page and no more results when start plus docs reaches numFound`() =
        kotlinx.coroutines.runBlocking {
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"numFound":1,"start":0,"docs":[{"key":"/works/OL1W","title":"Dune"}]}""",
                ),
            )
            val outcome = provider.search("Dune", 0)
            assertEquals(false, outcome.hasMore)
            val request = server.takeRequest()
            assertTrue(request.path.orEmpty().contains("page=1"))
            assertTrue(request.path.orEmpty().contains("limit=20"))
        }
}
