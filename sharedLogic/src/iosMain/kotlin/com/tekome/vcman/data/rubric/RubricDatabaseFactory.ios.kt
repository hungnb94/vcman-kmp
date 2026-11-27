package com.tekome.vcman.data.rubric

import androidx.room3.Room
import androidx.room3.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

internal fun createRubricDatabaseBuilder(): RoomDatabase.Builder<VcmanDatabase> =
    Room.databaseBuilder(applicationSupportDirectory() + "/" + VcmanDatabase.FILE_NAME) {
        VcmanDatabaseConstructor.initialize()
    }

@OptIn(ExperimentalForeignApi::class)
private fun applicationSupportDirectory(): String {
    val directory: NSURL? =
        NSFileManager.defaultManager.URLForDirectory(
            directory = NSApplicationSupportDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
    return requireNotNull(directory?.path) { "Application Support directory is unavailable" }
}
