package com.tekome.vcman.data.rubric

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor

@Database(
    entities = [RubricEntity::class, SectionEntity::class, QuestionEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(VcmanDatabaseConstructor::class)
abstract class VcmanDatabase : RoomDatabase() {
    internal abstract fun rubricDao(): RubricDao

    companion object {
        const val FILE_NAME = "vcman.db"
    }
}

@Suppress("KotlinNoActualForExpect")
expect object VcmanDatabaseConstructor : RoomDatabaseConstructor<VcmanDatabase> {
    override fun initialize(): VcmanDatabase
}
