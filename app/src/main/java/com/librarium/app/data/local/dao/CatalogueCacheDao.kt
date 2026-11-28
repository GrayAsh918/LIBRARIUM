package com.librarium.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.librarium.app.data.local.entity.CatalogueCacheEntity

@Dao
interface CatalogueCacheDao {
    @Query("SELECT * FROM catalogue_cache WHERE queryKey = :queryKey AND page = :page")
    suspend fun getForQuery(queryKey: String, page: Int): List<CatalogueCacheEntity>

    @Query(
        "SELECT * FROM catalogue_cache WHERE provider = :provider AND queryKey = :queryKey AND page = :page LIMIT 1",
    )
    suspend fun getOne(
        provider: com.librarium.app.domain.model.ExternalProvider,
        queryKey: String,
        page: Int,
    ): CatalogueCacheEntity?

    @Upsert
    suspend fun upsert(entity: CatalogueCacheEntity)

    @Query("DELETE FROM catalogue_cache WHERE fetchedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)

    @Query("DELETE FROM catalogue_cache")
    suspend fun deleteAll()
}
