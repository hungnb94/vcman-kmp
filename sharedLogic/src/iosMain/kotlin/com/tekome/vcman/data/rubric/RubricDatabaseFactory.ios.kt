package com.tekome.vcman.data.rubric

import androidx.room3.Room
import androidx.room3.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

internal fun createRubricDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase> =
    Room.databaseBuilder(documentDirectory() + "/" + VcmanDatabase.FILE_NAME) {
        VcmanDatabaseConstructor.initialize()
    }

@OptIn(ExperimentalForeignApi::class)
private fun documentDirectory(): String {
    val directory: NSURL? =
        NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null,
        )
    return requireNotNull(directory?.path) { "Document directory is unavailable" }
}
