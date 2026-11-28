package com.librarium.app.core.di

import com.librarium.app.data.remote.GoogleBooksProvider
import com.librarium.app.data.remote.OpenLibraryProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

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
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Provides
    @Singleton
    fun provideGoogleBooksProvider(client: OkHttpClient, json: Json): GoogleBooksProvider =
        GoogleBooksProvider(client, json)

    @Provides
    @Singleton
    fun provideOpenLibraryProvider(client: OkHttpClient, json: Json): OpenLibraryProvider =
        OpenLibraryProvider(client, json)
}
