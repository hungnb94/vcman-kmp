package com.tekome.vcman.data.rubric

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import com.tekome.vcman.data.SampleRubrics

internal class RubricSeedCallback(
    private val nowMillis: () -> Long,
) : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        val entities = SampleRubrics.cryptoBenchScore.copy(updatedAtEpochMillis = nowMillis()).toEntities()
        connection.prepare(INSERT_RUBRIC).use { statement ->
            statement.bindText(1, entities.rubric.id)
            statement.bindText(2, entities.rubric.title)
            statement.bindText(3, entities.rubric.description)
            statement.bindLong(4, entities.rubric.updatedAt)
            statement.step()
        }
        entities.sections.forEach { section ->
            connection.prepare(INSERT_SECTION).use { statement ->
                statement.bindText(1, section.id)
                statement.bindText(2, section.rubricId)
                statement.bindText(3, section.name)
                statement.bindLong(4, section.position.toLong())
                statement.step()
            }
        }
        entities.questions.forEach { question ->
            connection.prepare(INSERT_QUESTION).use { statement ->
                statement.bindText(1, question.id)
                statement.bindText(2, question.sectionId)
                statement.bindText(3, question.text)
                statement.bindDouble(4, question.weight)
                statement.bindText(5, question.guidance)
                statement.bindLong(6, question.position.toLong())
                statement.step()
            }
        }
    }

    private companion object {
        val INSERT_RUBRIC =
            insertSql(
                RubricEntity.TABLE,
                RubricEntity.COL_ID,
                RubricEntity.COL_TITLE,
                RubricEntity.COL_DESCRIPTION,
                RubricEntity.COL_UPDATED_AT,
            )
        val INSERT_SECTION =
            insertSql(
                SectionEntity.TABLE,
                SectionEntity.COL_ID,
                SectionEntity.COL_RUBRIC_ID,
                SectionEntity.COL_NAME,
                SectionEntity.COL_POSITION,
            )
        val INSERT_QUESTION =
            insertSql(
                QuestionEntity.TABLE,
                QuestionEntity.COL_ID,
                QuestionEntity.COL_SECTION_ID,
                QuestionEntity.COL_TEXT,
                QuestionEntity.COL_WEIGHT,
                QuestionEntity.COL_GUIDANCE,
                QuestionEntity.COL_POSITION,
            )

        fun insertSql(
            table: String,
            vararg columns: String,
        ): String =
            "INSERT INTO $table (${columns.joinToString()}) VALUES (${columns.joinToString { "?" }})"
    }
}
