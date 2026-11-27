package com.tekome.vcman.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SampleRubricsTest {
    @Test
    fun cryptoBenchScore_hasExpectedTitleAndMultilineText() {
        val sample = SampleRubrics.cryptoBenchScoreText

        assertEquals("Crypto Bench Score", sample.title)
        assertTrue(sample.text.isNotBlank())
        assertTrue(sample.text.lines().size > 1, "sample rubric text should be multi-line")
    }

    @Test
    fun cryptoBenchScore_hasFiveSectionsWithBenchmarkMaxPoints() {
        val rubric = SampleRubrics.cryptoBenchScore

        assertEquals("Crypto Bench Score", rubric.title)
        assertEquals(5, rubric.sections.size)
        listOf(30.0, 29.0, 10.0, 10.0, 25.0).zip(rubric.sections).forEach { (expected, section) ->
            assertEquals(expected, section.maxPoints, 1e-9, section.name)
        }
    }

    @Test
    fun cryptoBenchScore_hasUniqueIds() {
        val rubric = SampleRubrics.cryptoBenchScore
        val ids = rubric.sections.map { it.id } + rubric.sections.flatMap { s -> s.questions.map { it.id } }

        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun sampleRubric_rejectsBlankTitle() {
        assertFailsWith<IllegalArgumentException> { SampleRubric(title = "  ", text = "Some text") }
    }

    @Test
    fun sampleRubric_rejectsBlankText() {
        assertFailsWith<IllegalArgumentException> { SampleRubric(title = "Title", text = "  ") }
    }
}
