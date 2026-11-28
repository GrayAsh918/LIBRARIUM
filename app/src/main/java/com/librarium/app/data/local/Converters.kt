package com.librarium.app.data.local

import androidx.room.TypeConverter
import com.librarium.app.domain.model.CoverOwnerType
import com.librarium.app.domain.model.EditionFormat
import com.librarium.app.domain.model.ExternalProvider
import com.librarium.app.domain.model.ReadingFormat
import com.librarium.app.domain.model.ReadingStatus
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesSyncStatus
import com.librarium.app.domain.model.SessionEntryMode
import com.librarium.app.domain.model.SessionState
import com.librarium.app.domain.model.WorkType

class Converters {
    @TypeConverter fun workTypeToString(value: WorkType): String = value.name

    @TypeConverter fun stringToWorkType(value: String): WorkType =
        enumValueOrDefault(value, WorkType.OTHER)

    @TypeConverter fun editionFormatToString(value: EditionFormat?): String? = value?.name

    @TypeConverter fun stringToEditionFormat(value: String?): EditionFormat? =
        value?.let { enumValueOrDefault<EditionFormat>(it, EditionFormat.OTHER) }

    @TypeConverter fun readingFormatToString(value: ReadingFormat): String = value.name

    @TypeConverter fun stringToReadingFormat(value: String): ReadingFormat =
        enumValueOrDefault(value, ReadingFormat.EBOOK)

    @TypeConverter fun readingStatusToString(value: ReadingStatus): String = value.name

    @TypeConverter fun stringToReadingStatus(value: String): ReadingStatus =
        enumValueOrDefault(value, ReadingStatus.PLANNED)

    @TypeConverter fun entryModeToString(value: SessionEntryMode): String = value.name

    @TypeConverter fun stringToEntryMode(value: String): SessionEntryMode =
        enumValueOrDefault(value, SessionEntryMode.MANUAL)

    @TypeConverter fun sessionStateToString(value: SessionState): String = value.name

    @TypeConverter fun stringToSessionState(value: String): SessionState =
        enumValueOrDefault(value, SessionState.COMPLETED)

    @TypeConverter fun coverOwnerToString(value: CoverOwnerType): String = value.name

    @TypeConverter fun stringToCoverOwner(value: String): CoverOwnerType =
        enumValueOrDefault(value, CoverOwnerType.WORK)

    @TypeConverter fun providerToString(value: ExternalProvider): String = value.name

    @TypeConverter fun stringToProvider(value: String): ExternalProvider =
        enumValueOrDefault(value, ExternalProvider.OTHER)

    @TypeConverter fun seriesSyncStatusToString(value: SeriesSyncStatus): String = value.name

    @TypeConverter fun stringToSeriesSyncStatus(value: String): SeriesSyncStatus =
        enumValueOrDefault(value, SeriesSyncStatus.NOT_LOADED)

    @TypeConverter fun seriesCatalogueStatusToString(value: SeriesCatalogueStatus): String = value.name

    @TypeConverter fun stringToSeriesCatalogueStatus(value: String): SeriesCatalogueStatus =
        enumValueOrDefault(value, SeriesCatalogueStatus.INCOMPLETE)

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T =
        runCatching { enumValueOf<T>(value) }.getOrDefault(default)
}
