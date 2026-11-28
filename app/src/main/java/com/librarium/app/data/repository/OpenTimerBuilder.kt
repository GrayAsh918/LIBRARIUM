package com.librarium.app.data.repository

import com.librarium.app.data.local.dao.AuthorDao
import com.librarium.app.data.local.dao.CoverDao
import com.librarium.app.data.local.dao.ReadingRecordDao
import com.librarium.app.data.local.dao.WorkDao
import com.librarium.app.data.local.entity.ReadingSessionEntity
import com.librarium.app.data.mapper.toDomain
import com.librarium.app.domain.model.OpenTimer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenTimerBuilder @Inject constructor(
    private val recordDao: ReadingRecordDao,
    private val workDao: WorkDao,
    private val coverDao: CoverDao,
    private val authorDao: AuthorDao,
) {
    suspend fun build(session: ReadingSessionEntity): OpenTimer? {
        val record = recordDao.getById(session.readingRecordId) ?: return null
        val work = workDao.getById(record.workId) ?: return null
        return OpenTimer(
            session = session.toDomain(),
            record = record.toDomain(),
            work = work.toDomain(),
            authorNames = authorDao.getAuthorNames(record.workId).joinToString(", "),
            cover = work.coverId?.let { coverDao.getById(it) }?.toDomain(),
        )
    }
}
