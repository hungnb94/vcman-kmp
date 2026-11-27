package com.tekome.vcman.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tekome.vcman.data.LlmRequestConfig
import com.tekome.vcman.data.ScoreAnalysisService
import com.tekome.vcman.data.SettingsRepository
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.data.validate
import com.tekome.vcman.domain.LanguageTag
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class)
class ScoreAnalysisViewModel(
    private val settingsRepository: SettingsRepository,
    private val rubricRepository: RubricRepository,
    private val service: ScoreAnalysisService,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    val rubrics: StateFlow<RubricOptions> =
        rubricRepository
            .observeAll()
            .map<_, RubricOptions> { rubrics -> RubricOptions.Loaded(rubrics.map { it.toSummary() }) }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(RubricOptions.LoadFailed)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RubricOptions.Loading)

    private var analyzeJob: Job? = null

    private var requestId: Long = 0L

    fun analyze(
        rubricId: String,
        subjectQuery: String,
        outputLanguage: LanguageTag,
    ) {
        if (analyzeJob?.isActive == true) return

        missingFieldsFailure(listOf(RequiredField(RequiredFieldId.Subject, subjectQuery)))?.let {
            _uiState.value = AnalysisUiState.Error(it)
            return
        }

        _uiState.value = AnalysisUiState.Loading

        val thisRequestId = ++requestId
        analyzeJob =
            viewModelScope.launch {
                val newState =
                    try {
                        val rubric = rubricRepository.get(rubricId)
                        val settings = settingsRepository.load()?.takeIf { it.validate().isEmpty() }
                        when {
                            rubric == null -> AnalysisUiState.Error(AnalysisFailure.RubricNotFound)

                            rubric.questionCount == 0 ->
                                AnalysisUiState.Error(AnalysisFailure.MissingFields(listOf(RequiredFieldId.RubricQuestions)))

                            settings == null -> AnalysisUiState.Error(AnalysisFailure.NotConfigured)

                            else -> {
                                val searchTool = settingsRepository.loadWebSearch().toolConfig
                                service
                                    .analyze(rubric, subjectQuery, LlmRequestConfig(settings, searchTool), outputLanguage)
                                    .fold(
                                        onSuccess = { AnalysisUiState.Success(it) },
                                        onFailure = { AnalysisUiState.Error(it.toFailure()) },
                                    )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AnalysisUiState.Error(e.toFailure())
                    }
                if (thisRequestId == requestId) {
                    _uiState.value = newState
                }
            }
    }

    /** Drops a shown error (e.g. before the user fixes it in Settings); leaves Loading/Success untouched. */
    fun clearError() {
        if (_uiState.value is AnalysisUiState.Error) {
            _uiState.value = AnalysisUiState.Idle
        }
    }

    fun reset() {
        requestId++
        analyzeJob?.cancel()
        analyzeJob = null
        _uiState.value = AnalysisUiState.Idle
    }
}

private const val STOP_TIMEOUT_MILLIS = 5_000L
