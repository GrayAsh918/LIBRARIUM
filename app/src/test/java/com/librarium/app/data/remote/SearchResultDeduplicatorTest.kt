package com.librarium.app.data.remote

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSource
import com.librarium.app.domain.model.ExternalProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchResultDeduplicatorTest {

    private fun book(
        provider: ExternalProvider,
        id: String,
        title: String = "Dune",
        author: String = "Frank Herbert",
        year: Int? = 1965,
        isbn13: String? = null,
        isbn10: String? = null,
        description: String? = null,
        publisher: String? = null,
    ) = CatalogueBook(
        provider = provider,
        externalId = id,
        title = title,
        subtitle = null,
        authors = listOf(author),
        description = description,
        publishedYear = year,
        languageCode = null,
        pageCount = null,
        publisher = publisher,
        isbn10 = isbn10,
        isbn13 = isbn13,
        coverUrl = null,
        sources = listOf(CatalogueSource(provider, id)),
    )

    @Test
    fun `same isbn merges sources and fills missing values`() {
        val ol = book(
            ExternalProvider.OPEN_LIBRARY,
            "ol-1",
            isbn13 = "9780441013593",
            description = "short",
        )
        val wiki = book(
            ExternalProvider.WIKIDATA,
            "Q190192",
            isbn13 = "9780441013593",
            description = "a longer description of Dune",
            publisher = "Chilton",
        )
        val merged = SearchResultDeduplicator.merge(listOf(ol, wiki))
        assertEquals(1, merged.size)
        assertEquals("a longer description of Dune", merged.single().description)
        assertEquals("Chilton", merged.single().publisher)
        assertEquals(2, merged.single().allSources().size)
        assertEquals(ExternalProvider.OPEN_LIBRARY, merged.single().provider)
    }

    @Test
    fun `different isbn values of one work merge into one card with two editions`() {
        val first = book(ExternalProvider.OPEN_LIBRARY, "a", isbn13 = "9780441013593")
        val second = book(ExternalProvider.OPEN_LIBRARY, "b", isbn13 = "9780593099322")
        val merged = SearchResultDeduplicator.merge(listOf(first, second))
        assertEquals(1, merged.size)
        assertEquals(2, merged.single().allEditions().size)
    }

    @Test
    fun `same title different author is not merged`() {
        val first = book(ExternalProvider.OPEN_LIBRARY, "a", author = "Frank Herbert")
        val second = book(ExternalProvider.WIKIDATA, "b", author = "Another Author")
        assertEquals(2, SearchResultDeduplicator.merge(listOf(first, second)).size)
    }

    @Test
    fun `same title author but different year is not merged`() {
        val first = book(ExternalProvider.OPEN_LIBRARY, "a", year = 1965)
        val second = book(ExternalProvider.WIKIDATA, "b", year = 2020)
        assertEquals(2, SearchResultDeduplicator.merge(listOf(first, second)).size)
    }

    @Test
    fun `same title author and year without isbn is merged`() {
        val first = book(ExternalProvider.OPEN_LIBRARY, "a")
        val second = book(ExternalProvider.WIKIDATA, "b")
        val merged = SearchResultDeduplicator.merge(listOf(first, second))
        assertEquals(1, merged.size)
        assertEquals(2, merged.single().allSources().size)
    }

    @Test
    fun `blank metadata never overwrites known metadata`() {
        val first = book(ExternalProvider.OPEN_LIBRARY, "a", isbn13 = "9780441013593", publisher = "Chilton")
        val second = book(ExternalProvider.WIKIDATA, "b", isbn13 = "9780441013593", publisher = null)
        val merged = SearchResultDeduplicator.merge(listOf(first, second)).single()
        assertEquals("Chilton", merged.publisher)
        assertTrue(merged.authors.contains("Frank Herbert"))
    }
}
