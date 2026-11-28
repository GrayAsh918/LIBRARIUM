package com.librarium.app.data.remote

import com.librarium.app.domain.catalogue.SearchProviderStatus
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class FantLabProviderTest {

    private lateinit var server: MockWebServer
    private lateinit var provider: FantLabProvider

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        provider = FantLabProvider(
            client = OkHttpClient(),
            json = Json { ignoreUnknownKeys = true; explicitNulls = false },
            baseUrl = server.url("/").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String) = MockResponse().setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun searchBody() = """
        {"total":1,"matches":[{
        "work_id":197819,"name":"","rusname":"Страж","year":2010,
        "name_show_im":"роман","all_autor_rusname":"Алексей Пехов, Елена Бычкова",
        "all_autor_name":"Alexey Pehov, Elena Bychkova"}]}
    """.trimIndent()

    private fun workBody(includeEditions: Boolean = true) = """
        {"work_id":197819,"work_name":"Страж","work_name_orig":"",
        "work_name_alts":[],"work_year":2010,
        "work_description":"Роман о страже.",
        "work_type":"Роман","work_type_name":"novel","lang_code":"ru",
        "image":"https://fantlab.ru/images/editions/big/45264",
        "authors":[{"id":116,"name":"Алексей Пехов","name_orig":"Alexey Pehov"}],
        "editions_blocks":${if (includeEditions) """
            {"10":{"block":"paper","list":[{
            "edition_id":45264,"name":"Страж","year":2010,
            "isbn":"978-5-9922-0591-6","publisher":"[pub=1]Альфа-книга[/pub]",
            "pages":416,"lang_code":"ru","pic_num":1}]}}
        """.trimIndent() else "{}"},
        "parents":null}
    """.trimIndent()

    @Test
    fun `successful search and extended card produce work with editions`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json(searchBody()))
        server.enqueue(json(workBody()))
        val outcome = provider.search("Страж Пехов", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        assertEquals(1, outcome.books.size)
        val book = outcome.books.single()
        assertEquals("Страж", book.title)
        assertEquals(2010, book.publishedYear)
        assertEquals("9785992205916", book.isbn13)
        assertEquals("Альфа-книга", book.publisher)
        assertEquals(416, book.pageCount)
        assertEquals("https://fantlab.ru/images/editions/big/45264", book.coverUrl)
        assertEquals("work:197819", book.externalId)
        assertEquals(1, book.editions.size)
        assertEquals("edition:45264", book.allEditions().single().externalId)
        val path = server.takeRequest().path.orEmpty()
        assertTrue(path.contains("/search-works"))
        assertTrue(path.contains("q=%D0%A1%D1%82%D1%80%D0%B0%D0%B6"))
        assertTrue(path.contains("onlymatches=0"))
    }

    @Test
    fun `empty search is EMPTY`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json("""{"total":0,"matches":[]}"""))
        assertEquals(SearchProviderStatus.EMPTY, provider.search("nothing", 0).status)
    }

    @Test
    fun `http errors are mapped without crashing`() = kotlinx.coroutines.runBlocking {
        listOf(400, 401, 403, 404, 500, 503).forEach { code ->
            server.enqueue(MockResponse().setResponseCode(code))
            val outcome = provider.search("Страж", 0)
            assertEquals(SearchProviderStatus.UNAVAILABLE, outcome.status)
            assertEquals(code, outcome.httpCode)
        }
        server.enqueue(MockResponse().setResponseCode(429))
        val limited = provider.search("Страж", 0)
        assertEquals(SearchProviderStatus.RATE_LIMITED, limited.status)
        assertEquals(429, limited.httpCode)
    }

    @Test
    fun `invalid search json is UNAVAILABLE`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json("""{"total":"""))
        assertEquals(SearchProviderStatus.UNAVAILABLE, provider.search("Страж", 0).status)
    }

    @Test
    fun `missing optional fields are tolerated`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json(searchBody()))
        server.enqueue(json(workBody(includeEditions = false)))
        val book = provider.search("Страж", 0).books.single()
        assertTrue(book.editions.isEmpty())
        assertEquals("Страж", book.title)
    }

    @Test
    fun `extended failure falls back to basic search result`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json(searchBody()))
        server.enqueue(MockResponse().setResponseCode(500))
        val outcome = provider.search("Страж", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        assertEquals("Страж", outcome.books.single().title)
        assertTrue(outcome.books.single().editions.isEmpty())
        assertTrue(!outcome.technicalMessage.isNullOrBlank())
    }

    @Test
    fun `author-only query is sent to the same work search`() = kotlinx.coroutines.runBlocking {
        server.enqueue(json("""{"total":0,"matches":[]}"""))
        provider.search("Алексей Пехов", 0)
        assertTrue(server.takeRequest().path.orEmpty().contains("q=%D0%90%D0%BB%D0%B5%D0%BA%D1%81%D0%B5%D0%B9"))
    }

    @Test
    fun `socket timeout is reported as TIMEOUT`() = kotlinx.coroutines.runBlocking {
        val slow = FantLabProvider(
            client = OkHttpClient.Builder()
                .readTimeout(200, TimeUnit.MILLISECONDS)
                .callTimeout(500, TimeUnit.MILLISECONDS)
                .build(),
            json = Json { ignoreUnknownKeys = true; explicitNulls = false },
            baseUrl = server.url("/").toString(),
        )
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertEquals(SearchProviderStatus.TIMEOUT, slow.search("Страж", 0).status)
    }
}
