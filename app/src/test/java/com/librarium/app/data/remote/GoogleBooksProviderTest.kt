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

class GoogleBooksProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: GoogleBooksProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        provider = GoogleBooksProvider(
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
                {"totalItems":1,"items":[{"id":"vol1","volumeInfo":{
                "title":"Дюна","authors":["Фрэнк Герберт"],"publishedDate":"1965-08-01",
                "language":"ru","publisher":"АСТ","pageCount":512,
                "industryIdentifiers":[{"type":"ISBN_13","identifier":"978-5-17-000000-0"},
                {"type":"ISBN_10","identifier":"5170000000"}],
                "imageLinks":{"thumbnail":"http://books.google.com/books/content?id=vol1&edge=curl"}}}]}
                """.trimIndent(),
            ).addHeader("Content-Type", "application/json"),
        )
        val outcome = provider.search("Дюна", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        val book = outcome.books.single()
        assertEquals("Дюна", book.title)
        assertEquals(listOf("Фрэнк Герберт"), book.authors)
        assertEquals(1965, book.publishedYear)
        assertEquals("9785170000000", book.isbn13)
        assertEquals("5170000000", book.isbn10)
        assertEquals("512", book.pageCount.toString())
        assertTrue(book.coverUrl!!.startsWith("https://"))
        assertTrue(book.coverUrl!!.contains("id=vol1"))
    }

    @Test
    fun `empty response is EMPTY not failure`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"totalItems":0,"items":[]}"""))
        assertEquals(SearchProviderStatus.EMPTY, provider.search("none", 0).status)
    }

    @Test
    fun `quota error is RATE_LIMITED`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"code":429}}"""))
        val outcome = provider.search("Dune", 0)
        assertEquals(SearchProviderStatus.RATE_LIMITED, outcome.status)
        assertEquals(429, outcome.httpCode)
    }

    @Test
    fun `not found and server errors are UNAVAILABLE`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
    }

    @Test
    fun `invalid json is UNAVAILABLE`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"broken":"""))
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
    }

    @Test
    fun `page is translated to startIndex`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"totalItems":100,"items":[]}"""))
        provider.search("Dune", 2)
        val path = server.takeRequest().path.orEmpty()
        assertTrue(path.contains("startIndex=40"))
    }
}
