package com.librarium.app.domain.repository

import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.CatalogueSearchResult

interface CatalogueRepository {
    suspend fun search(query: String): CatalogueSearchResult
    suspend fun importBook(book: CatalogueBook): String
}
