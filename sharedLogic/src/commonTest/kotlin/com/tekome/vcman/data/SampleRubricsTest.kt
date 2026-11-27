package com.tekome.vcman.data

import kotlin.test.Test
import kotlin.test.assertEquals

class SampleRubricsTest {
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
}
