package com.librarium.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.librarium.app.R

/** Route constants for every destination in the app. */
object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"

    const val WORK_DETAIL = "work/{workId}"
    const val WORK_EDIT = "work-edit?workId={workId}"
    const val READING_RECORD = "reading/{recordId}"
    const val COLLECTION_DETAIL = "collection/{collectionId}"
    const val COLLECTION_EDIT = "collection-edit?collectionId={collectionId}"
    const val SERIES_DETAIL = "series/{seriesId}"
    const val SERIES_EDIT = "series-edit?seriesId={seriesId}"
    const val CATALOG = "catalog"
    const val BACKUP = "backup"

    fun workDetail(workId: String) = "work/$workId"
    fun workEdit(workId: String?) = if (workId.isNullOrBlank()) "work-edit" else "work-edit?workId=$workId"
    fun readingRecord(recordId: String) = "reading/$recordId"
    fun collectionDetail(collectionId: String) = "collection/$collectionId"
    fun collectionEdit(collectionId: String?) =
        if (collectionId.isNullOrBlank()) "collection-edit" else "collection-edit?collectionId=$collectionId"
    fun seriesDetail(seriesId: String) = "series/$seriesId"
    fun seriesEdit(seriesId: String?) =
        if (seriesId.isNullOrBlank()) "series-edit" else "series-edit?seriesId=$seriesId"
}

data class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
)

val topLevelDestinations = listOf(
    TopLevelDestination(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    TopLevelDestination(Routes.LIBRARY, R.string.nav_library, Icons.Filled.List),
    TopLevelDestination(Routes.STATISTICS, R.string.nav_statistics, Icons.Filled.DateRange),
    TopLevelDestination(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)
