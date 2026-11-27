package com.tekome.vcman.data.rubric

import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation

@Entity(tableName = RubricEntity.TABLE)
internal data class RubricEntity(
    @PrimaryKey @ColumnInfo(name = COL_ID) val id: String,
    @ColumnInfo(name = COL_TITLE) val title: String,
    @ColumnInfo(name = COL_DESCRIPTION) val description: String,
    @ColumnInfo(name = COL_UPDATED_AT) val updatedAt: Long,
) {
    companion object {
        const val TABLE = "rubric"
        const val COL_ID = "id"
        const val COL_TITLE = "title"
        const val COL_DESCRIPTION = "description"
        const val COL_UPDATED_AT = "updated_at"
    }
}

@Entity(
    tableName = SectionEntity.TABLE,
    foreignKeys = [
        ForeignKey(
            entity = RubricEntity::class,
            parentColumns = [RubricEntity.COL_ID],
            childColumns = [SectionEntity.COL_RUBRIC_ID],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(SectionEntity.COL_RUBRIC_ID)],
)
internal data class SectionEntity(
    @PrimaryKey @ColumnInfo(name = COL_ID) val id: String,
    @ColumnInfo(name = COL_RUBRIC_ID) val rubricId: String,
    @ColumnInfo(name = COL_NAME) val name: String,
    @ColumnInfo(name = COL_POSITION) val position: Int,
) {
    companion object {
        const val TABLE = "rubric_section"
        const val COL_ID = "id"
        const val COL_RUBRIC_ID = "rubric_id"
        const val COL_NAME = "name"
        const val COL_POSITION = "position"
    }
}

@Entity(
    tableName = QuestionEntity.TABLE,
    foreignKeys = [
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = [SectionEntity.COL_ID],
            childColumns = [QuestionEntity.COL_SECTION_ID],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(QuestionEntity.COL_SECTION_ID)],
)
internal data class QuestionEntity(
    @PrimaryKey @ColumnInfo(name = COL_ID) val id: String,
    @ColumnInfo(name = COL_SECTION_ID) val sectionId: String,
    @ColumnInfo(name = COL_TEXT) val text: String,
    @ColumnInfo(name = COL_WEIGHT) val weight: Double,
    @ColumnInfo(name = COL_GUIDANCE) val guidance: String,
    @ColumnInfo(name = COL_POSITION) val position: Int,
) {
    companion object {
        const val TABLE = "rubric_question"
        const val COL_ID = "id"
        const val COL_SECTION_ID = "section_id"
        const val COL_TEXT = "text"
        const val COL_WEIGHT = "weight"
        const val COL_GUIDANCE = "guidance"
        const val COL_POSITION = "position"
    }
}

internal data class SectionWithQuestions(
    @Embedded val section: SectionEntity,
    @Relation(parentColumns = [SectionEntity.COL_ID], entityColumns = [QuestionEntity.COL_SECTION_ID])
    val questions: List<QuestionEntity>,
)

internal data class RubricWithSections(
    @Embedded val rubric: RubricEntity,
    @Relation(
        entity = SectionEntity::class,
        parentColumns = [RubricEntity.COL_ID],
        entityColumns = [SectionEntity.COL_RUBRIC_ID],
    )
    val sections: List<SectionWithQuestions>,
)
