package com.tekome.vcman.domain

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

data class Rubric(
    val id: String,
    val title: String,
    val description: String,
    val sections: List<RubricSection>,
    val updatedAtEpochMillis: Long,
) {
    val questionCount: Int
        get() = sections.sumOf { it.questions.size }
}

data class RubricSection(
    val id: String,
    val name: String,
    val questions: List<RubricQuestion>,
) {
    val maxPoints: Double
        get() = questions.sumOf { it.maxPoints }
}

data class RubricQuestion(
    val id: String,
    val text: String,
    val weight: Double,
    val guidance: String,
) {
    val maxPoints: Double
        get() = weight * QuestionScoreResult.MAX_RAW_SCORE
}

fun interface IdGenerator {
    fun newId(): String

    companion object {
        @OptIn(ExperimentalUuidApi::class)
        val Random: IdGenerator = IdGenerator { Uuid.random().toString() }
    }
}
