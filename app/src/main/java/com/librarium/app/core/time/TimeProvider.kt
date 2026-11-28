package com.librarium.app.core.time

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over the device clock and monotonic timer so that timer rules can be
 * exercised in JVM tests without Android.
 */
interface TimeProvider {
    fun nowEpochMs(): Long
    fun nowInstant(): Instant
    fun currentZone(): ZoneId
    fun today(): LocalDate
    fun elapsedRealtimeMs(): Long
    fun bootCount(): Long?
}

@Singleton
class AndroidTimeProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : TimeProvider {

    override fun nowEpochMs(): Long = System.currentTimeMillis()

    override fun nowInstant(): Instant = Instant.ofEpochMilli(nowEpochMs())

    override fun currentZone(): ZoneId = ZoneId.systemDefault()

    override fun today(): LocalDate = LocalDate.now(currentZone())

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Long? = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT).toLong()
    }.getOrNull()
}
