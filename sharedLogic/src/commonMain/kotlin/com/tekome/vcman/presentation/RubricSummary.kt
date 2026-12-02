package com.tekome.vcman.presentation

import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.domain.Rubric
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class RubricSummary(
    val id: String,
    val title: String,
    val questionCount: Int,
    val updatedAtEpochMillis: Long,
)

internal fun Rubric.toSummary(): RubricSummary = RubricSummary(id, title, questionCount, updatedAtEpochMillis)

/** Summaries of every stored rubric as a screen state; a read error becomes [failed] instead of crashing [scope]. */
internal fun <T> RubricRepository.summaryState(
    scope: CoroutineScope,
    loading: T,
    failed: T,
    loaded: (List<RubricSummary>) -> T,
): StateFlow<T> =
    observeAll()
        .map { rubrics -> loaded(rubrics.map { it.toSummary() }) }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(failed)
        }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), loading)

internal const val STOP_TIMEOUT_MILLIS = 5_000L
