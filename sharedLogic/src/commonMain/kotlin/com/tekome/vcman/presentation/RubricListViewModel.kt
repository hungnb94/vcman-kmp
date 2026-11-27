package com.tekome.vcman.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tekome.vcman.data.rubric.RubricRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface RubricListUiState {
    /** Nothing read from storage yet; distinct from an empty [Content]. */
    data object Loading : RubricListUiState

    data class Content(
        val rubrics: List<RubricSummary>,
    ) : RubricListUiState

    data object LoadFailed : RubricListUiState
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class RubricListViewModel(
    private val rubricRepository: RubricRepository,
) : ViewModel() {
    val uiState: StateFlow<RubricListUiState> =
        rubricRepository
            .observeAll()
            .map<_, RubricListUiState> { rubrics -> RubricListUiState.Content(rubrics.map { it.toSummary() }) }
            .catch { emit(RubricListUiState.LoadFailed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RubricListUiState.Loading)

    fun delete(id: String) {
        viewModelScope.launch {
            try {
                rubricRepository.delete(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The list keeps showing the rubric, which tells the user the delete did not happen.
            }
        }
    }
}

private const val STOP_TIMEOUT_MILLIS = 5_000L
