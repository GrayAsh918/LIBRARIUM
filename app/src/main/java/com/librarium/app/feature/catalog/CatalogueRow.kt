package com.librarium.app.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.librarium.app.R
import com.librarium.app.design.component.CoverPlaceholder
import com.librarium.app.design.component.MetaText
import com.librarium.app.design.theme.LocalLibrariumColors
import com.librarium.app.domain.model.CatalogueBook
import com.librarium.app.domain.model.ExternalProvider

@Composable
internal fun CatalogueRow(book: CatalogueBook, importing: Boolean, onImport: () -> Unit) {
    val colors = LocalLibrariumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val coverUrl = book.coverUrl
        if (coverUrl != null) {
            AsyncImage(
                model = coverUrl,
                contentDescription = stringResource(R.string.a11y_cover_of, book.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 56.dp, height = 84.dp),
            )
        } else {
            CoverPlaceholder(
                title = book.title,
                modifier = Modifier.size(width = 56.dp, height = 84.dp),
                compact = true,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.authors.isNotEmpty()) MetaText(book.authors.joinToString(", "))
            val details = buildList {
                book.publishedYear?.let { add(it.toString()) }
                book.publisher?.let { add(it) }
                (book.isbn13 ?: book.isbn10)?.let { add(stringResource(R.string.catalog_isbn, it)) }
            }
            if (details.isNotEmpty()) MetaText(details.joinToString(" · "))
            MetaText(
                stringResource(
                    R.string.catalog_source,
                    stringResource(
                        if (book.provider == ExternalProvider.GOOGLE_BOOKS) {
                            R.string.source_google_books
                        } else {
                            R.string.source_open_library
                        },
                    ),
                ),
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = onImport, enabled = !importing) {
                if (importing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.catalog_import))
                }
            }
        }
    }
}
