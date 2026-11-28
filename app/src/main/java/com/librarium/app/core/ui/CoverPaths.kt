package com.librarium.app.core.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.librarium.app.domain.model.Cover
import java.io.File

/** Resolves the local thumbnail path for a stored cover, or null when the file is missing. */
@Composable
fun rememberCoverPath(cover: Cover?): String? {
    val context = LocalContext.current
    return remember(cover, context) { coverPath(context, cover) }
}

fun coverPath(context: Context, cover: Cover?): String? {
    if (cover == null) return null
    val relative = cover.thumbnailRelativePath ?: cover.relativePath
    val file = File(context.filesDir, relative)
    return if (file.exists()) file.absolutePath else null
}
