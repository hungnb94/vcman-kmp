package com.tekome.vcman.data

import com.tekome.vcman.domain.ProjectScoreReport
import com.tekome.vcman.domain.QuestionScoreResult
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.ScoreSectionResult

/** Builds the report from the stored rubric; the model only contributes scores, comments and sources. */
internal object RubricScoreReconciler {
    fun reconcile(
        rubric: Rubric,
        envelope: ScoreEnvelope,
        generatedAtEpochMillis: Long,
    ): Result<ProjectScoreReport> {
        if (envelope.scores.isEmpty()) {
            return failure(AnalysisError.AmbiguousSubject(envelope.overallSummary))
        }
        val scoresById = envelope.scores.distinctBy { it.id }.associateBy { it.id }
        val sections =
            rubric.sections.filter { it.questions.isNotEmpty() }.map { section ->
                ScoreSectionResult(
                    name = section.name,
                    questions =
                        section.questions.map { question ->
                            val score =
                                scoresById[question.id]
                                    ?: return failure(AnalysisError.InvalidResponse("Missing score for question '${question.id}'"))
                            if (score.rawScore !in 0.0..QuestionScoreResult.MAX_RAW_SCORE) {
                                return failure(AnalysisError.InvalidResponse("Question '${question.id}' has an out-of-range rawScore"))
                            }
                            QuestionScoreResult(
                                id = question.id,
                                label = question.text,
                                weight = question.weight,
                                rawScore = score.rawScore,
                                comment = score.comment,
                                sourceUrl = score.sourceUrl,
                            )
                        },
                )
            }
        return Result.success(
            ProjectScoreReport(
                subjectName = envelope.subjectName,
                rubricTitle = rubric.title,
                overallSummary = envelope.overallSummary,
                sections = sections,
                generatedAtEpochMillis = generatedAtEpochMillis,
            ),
        )
    }

    private fun failure(error: AnalysisError): Result<ProjectScoreReport> = Result.failure(AnalysisException(error))
}
