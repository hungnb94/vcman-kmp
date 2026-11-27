package com.tekome.vcman.data

import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection

internal val testRubric =
    Rubric(
        id = "r1",
        title = "Seed VC Rubric",
        description = "Early-stage deals",
        sections =
            listOf(
                RubricSection(
                    id = "s1",
                    name = "Team",
                    questions =
                        listOf(
                            RubricQuestion(id = "q1", text = "Founder experience", weight = 2.0, guidance = "Prior exits count"),
                            RubricQuestion(id = "q2", text = "Team size", weight = 1.0, guidance = ""),
                        ),
                ),
                RubricSection(
                    id = "s2",
                    name = "Market",
                    questions = listOf(RubricQuestion(id = "q3", text = "Market size", weight = 1.5, guidance = "")),
                ),
            ),
        updatedAtEpochMillis = 10L,
    )
