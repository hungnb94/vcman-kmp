package com.tekome.vcman.presentation

import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection

sealed interface RubricFieldError {
    data object BlankTitle : RubricFieldError

    data class BlankSectionName(
        val sectionId: String,
    ) : RubricFieldError

    data class BlankQuestionText(
        val questionId: String,
    ) : RubricFieldError

    data class WeightNotANumber(
        val questionId: String,
    ) : RubricFieldError

    /** The weight is ≤ 0 or above [QuestionDraft.MAX_WEIGHT]. */
    data class WeightOutOfRange(
        val questionId: String,
    ) : RubricFieldError
}

enum class MoveDirection { Up, Down }

data class QuestionDraft(
    val id: String,
    val text: String,
    val weightText: String,
    val guidance: String,
) {
    /** The weight when [weightText] is a decimal number; `,` is accepted as the decimal separator. */
    val weight: Double?
        get() =
            weightText
                .trim()
                .replace(',', '.')
                .toDoubleOrNull()
                ?.takeUnless { it.isNaN() }

    internal fun errors(): List<RubricFieldError> =
        buildList {
            if (text.isBlank()) add(RubricFieldError.BlankQuestionText(id))
            val weight = weight
            when {
                weight == null -> add(RubricFieldError.WeightNotANumber(id))
                weight <= 0.0 || weight > MAX_WEIGHT -> add(RubricFieldError.WeightOutOfRange(id))
            }
        }

    companion object {
        const val MAX_WEIGHT = 100.0

        fun from(question: RubricQuestion): QuestionDraft =
            QuestionDraft(question.id, question.text, formatWeight(question.weight), question.guidance)

        private fun formatWeight(weight: Double): String = weight.toString().removeSuffix(".0")
    }
}

data class SectionDraft(
    val id: String,
    val name: String,
    val questions: List<QuestionDraft>,
)

/** Editable copy of a [Rubric]; every edit returns a new draft and leaves this one unchanged. */
data class RubricDraft(
    val title: String,
    val description: String,
    val sections: List<SectionDraft>,
) {
    val errors: List<RubricFieldError>
        get() =
            buildList {
                if (title.isBlank()) add(RubricFieldError.BlankTitle)
                sections.forEach { section ->
                    if (section.name.isBlank()) add(RubricFieldError.BlankSectionName(section.id))
                    section.questions.forEach { addAll(it.errors()) }
                }
            }

    fun withTitle(title: String): RubricDraft = copy(title = title)

    fun withDescription(description: String): RubricDraft = copy(description = description)

    fun addSection(
        id: String,
        name: String,
    ): RubricDraft = copy(sections = sections + SectionDraft(id, name, emptyList()))

    fun renameSection(
        sectionId: String,
        name: String,
    ): RubricDraft = updateSection(sectionId) { it.copy(name = name) }

    fun deleteSection(sectionId: String): RubricDraft = copy(sections = sections.filterNot { it.id == sectionId })

    fun moveSection(
        sectionId: String,
        direction: MoveDirection,
    ): RubricDraft = copy(sections = sections.move(sections.indexOfFirst { it.id == sectionId }, direction))

    fun addQuestion(
        sectionId: String,
        question: QuestionDraft,
    ): RubricDraft = updateSection(sectionId) { it.copy(questions = it.questions + question) }

    /** Replaces the question with the same id as [question], wherever it is. */
    fun editQuestion(question: QuestionDraft): RubricDraft =
        updateQuestions { questions -> questions.map { if (it.id == question.id) question else it } }

    fun deleteQuestion(questionId: String): RubricDraft = updateQuestions { questions -> questions.filterNot { it.id == questionId } }

    fun moveQuestion(
        sectionId: String,
        questionId: String,
        direction: MoveDirection,
    ): RubricDraft =
        updateSection(sectionId) { section ->
            section.copy(questions = section.questions.move(section.questions.indexOfFirst { it.id == questionId }, direction))
        }

    /** Returns null while [errors] is not empty. Text fields are trimmed. */
    fun toRubric(
        id: String,
        updatedAtEpochMillis: Long,
    ): Rubric? {
        if (errors.isNotEmpty()) return null
        return Rubric(
            id = id,
            title = title.trim(),
            description = description.trim(),
            sections =
                sections.map { section ->
                    RubricSection(
                        id = section.id,
                        name = section.name.trim(),
                        questions =
                            section.questions.map { question ->
                                RubricQuestion(
                                    id = question.id,
                                    text = question.text.trim(),
                                    weight = requireNotNull(question.weight),
                                    guidance = question.guidance.trim(),
                                )
                            },
                    )
                },
            updatedAtEpochMillis = updatedAtEpochMillis,
        )
    }

    private fun updateSection(
        sectionId: String,
        change: (SectionDraft) -> SectionDraft,
    ): RubricDraft = copy(sections = sections.map { if (it.id == sectionId) change(it) else it })

    private fun updateQuestions(change: (List<QuestionDraft>) -> List<QuestionDraft>): RubricDraft =
        copy(sections = sections.map { it.copy(questions = change(it.questions)) })

    companion object {
        val Empty: RubricDraft = RubricDraft(title = "", description = "", sections = emptyList())

        fun from(rubric: Rubric): RubricDraft =
            RubricDraft(
                title = rubric.title,
                description = rubric.description,
                sections =
                    rubric.sections.map { section ->
                        SectionDraft(section.id, section.name, section.questions.map(QuestionDraft::from))
                    },
            )
    }
}

private fun <T> List<T>.move(
    index: Int,
    direction: MoveDirection,
): List<T> {
    val target =
        when (direction) {
            MoveDirection.Up -> index - 1
            MoveDirection.Down -> index + 1
        }
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}
