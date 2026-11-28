package com.librarium.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.librarium.app.data.local.entity.CollectionEntity
import com.librarium.app.data.local.entity.CollectionItemEntity
import com.librarium.app.data.local.entity.SeriesCatalogueItemEntity
import com.librarium.app.data.local.entity.SeriesEntity
import com.librarium.app.data.local.entity.SeriesWorkEntity
import com.librarium.app.domain.model.ExternalProvider
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Query("SELECT * FROM series ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series WHERE id = :id")
    fun observeById(id: String): Flow<SeriesEntity?>

    @Query("SELECT * FROM series WHERE id = :id")
    suspend fun getById(id: String): SeriesEntity?

    @Query("SELECT * FROM series ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<SeriesEntity>

    @Query("SELECT * FROM series WHERE provider = :provider AND externalId = :externalId LIMIT 1")
    suspend fun findByExternal(provider: ExternalProvider, externalId: String): SeriesEntity?

    @Upsert
    suspend fun upsert(entity: SeriesEntity)

    @Query("DELETE FROM series WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM series")
    suspend fun deleteAll()
}

@Dao
interface SeriesWorkDao {
    @Query("SELECT * FROM series_works")
    fun observeAll(): Flow<List<SeriesWorkEntity>>

    @Query("SELECT * FROM series_works WHERE seriesId = :seriesId ORDER BY position IS NULL, position, addedAt")
    suspend fun getForSeries(seriesId: String): List<SeriesWorkEntity>

    @Query("SELECT * FROM series_works WHERE workId = :workId")
    suspend fun getForWork(workId: String): List<SeriesWorkEntity>

    @Query("SELECT * FROM series_works")
    suspend fun getAll(): List<SeriesWorkEntity>

    @Query("SELECT COALESCE(MAX(position), 0.0) FROM series_works WHERE seriesId = :seriesId")
    suspend fun maxPosition(seriesId: String): Double

    @Upsert
    suspend fun upsert(entity: SeriesWorkEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SeriesWorkEntity)

    @Update
    suspend fun update(entity: SeriesWorkEntity)

    @Query("DELETE FROM series_works WHERE seriesId = :seriesId AND workId = :workId")
    suspend fun deleteMember(seriesId: String, workId: String)

    @Query("DELETE FROM series_works WHERE seriesId = :seriesId")
    suspend fun deleteForSeries(seriesId: String)

    @Query("DELETE FROM series_works")
    suspend fun deleteAll()
}

@Dao
interface SeriesCatalogueItemDao {
    @Query("SELECT * FROM series_catalogue_items WHERE seriesId = :seriesId ORDER BY position IS NULL, position, title COLLATE NOCASE")
    fun observeForSeries(seriesId: String): Flow<List<SeriesCatalogueItemEntity>>

    @Query("SELECT * FROM series_catalogue_items")
    fun observeAll(): Flow<List<SeriesCatalogueItemEntity>>

    @Query("SELECT * FROM series_catalogue_items WHERE seriesId = :seriesId ORDER BY position IS NULL, position, title COLLATE NOCASE")
    suspend fun getForSeries(seriesId: String): List<SeriesCatalogueItemEntity>

    @Query("SELECT * FROM series_catalogue_items WHERE id = :id")
    suspend fun getById(id: String): SeriesCatalogueItemEntity?

    @Query(
        "SELECT * FROM series_catalogue_items WHERE seriesId = :seriesId AND provider = :provider AND externalId = :externalId LIMIT 1",
    )
    suspend fun find(seriesId: String, provider: ExternalProvider, externalId: String): SeriesCatalogueItemEntity?

    @Query("SELECT * FROM series_catalogue_items WHERE workId = :workId")
    suspend fun getForWork(workId: String): List<SeriesCatalogueItemEntity>

    @Query("SELECT * FROM series_catalogue_items")
    suspend fun getAll(): List<SeriesCatalogueItemEntity>

    @Upsert
    suspend fun upsert(entity: SeriesCatalogueItemEntity)

    @Upsert
    suspend fun upsertAll(entities: List<SeriesCatalogueItemEntity>)

    @Query("DELETE FROM series_catalogue_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM series_catalogue_items WHERE seriesId = :seriesId")
    suspend fun deleteForSeries(seriesId: String)

    @Query("DELETE FROM series_catalogue_items")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE id = :id")
    fun observeById(id: String): Flow<CollectionEntity?>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun getById(id: String): CollectionEntity?

    @Query("SELECT * FROM collections ORDER BY title COLLATE NOCASE")
    suspend fun getAll(): List<CollectionEntity>

    @Upsert
    suspend fun upsert(entity: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM collections")
    suspend fun deleteAll()
}

@Dao
interface CollectionItemDao {
    @Query("SELECT * FROM collection_items")
    fun observeAll(): Flow<List<CollectionItemEntity>>

    @Query("SELECT * FROM collection_items WHERE collectionId = :collectionId ORDER BY position")
    suspend fun getForCollection(collectionId: String): List<CollectionItemEntity>

    @Query("SELECT * FROM collection_items WHERE workId = :workId")
    suspend fun getForWork(workId: String): List<CollectionItemEntity>

    @Query("SELECT * FROM collection_items")
    suspend fun getAll(): List<CollectionItemEntity>

    @Query("SELECT COALESCE(MAX(position), -1) FROM collection_items WHERE collectionId = :collectionId")
    suspend fun maxPosition(collectionId: String): Int

    @Upsert
    suspend fun upsert(entity: CollectionItemEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CollectionItemEntity)

    @Update
    suspend fun update(entity: CollectionItemEntity)

    @Upsert
    suspend fun upsertAll(entities: List<CollectionItemEntity>)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND workId = :workId")
    suspend fun deleteMember(collectionId: String, workId: String)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId")
    suspend fun deleteForCollection(collectionId: String)

    @Query("DELETE FROM collection_items")
    suspend fun deleteAll()
}
