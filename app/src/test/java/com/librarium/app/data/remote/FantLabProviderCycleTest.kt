package com.librarium.app.data.remote

import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.WorkType
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FantLabProviderCycleTest {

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

    private fun response(body: String) = MockResponse().setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun child(id: Int, name: String, original: String, year: Int) = """
        {"work_id":$id,"work_name":"$name","work_name_orig":"$original",
        "work_year":$year,"work_type":"Роман","work_type_name":"novel",
        "authors":[{"id":3,"name":"Роджер Желязны"}],
        "image":"https://fantlab.ru/images/editions/big/$id",
        "editions_blocks":{"10":{"block":"paper","list":[{
        "edition_id":${id + 1000},"name":"$name","year":1991,
        "isbn":"5-7507-0638-9","publisher":"Литера","pages":320,"lang_code":"ru"}]}},
        "deep":2,"has_children":0}
    """.trimIndent()

    @Test
    fun `cycle expands into separate works with series metadata`() = kotlinx.coroutines.runBlocking {
        server.enqueue(
            response(
                """{"total":1,"matches":[{"work_id":72,"rusname":"Хроники Амбера",
                "name":"The Chronicles of Amber","year":1970,"name_show_im":"цикл"}]}""",
            ),
        )
        server.enqueue(
            response(
                """
                {"work_id":72,"work_name":"Хроники Амбера","work_name_orig":"The Chronicles of Amber",
                "work_type":"Цикл","work_type_name":"cycle",
                "authors":[{"name":"Роджер Желязны"}],
                "children":[
                  ${child(18, "Девять принцев Амбера", "Nine Princes in Amber", 1970)},
                  ${child(19, "Ружья Авалона", "The Guns of Avalon", 1972)}
                ]}
                """.trimIndent(),
            ),
        )
        server.enqueue(response(child(18, "Девять принцев Амбера", "Nine Princes in Amber", 1970)))
        server.enqueue(response(child(19, "Ружья Авалона", "The Guns of Avalon", 1972)))

        val outcome = provider.search("Хроники Амбера", 0)
        assertEquals(SearchProviderStatus.SUCCESS, outcome.status)
        assertEquals(2, outcome.books.size)
        assertTrue(outcome.books.none { it.title == "Хроники Амбера" })
        outcome.books.forEach { book ->
            assertEquals("Хроники Амбера", book.seriesTitle)
            assertEquals("series:72", book.seriesExternalId)
            assertEquals(WorkType.NOVEL, book.workType)
            assertEquals(1, book.editions.size)
            assertTrue(book.coverUrl != null)
        }
        assertEquals("Девять принцев Амбера", outcome.books.first().title)
        assertEquals("Nine Princes in Amber", outcome.books.first().originalTitle)
    }

    @Test
    fun `cycle keeps all children in source order beyond the old eight-item limit`() =
        kotlinx.coroutines.runBlocking {
            server.enqueue(
                response(
                    """{"total":1,"matches":[{"work_id":72,"rusname":"Цикл","name":"Cycle","year":1970,"name_show_im":"цикл"}]}""",
                ),
            )
            val children = (0 until 10).joinToString(",") { index ->
                child(201 + index, "Книга ${index + 1}", "Book ${index + 1}", 2010 - index)
            }
            server.enqueue(
                response(
                    """{"work_id":72,"work_name":"Цикл","work_type_name":"cycle","has_children":1,"children":[$children]}""",
                ),
            )
            server.enqueue(response(child(201, "Книга 1", "Book 1", 2010)))
            server.enqueue(response(child(202, "Книга 2", "Book 2", 2009)))

            val books = provider.search("Цикл", 0).books

            assertEquals(10, books.size)
            assertEquals((1..10).map { "Книга $it" }, books.map { it.title })
        }

    @Test
    fun `cycle is partial when a mini card is missing`() = kotlinx.coroutines.runBlocking {
        server.enqueue(
            response(
                """{"work_id":72,"work_name":"Цикл","work_type_name":"cycle","has_children":1,
                "children":[${child(201, "Книга 1", "Book 1", 2010)},${child(202, "Книга 2", "Book 2", 2009)}]}""",
            ),
        )
        server.enqueue(
            response("""{"works":[{"id":201,"name":"Книга 1"}]}"""),
        )

        val result = requireNotNull(provider.fetchCycle(72))

        assertEquals(2, result.items.size)
        assertEquals(false, result.complete)
    }

    @Test
    fun `cycle prefers the full cover over its preview`() = kotlinx.coroutines.runBlocking {
        server.enqueue(
            response(
                """{"work_id":72,"work_name":"Цикл","work_type_name":"cycle","has_children":1,
                "children":[${child(201, "Книга 1", "Book 1", 2010)}]}""",
            ),
        )
        server.enqueue(
            response(
                """{"works":[{"id":201,"name":"Книга 1",
                "image":"/images/editions/big/999",
                "image_preview":"/images/editions/small/999"}]}""",
            ),
        )

        val item = requireNotNull(provider.fetchCycle(72)).items.single()

        assertEquals("https://fantlab.ru/images/editions/big/999", item.coverUrl)
    }

    @Test
    fun `original title is preserved for an English work`() = kotlinx.coroutines.runBlocking {
        server.enqueue(
            response(
                """{"total":1,"matches":[{"work_id":4325,"rusname":"Дюна",
                "name":"Dune","year":1965,"name_show_im":"роман"}]}""",
            ),
        )
        server.enqueue(
            response(
                """
                {"work_id":4325,"work_name":"Дюна","work_name_orig":"Dune",
                "work_name_alts":["Dune World"],"work_year":1965,
                "work_type":"Роман","work_type_name":"novel","lang_code":"en",
                "authors":[{"name":"Фрэнк Герберт"}],"editions_blocks":{}}
                """.trimIndent(),
            ),
        )
        val book = provider.search("Dune", 0).books.single()
        assertEquals("Дюна", book.title)
        assertEquals("Dune", book.originalTitle)
        assertTrue(book.altTitles.contains("Dune World"))
        assertEquals(WorkType.NOVEL, book.workType)
    }
}
