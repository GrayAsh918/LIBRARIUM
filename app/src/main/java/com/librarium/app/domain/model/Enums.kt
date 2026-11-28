package com.librarium.app.domain.model

/**
 * Stable storage values. Order defines the order of the selector in the manual editor.
 * Legacy values NON_FICTION and POETRY are kept so old rows keep their meaning.
 */
enum class WorkType {
    NOVEL,
    NOVELLA,
    SHORT_STORY,
    STORY_COLLECTION,
    NOVELETTE,
    NOVELETTA,
    POEM,
    PLAY,
    ESSAY,
    NON_FICTION,
    POETRY,
    OTHER,
}

/** Informational format of a concrete edition; not the format the user is reading now. */
enum class EditionFormat { EBOOK, PAPER, AUDIO, OTHER }

enum class ReadingFormat { EBOOK, AUDIO }

enum class ReadingStatus { PLANNED, IN_PROGRESS, PAUSED, COMPLETED, ABANDONED }

enum class SessionEntryMode { TIMER, MANUAL }

enum class SessionState { OPEN, COMPLETED }

enum class CoverOwnerType { WORK, COLLECTION, SERIES }

enum class SeriesSyncStatus { NOT_LOADED, LOADING, COMPLETE, PARTIAL, FAILED }

enum class SeriesCatalogueStatus { AVAILABLE, INCOMPLETE, MISSING }

enum class ExternalProvider { GOOGLE_BOOKS, OPEN_LIBRARY, WIKIDATA, FANTLAB, OTHER }

/** Statuses that describe an unfinished passage and therefore must be unique per work. */
val ReadingStatus.isOpen: Boolean
    get() = this == ReadingStatus.PLANNED || this == ReadingStatus.IN_PROGRESS || this == ReadingStatus.PAUSED

val ReadingStatus.isTerminal: Boolean
    get() = this == ReadingStatus.COMPLETED || this == ReadingStatus.ABANDONED
