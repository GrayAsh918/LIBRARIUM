package com.librarium.app.data.remote

import com.librarium.app.domain.catalogue.ProviderSearchOutcome
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider

/** Independent catalogue adapter. Implementations never throw for expected remote failures. */
interface BookSearchProvider {
    val provider: ExternalProvider
    val timeoutMillis: Long
    suspend fun search(query: String, page: Int): ProviderSearchOutcome
}

internal fun httpFailure(
    provider: ExternalProvider,
    code: Int,
    message: String? = null,
): ProviderSearchOutcome = ProviderSearchOutcome(
    provider = provider,
    status = when {
        code == 429 -> SearchProviderStatus.RATE_LIMITED
        code in 500..599 -> SearchProviderStatus.UNAVAILABLE
        else -> SearchProviderStatus.UNAVAILABLE
    },
    httpCode = code,
    technicalMessage = message,
)

internal fun unexpectedFailure(
    provider: ExternalProvider,
    throwable: Throwable,
): ProviderSearchOutcome {
    val kind = throwable::class.java.simpleName
    return ProviderSearchOutcome(
        provider = provider,
        status = if (kind.contains("Timeout", ignoreCase = true)) {
            SearchProviderStatus.TIMEOUT
        } else {
            SearchProviderStatus.UNAVAILABLE
        },
        technicalMessage = "$kind: ${throwable.message.orEmpty().take(160)}",
    )
}
