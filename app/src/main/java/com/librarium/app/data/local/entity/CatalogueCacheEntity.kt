package com.librarium.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import com.librarium.app.domain.model.ExternalProvider

/**
 * Short-lived normalized search results. This table never stores library data; it exists so
 * catalogue results remain available offline and repeated searches respect provider rate limits.
 */
@Entity(
    tableName = "catalogue_cache",
    primaryKeys = ["provider", "queryKey", "page"],
    indices = [Index("fetchedAt")],
)
data class CatalogueCacheEntity(
    val provider: ExternalProvider,
    val queryKey: String,
    val page: Int,
    val payload: String,
    val fetchedAt: Long,
)
