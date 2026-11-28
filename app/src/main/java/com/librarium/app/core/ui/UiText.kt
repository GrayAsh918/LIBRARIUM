package com.librarium.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.librarium.app.R
import com.librarium.app.core.common.Formatters
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.WorkType

@Composable
fun domainErrorText(error: DomainError): String = stringResource(
    when (error) {
        DomainError.EMPTY_TITLE -> R.string.error_empty_title
        DomainError.INVALID_YEAR -> R.string.error_invalid_year
        DomainError.INVALID_PAGE_COUNT -> R.string.error_invalid_pages
        DomainError.ACTIVE_RECORD_EXISTS -> R.string.error_active_record
        DomainError.NO_ACTIVE_RECORD -> R.string.error_active_record
        DomainError.INVALID_STATUS_TRANSITION -> R.string.error_invalid_transition
        DomainError.COMPLETION_BEFORE_START -> R.string.error_completion_before_start
        DomainError.TIMER_ALREADY_RUNNING -> R.string.error_timer_running
        DomainError.TIMER_NOT_FOUND -> R.string.error_timer_not_found
        DomainError.TIMER_REQUIRES_CONFIRMATION -> R.string.error_timer_not_found
        DomainError.RECORD_NOT_EBOOK -> R.string.error_record_not_ebook
        DomainError.SESSIONS_ONLY_FOR_EBOOK -> R.string.error_record_not_ebook
        DomainError.INVALID_DURATION -> R.string.error_invalid_duration
        DomainError.INVALID_DATE -> R.string.error_invalid_duration
        DomainError.WORK_NOT_FOUND -> R.string.work_not_found
        DomainError.RECORD_NOT_FOUND -> R.string.error_record_not_found
        DomainError.GROUP_NOT_FOUND -> R.string.error_group_not_found
        DomainError.DUPLICATE_MEMBERSHIP -> R.string.error_duplicate_membership
        DomainError.BACKUP_INVALID -> R.string.error_backup_invalid
        DomainError.BACKUP_UNSUPPORTED_VERSION -> R.string.error_backup_version
        DomainError.IO_ERROR -> R.string.error_io
    },
)

fun parseDomainError(throwable: Throwable): DomainError? =
    (throwable as? DomainException)?.error

@Composable
fun durationText(seconds: Long): String =
    Formatters.duration(seconds, stringResource(R.string.unit_hour_short), stringResource(R.string.unit_minute_short))

@Composable
fun calendarDaysText(startIso: String?, completedIso: String?): String {
    val days = com.librarium.app.domain.reading.ReadingRules.inclusiveCalendarDays(
        com.librarium.app.domain.reading.ReadingRules.parseLocalDate(startIso),
        com.librarium.app.domain.reading.ReadingRules.parseLocalDate(completedIso),
    )
    return if (days == null) {
        stringResource(R.string.value_not_available)
    } else {
        stringResource(R.string.calendar_days_value, days, stringResource(R.string.unit_day_short))
    }
}

@Composable
fun statusText(status: ReadingStatus, format: ReadingFormat?): String = when {
    status == ReadingStatus.IN_PROGRESS && format == ReadingFormat.AUDIO -> stringResource(R.string.status_listening)
    status == ReadingStatus.IN_PROGRESS -> stringResource(R.string.status_in_progress)
    status == ReadingStatus.PLANNED -> stringResource(R.string.status_planned)
    status == ReadingStatus.PAUSED -> stringResource(R.string.status_paused)
    status == ReadingStatus.COMPLETED -> stringResource(R.string.status_completed)
    status == ReadingStatus.ABANDONED -> stringResource(R.string.status_abandoned)
    else -> stringResource(R.string.value_not_available)
}

@Composable
fun formatText(format: ReadingFormat): String = stringResource(
    when (format) {
        ReadingFormat.EBOOK -> R.string.format_ebook
        ReadingFormat.AUDIO -> R.string.format_audio
    },
)

@Composable
fun workTypeText(type: WorkType): String = stringResource(
    when (type) {
        WorkType.NOVEL -> R.string.work_type_novel
        WorkType.NOVELLA -> R.string.work_type_novella
        WorkType.SHORT_STORY -> R.string.work_type_short_story
        WorkType.STORY_COLLECTION -> R.string.work_type_story_collection
        WorkType.NOVELETTE -> R.string.work_type_novelette
        WorkType.NOVELETTA -> R.string.work_type_novelletta
        WorkType.POEM -> R.string.work_type_poem
        WorkType.PLAY -> R.string.work_type_play
        WorkType.ESSAY -> R.string.work_type_essay
        WorkType.NON_FICTION -> R.string.work_type_non_fiction
        WorkType.POETRY -> R.string.work_type_poetry
        WorkType.OTHER -> R.string.work_type_other
    },
)

fun readingActionLabelKey(status: ReadingStatus?, format: ReadingFormat): Int = when {
    status == null || status == ReadingStatus.PLANNED || status == ReadingStatus.ABANDONED ->
        if (format == ReadingFormat.AUDIO) R.string.reading_start_audio else R.string.reading_start_ebook
    status == ReadingStatus.IN_PROGRESS -> R.string.reading_open_record
    status == ReadingStatus.PAUSED -> R.string.reading_resume
    else -> R.string.reading_reread
}
