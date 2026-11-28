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

class WikidataProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: WikidataProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val base = server.url("/").toString()
        provider = WikidataProvider(
            client = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true },
            wikipediaBaseUrl = base,
            wikidataBaseUrl = base,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun wikipedia(qid: String = "Q190192") = MockResponse().setResponseCode(200).setBody(
        """{"query":{"pages":[{"title":"Dune (novel)","pageprops":{"wikibase_item":"$qid"}}]}}""",
    )

    private fun entities(type: String = "Q7725634") = MockResponse().setResponseCode(200).setBody(
        """
        {"entities":{"Q190192":{
        "labels":{"ru":{"value":"Дюна"},"en":{"value":"Dune"}},
        "descriptions":{"ru":{"value":"роман Фрэнка Герберта"}},
        "claims":{
          "P31":[{"mainsnak":{"datavalue":{"value":{"id":"$type"}}}}],
          "P50":[{"mainsnak":{"datavalue":{"value":{"id":"Q7934"}}}}],
          "P577":[{"mainsnak":{"datavalue":{"value":{"time":"+1965-00-00T00:00:00Z"}}}}],
          "P212":[{"mainsnak":{"datavalue":{"value":"9780441013593"}}}],
          "P957":[{"mainsnak":{"datavalue":{"value":"0441013597"}}}],
          "P1104":[{"mainsnak":{"datavalue":{"value":{"amount":"+412"}}}}],
          "P123":[{"mainsnak":{"datavalue":{"value":{"id":"Q5099225"}}}}]
        }}}}
        """.trimIndent(),
    )

    private fun labels() = MockResponse().setResponseCode(200).setBody(
        """{"entities":{"Q7934":{"labels":{"ru":{"value":"Фрэнк Герберт"}}},
        "Q5099225":{"labels":{"ru":{"value":"Chilton Company"}}}}}""".trimIndent(),
    )

    @Test
    fun `literary work receives rus labels claims and authors`() = kotlinx.coroutines.runBlocking {
        server.enqueue(wikipedia())
        server.enqueue(entities())
        server.enqueue(labels())
        val outcome = provider.search("Дюна", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        val book = outcome.books.single()
        assertEquals("Дюна", book.title)
        assertEquals(listOf("Фрэнк Герберт"), book.authors)
        assertEquals("роман Фрэнка Герберта", book.description)
        assertEquals(1965, book.publishedYear)
        assertEquals("9780441013593", book.isbn13)
        assertEquals("0441013597", book.isbn10)
        assertEquals(412, book.pageCount)
        assertEquals("Chilton Company", book.publisher)
        assertEquals("Q190192", book.externalId)
        assertTrue(book.sources.single().url!!.contains("Q190192"))
    }

    @Test
    fun `non literary item is filtered out`() = kotlinx.coroutines.runBlocking {
        server.enqueue(wikipedia())
        server.enqueue(entities(type = "Q11424")) // film
        val outcome = provider.search("Dune", 0)
        assertEquals(SearchProviderStatus.EMPTY, outcome.status)
        assertTrue(outcome.books.isEmpty())
    }

    @Test
    fun `wikipedia rate limit is reported`() = kotlinx.coroutines.runBlocking {
        server.enqueue(MockResponse().setResponseCode(429))
        val outcome = provider.search("Dune", 0)
        assertEquals(SearchProviderStatus.RATE_LIMITED, outcome.status)
    }

    @Test
    fun `invalid entity json is unavailable`() = kotlinx.coroutines.runBlocking {
        server.enqueue(wikipedia())
        server.enqueue(MockResponse().setResponseCode(200).setBody("not-json"))
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Dune", 0).status)
    }

    @Test
    fun `later pages are not requested because wikidata has no paging`() = kotlinx.coroutines.runBlocking {
        val outcome = provider.search("Dune", 1)
        assertEquals(SearchProviderStatus.EMPTY, outcome.status)
        assertEquals(0, server.requestCount)
    }
}
