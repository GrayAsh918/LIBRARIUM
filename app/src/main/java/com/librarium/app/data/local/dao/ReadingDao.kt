package com.librarium.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.librarium.app.data.local.entity.ReadingRecordEntity
import com.librarium.app.data.local.entity.ReadingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingRecordDao {
    @Query("SELECT * FROM reading_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ReadingRecordEntity>>

    @Query("SELECT * FROM reading_records WHERE workId = :workId ORDER BY updatedAt DESC")
    fun observeForWork(workId: String): Flow<List<ReadingRecordEntity>>

    @Query("SELECT * FROM reading_records WHERE workId = :workId ORDER BY updatedAt DESC")
    suspend fun getForWork(workId: String): List<ReadingRecordEntity>

    @Query("SELECT * FROM reading_records WHERE id = :id")
    fun observeById(id: String): Flow<ReadingRecordEntity?>

    @Query("SELECT * FROM reading_records WHERE id = :id")
    suspend fun getById(id: String): ReadingRecordEntity?

    @Query("SELECT * FROM reading_records WHERE workId = :workId AND activeKey IS NOT NULL LIMIT 1")
    suspend fun getActiveForWork(workId: String): ReadingRecordEntity?

    @Query("SELECT * FROM reading_records WHERE activeKey IS NOT NULL ORDER BY updatedAt DESC")
    fun observeActive(): Flow<List<ReadingRecordEntity>>

    @Query("SELECT * FROM reading_records")
    suspend fun getAll(): List<ReadingRecordEntity>

    @Upsert
    suspend fun upsert(entity: ReadingRecordEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ReadingRecordEntity)

    @Update
    suspend fun update(entity: ReadingRecordEntity)

    @Query("DELETE FROM reading_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reading_records")
    suspend fun deleteAll()
}

@Dao
interface ReadingSessionDao {
    @Query("SELECT * FROM reading_sessions ORDER BY sessionDate DESC, createdAt DESC")
    fun observeAll(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions WHERE readingRecordId = :recordId ORDER BY sessionDate DESC, createdAt DESC")
    fun observeForRecord(recordId: String): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions WHERE readingRecordId = :recordId ORDER BY sessionDate DESC, createdAt DESC")
    suspend fun getForRecord(recordId: String): List<ReadingSessionEntity>

    @Query("SELECT * FROM reading_sessions WHERE id = :id")
    suspend fun getById(id: String): ReadingSessionEntity?

    @Query("SELECT * FROM reading_sessions WHERE openTimerKey = 'GLOBAL' LIMIT 1")
    suspend fun getOpenTimer(): ReadingSessionEntity?

    @Query("SELECT * FROM reading_sessions WHERE openTimerKey = 'GLOBAL' LIMIT 1")
    fun observeOpenTimer(): Flow<ReadingSessionEntity?>

    @Query("SELECT * FROM reading_sessions WHERE readingRecordId = :recordId AND openTimerKey = 'GLOBAL' LIMIT 1")
    suspend fun getOpenTimerForRecord(recordId: String): ReadingSessionEntity?

    @Query("SELECT * FROM reading_sessions")
    suspend fun getAll(): List<ReadingSessionEntity>

    @Upsert
    suspend fun upsert(entity: ReadingSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ReadingSessionEntity)

    @Update
    suspend fun update(entity: ReadingSessionEntity)

    @Query("DELETE FROM reading_sessions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reading_sessions WHERE readingRecordId = :recordId")
    suspend fun deleteForRecord(recordId: String)

    @Query("DELETE FROM reading_sessions")
    suspend fun deleteAll()
}
