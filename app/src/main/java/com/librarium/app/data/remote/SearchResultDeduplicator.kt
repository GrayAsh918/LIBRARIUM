package com.librarium.app.data.remote

import com.librarium.app.core.common.normalizeForMatch
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueEdition

/**
 * Merges catalogue results into Work cards while preserving every edition.
 * ISBN equality is a strong signal. Different ISBNs with matching work identity
 * (normalized title/original title + primary author + year) are editions of one Work.
 * Titles alone never merge records.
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
        if (firstIsbn != null && secondIsbn != null && firstIsbn == secondIsbn) return true

        val firstAuthor = normalizeForMatch(first.authors.firstOrNull().orEmpty())
        val secondAuthor = normalizeForMatch(second.authors.firstOrNull().orEmpty())
        if (firstAuthor.isEmpty() || secondAuthor.isEmpty() || firstAuthor != secondAuthor) return false
        if (!titlesOverlap(first, second)) return false
        if (first.publishedYear != null && second.publishedYear != null &&
            first.publishedYear != second.publishedYear
        ) {
            return false
        }
        return true
    }

    private fun mergePair(first: CatalogueBook, second: CatalogueBook): CatalogueBook {
        val title = preferredTitle(first.title, second.title)
        val originalTitle = first.originalTitle ?: second.originalTitle
        val altTitles = (first.altTitles + second.altTitles)
            .filter { it.isNotBlank() }
            .filterNot { it.equals(title, ignoreCase = true) || it.equals(originalTitle, ignoreCase = true) }
            .distinctBy { normalizeForMatch(it) }
        val sources = (first.allSources() + second.allSources())
            .distinctBy { it.provider to it.externalId }
        val editions = (first.allEditions() + second.allEditions())
            .distinctBy(CatalogueEdition::identity)
        return first.copy(
            title = title,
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
            originalTitle = originalTitle,
            altTitles = altTitles,
            workType = first.workType ?: second.workType,
            editions = editions,
            seriesTitle = first.seriesTitle ?: second.seriesTitle,
            seriesExternalId = first.seriesExternalId ?: second.seriesExternalId,
            seriesPosition = first.seriesPosition ?: second.seriesPosition,
            seriesLinks = (first.seriesLinks + second.seriesLinks)
                .distinctBy { it.provider to it.externalId },
        )
    }

    private fun titlesOverlap(first: CatalogueBook, second: CatalogueBook): Boolean {
        val firstTitles = normalizedTitles(first)
        val secondTitles = normalizedTitles(second)
        return firstTitles.any { it in secondTitles }
    }

    private fun normalizedTitles(book: CatalogueBook): Set<String> =
        (listOfNotNull(book.title, book.originalTitle) + book.altTitles)
            .map(::normalizeForMatch)
            .filter { it.isNotEmpty() }
            .toSet()

    private fun preferredTitle(first: String, second: String): String = when {
        first.isBlank() -> second
        second.isBlank() -> first
        containsCyrillic(first) && !containsCyrillic(second) -> first
        containsCyrillic(second) && !containsCyrillic(first) -> second
        else -> first
    }

    private fun containsCyrillic(value: String): Boolean = value.any { it in 'А'..'я' || it == 'Ё' || it == 'ё' }

    private fun isbn(book: CatalogueBook): String? =
        (book.isbn13 ?: book.isbn10)?.replace("-", "")?.trim()?.takeIf { it.isNotEmpty() }

    private fun longerText(first: String?, second: String?): String? = when {
        first == null -> second
        second == null -> first
        second.length > first.length -> second
        else -> first
    }
}
