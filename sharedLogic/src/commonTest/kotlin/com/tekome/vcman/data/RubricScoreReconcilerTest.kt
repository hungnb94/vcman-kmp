package com.tekome.vcman.data

import com.tekome.vcman.domain.RubricSection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RubricScoreReconcilerTest {
    private fun envelope(vararg scores: QuestionScore) =
        ScoreEnvelope(subjectName = "Acme", overallSummary = "Summary", scores = scores.toList())

    private fun score(
        id: String,
        rawScore: Double = 5.0,
    ) = QuestionScore(id = id, rawScore = rawScore, comment = "c-$id", sourceUrl = "https://example.com/$id")

    private val allScores = arrayOf(score("q1", 8.0), score("q2", 6.0), score("q3", 4.0))

    private fun errorOf(result: Result<*>): AnalysisError = assertIs<AnalysisException>(result.exceptionOrNull()).error

    @Test
    fun reconcile_takesStructureFromRubricAndScoresFromModel() {
        val report = RubricScoreReconciler.reconcile(testRubric, envelope(*allScores), generatedAtEpochMillis = 7L).getOrThrow()

        assertEquals("Acme", report.subjectName)
        assertEquals("Seed VC Rubric", report.rubricTitle)
        assertEquals("Summary", report.overallSummary)
        assertEquals(7L, report.generatedAtEpochMillis)
        assertEquals(listOf("Team", "Market"), report.sections.map { it.name })
        val q1 = report.sections[0].questions[0]
        assertEquals("q1", q1.id)
        assertEquals("Founder experience", q1.label)
        assertEquals(2.0, q1.weight)
        assertEquals(8.0, q1.rawScore)
        assertEquals("c-q1", q1.comment)
        assertEquals("https://example.com/q1", q1.sourceUrl)
        assertEquals(16.0 + 6.0 + 6.0, report.grandTotal)
        assertEquals(45.0, report.grandMax)
    }

    @Test
    fun reconcile_followsRubricOrderNotModelOrder() {
        val report = RubricScoreReconciler.reconcile(testRubric, envelope(*allScores.reversedArray()), 0L).getOrThrow()

        assertEquals(listOf("q1", "q2", "q3"), report.sections.flatMap { s -> s.questions.map { it.id } })
    }

    @Test
    fun reconcile_missingQuestionIsInvalidResponse() {
        val result = RubricScoreReconciler.reconcile(testRubric, envelope(score("q1"), score("q3")), 0L)

        val error = assertIs<AnalysisError.InvalidResponse>(errorOf(result))
        assertTrue("q2" in error.reason)
    }

    @Test
    fun reconcile_unknownIdsAreIgnored() {
        val report = RubricScoreReconciler.reconcile(testRubric, envelope(*allScores, score("made-up", 99.0)), 0L).getOrThrow()

        assertEquals(3, report.sections.sumOf { it.questions.size })
    }

    @Test
    fun reconcile_duplicateIdKeepsFirstScore() {
        val report = RubricScoreReconciler.reconcile(testRubric, envelope(*allScores, score("q1", 1.0)), 0L).getOrThrow()

        assertEquals(8.0, report.sections[0].questions[0].rawScore)
    }

    @Test
    fun reconcile_rawScoreOutsideZeroToTenIsInvalidResponse() {
        listOf(-0.1, 10.1, 85.0).forEach { raw ->
            val result = RubricScoreReconciler.reconcile(testRubric, envelope(score("q1", raw), score("q2"), score("q3")), 0L)

            assertIs<AnalysisError.InvalidResponse>(errorOf(result), "rawScore $raw")
        }
    }

    @Test
    fun reconcile_boundaryScoresAreAccepted() {
        val report = RubricScoreReconciler.reconcile(testRubric, envelope(score("q1", 0.0), score("q2", 10.0), score("q3")), 0L).getOrThrow()

        assertEquals(listOf(0.0, 10.0), report.sections[0].questions.map { it.rawScore })
    }

    @Test
    fun reconcile_emptyScoresIsAmbiguousSubjectWithSummary() {
        val result =
            RubricScoreReconciler.reconcile(
                testRubric,
                ScoreEnvelope(subjectName = "X", overallSummary = "Ambiguous: X Inc vs X Corp", scores = emptyList()),
                0L,
            )

        assertEquals(AnalysisError.AmbiguousSubject("Ambiguous: X Inc vs X Corp"), errorOf(result))
    }

    @Test
    fun reconcile_dropsSectionsWithoutQuestions() {
        val rubric = testRubric.copy(sections = testRubric.sections + RubricSection(id = "s3", name = "Empty", questions = emptyList()))

        val report = RubricScoreReconciler.reconcile(rubric, envelope(*allScores), 0L).getOrThrow()

        assertEquals(listOf("Team", "Market"), report.sections.map { it.name })
    }
}
