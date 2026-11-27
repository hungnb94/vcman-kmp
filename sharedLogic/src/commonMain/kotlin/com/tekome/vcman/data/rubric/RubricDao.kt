package com.tekome.vcman.data.rubric

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface RubricDao {
    @Transaction
    @Query("SELECT * FROM ${RubricEntity.TABLE} ORDER BY ${RubricEntity.COL_UPDATED_AT} DESC")
    fun observeAll(): Flow<List<RubricWithSections>>

    @Transaction
    @Query("SELECT * FROM ${RubricEntity.TABLE} WHERE ${RubricEntity.COL_ID} = :id")
    suspend fun get(id: String): RubricWithSections?

    @Insert
    suspend fun insert(rubric: RubricEntity)

    @Update
    suspend fun update(rubric: RubricEntity): Int

    @Query("DELETE FROM ${SectionEntity.TABLE} WHERE ${SectionEntity.COL_RUBRIC_ID} = :rubricId")
    suspend fun deleteSections(rubricId: String)

    @Insert
    suspend fun insertSections(sections: List<SectionEntity>)

    @Insert
    suspend fun insertQuestions(questions: List<QuestionEntity>)

    @Query("DELETE FROM ${RubricEntity.TABLE} WHERE ${RubricEntity.COL_ID} = :id")
    suspend fun delete(id: String)
}
