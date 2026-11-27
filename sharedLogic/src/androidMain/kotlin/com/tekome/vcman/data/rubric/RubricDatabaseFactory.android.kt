package com.tekome.vcman.data.rubric

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase

internal fun createRubricDatabaseBuilder(context: Context): RoomDatabase.Builder<VcmanDatabase> {
    val appContext = context.applicationContext
    val path = appContext.getDatabasePath(VcmanDatabase.FILE_NAME).absolutePath
    return Room.databaseBuilder(appContext, path) { VcmanDatabaseConstructor.initialize() }
}
