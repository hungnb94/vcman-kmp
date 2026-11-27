package com.tekome.vcman.data.rubric

import androidx.room3.Room
import androidx.room3.RoomDatabase
import java.io.File

internal actual fun inMemoryDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase> =
    Room.inMemoryDatabaseBuilder { VcmanDatabaseConstructor.initialize() }

internal actual fun fileDatabaseBuilder(path: String): RoomDatabase.Builder<VcmanDatabase> =
    Room.databaseBuilder(path) { VcmanDatabaseConstructor.initialize() }

internal actual fun newTempDatabasePath(): String {
    val file = File.createTempFile("vcman-test", ".db")
    file.delete()
    return file.absolutePath
}

internal actual fun deleteDatabaseFiles(path: String) {
    listOf("", "-wal", "-shm", "-journal").forEach { File(path + it).delete() }
}
