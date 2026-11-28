package com.librarium.app.core.diagnostics

import android.util.Log
import com.librarium.app.domain.catalogue.SearchProviderStatus
import com.librarium.app.domain.model.ExternalProvider
import javax.inject.Inject
import javax.inject.Singleton

/** Diagnostics stay in logcat; user-facing UI never receives stack traces or HTTP details. */
interface CatalogueDiagnostics {
    fun providerResult(
        provider: ExternalProvider,
        status: SearchProviderStatus,
        httpCode: Int?,
        message: String?,
    )

    /** Diagnostics for a conflicting external identifier; never shown as a stack trace in UI. */
    fun importConflict(message: String) = Unit
}

@Singleton
class AndroidCatalogueDiagnostics @Inject constructor() : CatalogueDiagnostics {
    override fun providerResult(
        provider: ExternalProvider,
        status: SearchProviderStatus,
        httpCode: Int?,
        message: String?,
    ) {
        Log.w(
            TAG,
            "provider=${provider.name} status=$status http=${httpCode ?: "-"} detail=${message.orEmpty().take(200)}",
        )
    }

    override fun importConflict(message: String) {
        Log.w(TAG, "import conflict: ${message.take(300)}")
    }

    private companion object {
        const val TAG = "LIBRARIUM_CATALOGUE"
    }
}
