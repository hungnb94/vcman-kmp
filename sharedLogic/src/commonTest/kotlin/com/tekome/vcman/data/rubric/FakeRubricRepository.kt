package com.tekome.vcman.data.rubric

import com.tekome.vcman.domain.Rubric
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeRubricRepository(
    initial: List<Rubric> = emptyList(),
    var failOnSave: Boolean = false,
    private val failOnObserve: Boolean = false,
) : RubricRepository {
    private val rubrics = MutableStateFlow(initial.associateBy { it.id })

    var saveCount = 0
        private set

    val current: List<Rubric>
        get() = rubrics.value.values.sortedByDescending { it.updatedAtEpochMillis }

    override fun observeAll(): Flow<List<Rubric>> =
        if (failOnObserve) {
            flow { error("read failed") }
        } else {
            rubrics.map { byId -> byId.values.sortedByDescending { it.updatedAtEpochMillis } }
        }

    override suspend fun get(id: String): Rubric? = rubrics.value[id]

    override suspend fun save(rubric: Rubric) {
        if (failOnSave) error("save failed")
        saveCount++
        rubrics.update { it + (rubric.id to rubric) }
    }

    override suspend fun delete(id: String) {
        rubrics.update { it - id }
    }
}
