package com.librarium.app.feature.grouping

import androidx.test.core.app.ApplicationProvider
import com.librarium.app.core.images.CoverStorage
import com.librarium.app.domain.model.Cover
import com.librarium.app.domain.model.Series
import com.librarium.app.domain.model.SeriesCatalogueItem
import com.librarium.app.domain.model.SeriesCatalogueStatus
import com.librarium.app.domain.model.SeriesDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GroupMappersTest {

    private fun cover(id: String, path: String) = Cover(
        id = id,
        relativePath = path,
        thumbnailRelativePath = null,
        mimeType = "image/jpeg",
        width = 100,
        height = 150,
        sha256 = id,
        sourceProvider = "FANTLAB",
        sourceUrl = null,
        createdAt = 1,
    )

    private fun item(id: String, title: String, cover: Cover?) = SeriesCatalogueItem(
        id = id,
        seriesId = "s1",
        title = title,
        originalTitle = null,
        altTitles = emptyList(),
        authors = "Автор",
        position = 1.0,
        positionLabel = "1",
        year = 1970,
        description = null,
        cover = cover,
        workId = null,
        status = SeriesCatalogueStatus.AVAILABLE,
        readingStatus = null,
        completed = false,
        activeRecordId = null,
        activeSeconds = 0,
    )

    private fun details(items: List<SeriesCatalogueItem>) = SeriesDetails(
        series = Series("s1", "Цикл", null, null, 1, 1),
        cover = null,
        members = emptyList(),
        catalogueItems = items,
    )

    @Test
    fun `cycle cover follows the first item in the current order`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val covers = File(context.filesDir, "covers").apply { mkdirs() }
        val first = File(covers, "first.jpg").apply { writeBytes(byteArrayOf(1)) }
        val second = File(covers, "second.jpg").apply { writeBytes(byteArrayOf(2)) }
        val storage = CoverStorage(context)
        val firstItem = item("i1", "Первая", cover("c1", "covers/first.jpg"))
        val secondItem = item("i2", "Вторая", cover("c2", "covers/second.jpg"))

        assertEquals(
            first.absolutePath,
            details(listOf(firstItem, secondItem)).toGroupUi(storage).coverPath,
        )
        assertEquals(
            second.absolutePath,
            details(listOf(secondItem, firstItem)).toGroupUi(storage).coverPath,
        )
        assertNull(details(listOf(firstItem.copy(cover = null), secondItem)).toGroupUi(storage).coverPath)
    }
}
