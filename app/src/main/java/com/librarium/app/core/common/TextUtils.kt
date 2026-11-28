package com.librarium.app.core.common

import java.util.Locale

/** Normalizes text for case-insensitive search and author de-duplication. */
fun normalizeForMatch(value: String): String = value
    .trim()
    .lowercase(Locale.getDefault())
    .replace(Regex("\\s+"), " ")

/** Stable sorting key for titles, ignoring leading quotation marks. */
fun sortKeyFor(title: String): String = normalizeForMatch(title)
    .removePrefix("«")
    .removePrefix("\"")
    .removePrefix("'")
    .trim()

fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

fun formatIsoDate(value: String?): String = value.orEmpty()

fun parseMinutesToSeconds(minutes: String): Long? {
    val value = minutes.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (value <= 0.0 || value > 24 * 60) return null
    return (value * 60).toLong()
}
