package com.librarium.app.domain.repository

import com.librarium.app.domain.catalogue.CatalogueSearchSnapshot
import com.librarium.app.domain.model.CatalogueBook
import kotlinx.coroutines.flow.Flow

interface CatalogueRepository {
    /**
     * Emits partial snapshots as independent providers answer, then a final snapshot.
     * Cancelling collection cancels in-flight provider calls.
     */
    fun search(query: String, page: Int = 0): Flow<CatalogueSearchSnapshot>

    /** Imports a result, creating an Edition and ExternalReference rows when appropriate. */
    suspend fun importBook(book: CatalogueBook): String
}
