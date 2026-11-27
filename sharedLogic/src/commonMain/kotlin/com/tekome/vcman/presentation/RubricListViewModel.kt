package com.tekome.vcman.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tekome.vcman.data.rubric.RubricRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow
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
        rubricRepository.summaryState(
            scope = viewModelScope,
            loading = RubricListUiState.Loading,
            failed = RubricListUiState.LoadFailed,
            loaded = RubricListUiState::Content,
        )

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
