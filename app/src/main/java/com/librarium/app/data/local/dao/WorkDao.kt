package com.librarium.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.librarium.app.data.local.entity.AuthorEntity
import com.librarium.app.data.local.entity.CoverEntity
import com.librarium.app.data.local.entity.EditionEntity
import com.librarium.app.data.local.entity.ExternalReferenceEntity
import com.librarium.app.data.local.entity.WorkAuthorEntity
import com.librarium.app.data.local.entity.WorkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkDao {
    @Query("SELECT * FROM works ORDER BY sortTitle COLLATE NOCASE")
    fun observeAll(): Flow<List<WorkEntity>>

    @Query("SELECT * FROM works WHERE id = :id")
    fun observeById(id: String): Flow<WorkEntity?>

    @Query("SELECT * FROM works WHERE id = :id")
    suspend fun getById(id: String): WorkEntity?

    @Query("SELECT * FROM works ORDER BY sortTitle COLLATE NOCASE")
    suspend fun getAll(): List<WorkEntity>

    @Query("SELECT COUNT(*) FROM works")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(entity: WorkEntity)

    @Query("DELETE FROM works WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM works")
    suspend fun deleteAll()
}

@Dao
interface AuthorDao {
    @Query("SELECT * FROM authors ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<AuthorEntity>>

    @Query("SELECT * FROM authors")
    suspend fun getAll(): List<AuthorEntity>

    @Query("SELECT * FROM authors WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): AuthorEntity?

    @Query(
        """
        SELECT a.displayName FROM authors a
        INNER JOIN work_authors wa ON wa.authorId = a.id
        WHERE wa.workId = :workId
        ORDER BY wa.position
        """,
    )
    suspend fun getAuthorNames(workId: String): List<String>

    @Upsert
    suspend fun upsert(entity: AuthorEntity)

    @Query("DELETE FROM authors WHERE id NOT IN (SELECT authorId FROM work_authors)")
    suspend fun deleteOrphans()

    @Query("DELETE FROM authors")
    suspend fun deleteAll()
}

@Dao
interface WorkAuthorDao {
    @Query("SELECT * FROM work_authors ORDER BY position")
    fun observeAll(): Flow<List<WorkAuthorEntity>>

    @Query("SELECT * FROM work_authors WHERE workId = :workId ORDER BY position")
    suspend fun getForWork(workId: String): List<WorkAuthorEntity>

    @Upsert
    suspend fun upsert(entity: WorkAuthorEntity)

    @Upsert
    suspend fun upsertAll(entities: List<WorkAuthorEntity>)

    @Query("DELETE FROM work_authors WHERE workId = :workId")
    suspend fun deleteForWork(workId: String)

    @Query("SELECT * FROM work_authors")
    suspend fun getAll(): List<WorkAuthorEntity>

    @Query("DELETE FROM work_authors")
    suspend fun deleteAll()
}

@Dao
interface EditionDao {
    @Query("SELECT * FROM editions WHERE workId = :workId ORDER BY createdAt")
    fun observeForWork(workId: String): Flow<List<EditionEntity>>

    @Query("SELECT * FROM editions")
    fun observeAll(): Flow<List<EditionEntity>>

    @Query("SELECT * FROM editions WHERE workId = :workId ORDER BY createdAt")
    suspend fun getForWork(workId: String): List<EditionEntity>

    @Query("SELECT * FROM editions WHERE id = :id")
    suspend fun getById(id: String): EditionEntity?

    @Query("SELECT * FROM editions WHERE isbn13 = :isbn OR isbn10 = :isbn LIMIT 1")
    suspend fun findByIsbn(isbn: String): EditionEntity?

    @Query("SELECT * FROM editions")
    suspend fun getAll(): List<EditionEntity>

    @Upsert
    suspend fun upsert(entity: EditionEntity)

    @Query("DELETE FROM editions")
    suspend fun deleteAll()
}

@Dao
interface CoverDao {
    @Query("SELECT * FROM covers WHERE id = :id")
    fun observeById(id: String): Flow<CoverEntity?>

    @Query("SELECT * FROM covers")
    fun observeAll(): Flow<List<CoverEntity>>

    @Query("SELECT * FROM covers WHERE id = :id")
    suspend fun getById(id: String): CoverEntity?

    @Query("SELECT * FROM covers")
    suspend fun getAll(): List<CoverEntity>

    @Upsert
    suspend fun upsert(entity: CoverEntity)

    @Query("DELETE FROM covers WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        DELETE FROM covers
        WHERE id NOT IN (SELECT coverId FROM works WHERE coverId IS NOT NULL)
          AND id NOT IN (SELECT coverId FROM collections WHERE coverId IS NOT NULL)
          AND id NOT IN (SELECT coverId FROM series WHERE coverId IS NOT NULL)
          AND id NOT IN (SELECT coverId FROM series_catalogue_items WHERE coverId IS NOT NULL)
        """,
    )
    suspend fun deleteUnreferenced()

    @Query("DELETE FROM covers")
    suspend fun deleteAll()
}

@Dao
interface ExternalReferenceDao {
    @Query("SELECT * FROM external_references")
    suspend fun getAll(): List<ExternalReferenceEntity>

    @Query("SELECT * FROM external_references WHERE provider = :provider AND externalId = :externalId LIMIT 1")
    suspend fun find(
        provider: com.librarium.app.domain.model.ExternalProvider,
        externalId: String,
    ): ExternalReferenceEntity?

    @Upsert
    suspend fun upsert(entity: ExternalReferenceEntity)

    @Query("DELETE FROM external_references")
    suspend fun deleteAll()
}
