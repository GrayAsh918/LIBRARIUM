package com.librarium.app.domain.model

data class ActiveReadingItem(
    val record: ReadingRecord,
    val work: Work,
    val authorNames: String,
    val cover: Cover?,
    val activeTimeSeconds: Long,
    val lastSessionDate: String?,
)
