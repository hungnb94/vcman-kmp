package com.tekome.vcman.data.rubric

import androidx.room3.withWriteTransaction
import com.tekome.vcman.domain.Rubric
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface RubricRepository {
    fun observeAll(): Flow<List<Rubric>>

    suspend fun get(id: String): Rubric?

    suspend fun save(rubric: Rubric)

    suspend fun delete(id: String)
}

internal class RoomRubricRepository(
    private val database: VcmanDatabase,
) : RubricRepository {
    private val dao = database.rubricDao()

    override fun observeAll(): Flow<List<Rubric>> = dao.observeAll().map { rubrics -> rubrics.map { it.toDomain() } }

    override suspend fun get(id: String): Rubric? = dao.get(id)?.toDomain()

    override suspend fun save(rubric: Rubric) {
        val entities = rubric.toEntities()
        database.withWriteTransaction {
            // Update-then-insert instead of @Upsert: @Upsert detects the conflict by parsing the
            // SQLite exception message, which the Android host-test stubs drop.
            if (dao.update(entities.rubric) == 0) dao.insert(entities.rubric)
            dao.deleteSections(rubric.id)
            dao.insertSections(entities.sections)
            dao.insertQuestions(entities.questions)
        }
    }

    override suspend fun delete(id: String) = dao.delete(id)
}
