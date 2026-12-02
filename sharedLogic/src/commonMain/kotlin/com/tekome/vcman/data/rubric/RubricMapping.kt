package com.tekome.vcman.data.rubric

import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection

internal class RubricEntities(
    val rubric: RubricEntity,
    val sections: List<SectionEntity>,
    val questions: List<QuestionEntity>,
)

internal fun Rubric.toEntities(): RubricEntities =
    RubricEntities(
        rubric = RubricEntity(id = id, title = title, description = description, updatedAt = updatedAtEpochMillis),
        sections =
            sections.mapIndexed { index, section ->
                SectionEntity(id = section.id, rubricId = id, name = section.name, position = index)
            },
        questions =
            sections.flatMap { section ->
                section.questions.mapIndexed { index, question ->
                    QuestionEntity(
                        id = question.id,
                        sectionId = section.id,
                        text = question.text,
                        weight = question.weight,
                        guidance = question.guidance,
                        position = index,
                    )
                }
            },
    )

internal fun RubricWithSections.toDomain(): Rubric =
    Rubric(
        id = rubric.id,
        title = rubric.title,
        description = rubric.description,
        sections =
            sections
                .sortedBy { it.section.position }
                .map { (section, questions) ->
                    RubricSection(
                        id = section.id,
                        name = section.name,
                        questions =
                            questions
                                .sortedBy { it.position }
                                .map { RubricQuestion(it.id, it.text, it.weight, it.guidance) },
                    )
                },
        updatedAtEpochMillis = rubric.updatedAt,
    )
