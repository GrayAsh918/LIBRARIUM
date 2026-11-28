package com.librarium.app.data.remote

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.domain.model.CatalogueBook

/**
 * Conservative merging. ISBN equality is the strongest signal. Without ISBNs, results merge only
 * when normalized title, primary author, and publication year agree. Different ISBNs or years are
 * kept as separate editions. Blank values never overwrite known values.
 */
object SearchResultDeduplicator {

    fun merge(books: List<CatalogueBook>): List<CatalogueBook> {
        val merged = mutableListOf<CatalogueBook>()
        books.forEach { candidate ->
            val index = merged.indexOfFirst { existing -> sameResult(existing, candidate) }
            if (index < 0) {
                merged += candidate
            } else {
                merged[index] = mergePair(merged[index], candidate)
            }
        }
        return merged
    }

    private fun sameResult(first: CatalogueBook, second: CatalogueBook): Boolean {
        val firstIsbn = isbn(first)
        val secondIsbn = isbn(second)
        if (firstIsbn != null && secondIsbn != null) return firstIsbn == secondIsbn
        if (firstIsbn != null || secondIsbn != null) return false

        val sameTitle = normalizeForMatch(first.title) == normalizeForMatch(second.title)
        if (!sameTitle) return false
        val firstAuthor = normalizeForMatch(first.authors.firstOrNull().orEmpty())
        val secondAuthor = normalizeForMatch(second.authors.firstOrNull().orEmpty())
        if (firstAuthor.isEmpty() || secondAuthor.isEmpty() || firstAuthor != secondAuthor) return false
        return first.publishedYear != null &&
            second.publishedYear != null &&
            first.publishedYear == second.publishedYear
    }

    private fun mergePair(first: CatalogueBook, second: CatalogueBook): CatalogueBook {
        val sources = (first.allSources() + second.allSources())
            .distinctBy { it.provider to it.externalId }
        return first.copy(
            title = first.title.ifBlank { second.title },
            subtitle = first.subtitle ?: second.subtitle,
            authors = (first.authors + second.authors)
                .distinctBy { normalizeForMatch(it) }
                .filter { it.isNotBlank() },
            description = longerText(first.description, second.description),
            publishedYear = first.publishedYear ?: second.publishedYear,
            languageCode = first.languageCode ?: second.languageCode,
            pageCount = first.pageCount ?: second.pageCount,
            publisher = first.publisher ?: second.publisher,
            isbn10 = first.isbn10 ?: second.isbn10,
            isbn13 = first.isbn13 ?: second.isbn13,
            coverUrl = first.coverUrl ?: second.coverUrl,
            sources = sources,
        )
    }

    private fun isbn(book: CatalogueBook): String? =
        (book.isbn13 ?: book.isbn10)?.replace("-", "")?.trim()?.takeIf { it.isNotEmpty() }

    private fun longerText(first: String?, second: String?): String? = when {
        first == null -> second
        second == null -> first
        second.length > first.length -> second
        else -> first
    }
}
