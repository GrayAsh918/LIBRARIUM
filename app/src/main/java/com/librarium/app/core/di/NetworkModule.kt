package com.librarium.app.core.di

import android.content.Context
import com.librarium.app.core.diagnostics.AndroidCatalogueDiagnostics
import com.librarium.app.core.diagnostics.CatalogueDiagnostics
import com.librarium.app.core.network.AndroidNetworkStatus
import com.librarium.app.core.network.NetworkStatus
import com.librarium.app.data.remote.BookSearchProvider
import com.librarium.app.data.remote.FantLabProvider
import com.librarium.app.data.remote.GoogleBooksProvider
import com.librarium.app.data.remote.OpenLibraryProvider
import com.librarium.app.data.remote.SeriesCatalogueSource
import com.librarium.app.data.remote.WikidataProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val USER_AGENT = "LIBRARIUM/0.2 (Android book catalogue search)"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build(),
            )
        }
        .build()

    @Provides
    @Singleton
    fun provideFantLabProvider(client: OkHttpClient, json: Json): FantLabProvider =
        FantLabProvider(client, json)

    @Provides
    @Singleton
    fun provideGoogleBooksProvider(client: OkHttpClient, json: Json): GoogleBooksProvider =
        GoogleBooksProvider(client, json)

    @Provides
    @Singleton
    fun provideOpenLibraryProvider(client: OkHttpClient, json: Json): OpenLibraryProvider =
        OpenLibraryProvider(client, json)

    @Provides
    @Singleton
    fun provideWikidataProvider(client: OkHttpClient, json: Json): WikidataProvider =
        WikidataProvider(client, json)

    /** FantLab is first for Russian metadata; the others remain independent. */
    @Provides
    @Singleton
    fun provideSearchProviders(
        fantLab: FantLabProvider,
        openLibrary: OpenLibraryProvider,
        wikidata: WikidataProvider,
        googleBooks: GoogleBooksProvider,
    ): @JvmSuppressWildcards List<BookSearchProvider> =
        listOf(fantLab, openLibrary, wikidata, googleBooks)

    @Provides
    @Singleton
    fun provideSeriesCatalogueSource(fantLab: FantLabProvider): SeriesCatalogueSource = fantLab

    @Provides
    @Singleton
    fun provideSeriesSyncScheduler(synchronizer: com.librarium.app.data.repository.SeriesCatalogueSynchronizer):
        com.librarium.app.data.repository.SeriesSyncScheduler = synchronizer

    @Provides
    @Singleton
    fun provideNetworkStatus(@ApplicationContext context: Context): NetworkStatus =
        AndroidNetworkStatus(context)

    @Provides
    @Singleton
    fun provideCatalogueDiagnostics(): CatalogueDiagnostics = AndroidCatalogueDiagnostics()
}
