package com.librarium.app.domain.model

enum class WorkType { NOVEL, NOVELLA, SHORT_STORY, NON_FICTION, PLAY, POETRY, OTHER }

/** Informational format of a concrete edition; not the format the user is reading now. */
enum class EditionFormat { EBOOK, PAPER, AUDIO, OTHER }

enum class ReadingFormat { EBOOK, AUDIO }

enum class ReadingStatus { PLANNED, IN_PROGRESS, PAUSED, COMPLETED, ABANDONED }

enum class SessionEntryMode { TIMER, MANUAL }

enum class SessionState { OPEN, COMPLETED }

enum class CoverOwnerType { WORK, COLLECTION, SERIES }

enum class ExternalProvider { GOOGLE_BOOKS, OPEN_LIBRARY, OTHER }

/** Statuses that describe an unfinished passage and therefore must be unique per work. */
val ReadingStatus.isOpen: Boolean
    get() = this == ReadingStatus.PLANNED || this == ReadingStatus.IN_PROGRESS || this == ReadingStatus.PAUSED

val ReadingStatus.isTerminal: Boolean
    get() = this == ReadingStatus.COMPLETED || this == ReadingStatus.ABANDONED
