package com.librarium.app.domain.model

enum class DomainError {
    EMPTY_TITLE,
    INVALID_YEAR,
    INVALID_PAGE_COUNT,
    ACTIVE_RECORD_EXISTS,
    NO_ACTIVE_RECORD,
    INVALID_STATUS_TRANSITION,
    COMPLETION_BEFORE_START,
    TIMER_ALREADY_RUNNING,
    TIMER_NOT_FOUND,
    TIMER_REQUIRES_CONFIRMATION,
    RECORD_NOT_EBOOK,
    SESSIONS_ONLY_FOR_EBOOK,
    INVALID_DURATION,
    INVALID_DATE,
    WORK_NOT_FOUND,
    RECORD_NOT_FOUND,
    GROUP_NOT_FOUND,
    DUPLICATE_MEMBERSHIP,
    BACKUP_INVALID,
    BACKUP_UNSUPPORTED_VERSION,
    IO_ERROR,
}

class DomainException(
    val error: DomainError,
    message: String = error.name,
    cause: Throwable? = null,
) : Exception(message, cause)
