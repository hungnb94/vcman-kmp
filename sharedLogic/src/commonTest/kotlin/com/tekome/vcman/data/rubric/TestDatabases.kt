package com.tekome.vcman.data.rubric

import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher

internal expect fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase>

internal expect fun fileDatabaseBuilder(path: String): RoomDatabase.Builder<VcmanDatabase>

internal expect fun newTempDatabasePath(): String

internal expect fun deleteDatabaseFiles(path: String)

internal fun RoomDatabase.Builder<VcmanDatabase>.buildForTest(
    dispatcher: CoroutineDispatcher,
    nowMillis: () -> Long = { SEED_TIME },
): VcmanDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(dispatcher)
        .addCallback(RubricSeedCallback(nowMillis))
        .build()

internal const val SEED_TIME = 1_000L
