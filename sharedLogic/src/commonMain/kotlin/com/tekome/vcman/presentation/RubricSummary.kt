package com.tekome.vcman.presentation

import com.tekome.vcman.domain.Rubric

data class RubricSummary(
    val id: String,
    val title: String,
    val questionCount: Int,
    val updatedAtEpochMillis: Long,
)

internal fun Rubric.toSummary(): RubricSummary = RubricSummary(id, title, questionCount, updatedAtEpochMillis)
