package com.tekome.vcman.data.rubric

import androidx.room3.Room
import androidx.room3.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

internal actual fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase> =
    Room.inMemoryDatabaseBuilder { VcmanDatabaseConstructor.initialize() }

internal actual fun fileDatabaseBuilder(path: String): RoomDatabase.Builder<VcmanDatabase> =
    Room.databaseBuilder(path) { VcmanDatabaseConstructor.initialize() }

internal actual fun newTempDatabasePath(): String = NSTemporaryDirectory() + "vcman-test-" + NSUUID().UUIDString + ".db"

@OptIn(ExperimentalForeignApi::class)
internal actual fun deleteDatabaseFiles(path: String) {
    listOf("", "-wal", "-shm", "-journal").forEach { NSFileManager.defaultManager.removeItemAtPath(path + it, null) }
}
