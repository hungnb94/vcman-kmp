package com.tekome.vcman.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.domain.IdGenerator
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

sealed interface RubricEditorUiState {
    data object Loading : RubricEditorUiState

    data object NotFound : RubricEditorUiState

    data object LoadFailed : RubricEditorUiState

    data class Editing(
        val draft: RubricDraft,
        val isNew: Boolean,
        val isDirty: Boolean,
        val saveStatus: SaveStatus,
    ) : RubricEditorUiState {
        val errors: List<RubricFieldError> = draft.errors

        val canSave: Boolean
            get() = errors.isEmpty() && (isDirty || isNew) && saveStatus != SaveStatus.Saving
    }
}

/**
 * Edits the rubric [rubricId], or a new one when it is null. Create it with
 * `assistedMetroViewModel(extras = ...)` and put the id under [RubricIdKey].
 */
@OptIn(ExperimentalTime::class)
@AssistedInject
class RubricEditorViewModel(
    @Assisted private val rubricId: String?,
    private val rubricRepository: RubricRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : ViewModel(),
    RubricEditorActions {
    private val _uiState = MutableStateFlow<RubricEditorUiState>(RubricEditorUiState.Loading)
    val uiState: StateFlow<RubricEditorUiState> = _uiState.asStateFlow()

    private var savedRubricId: String? = rubricId

    private var original: RubricDraft = RubricDraft.Empty

    init {
        if (rubricId == null) {
            _uiState.value = editing(RubricDraft.Empty, SaveStatus.Idle)
        } else {
            viewModelScope.launch { load(rubricId) }
        }
    }

    override fun setTitle(title: String) = edit { it.withTitle(title) }

    override fun setDescription(description: String) = edit { it.withDescription(description) }

    override fun addSection(name: String) = edit { it.addSection(idGenerator.newId(), name) }

    override fun renameSection(
        sectionId: String,
        name: String,
    ) = edit { it.renameSection(sectionId, name) }

    override fun deleteSection(sectionId: String) = edit { it.deleteSection(sectionId) }

    override fun moveSection(
        sectionId: String,
        direction: MoveDirection,
    ) = edit { it.moveSection(sectionId, direction) }

    override fun addQuestion(
        sectionId: String,
        text: String,
        weightText: String,
        guidance: String,
    ) = edit { it.addQuestion(sectionId, QuestionDraft(idGenerator.newId(), text, weightText, guidance)) }

    override fun editQuestion(
        questionId: String,
        text: String,
        weightText: String,
        guidance: String,
    ) = edit { it.editQuestion(QuestionDraft(questionId, text, weightText, guidance)) }

    override fun deleteQuestion(questionId: String) = edit { it.deleteQuestion(questionId) }

    override fun moveQuestion(
        sectionId: String,
        questionId: String,
        direction: MoveDirection,
    ) = edit { it.moveQuestion(sectionId, questionId, direction) }

    override fun save() {
        val state = _uiState.value as? RubricEditorUiState.Editing ?: return
        if (!state.canSave) return
        val id = savedRubricId ?: idGenerator.newId()
        val rubric = state.draft.toRubric(id, clock.now().toEpochMilliseconds()) ?: return
        val savedDraft = RubricDraft.from(rubric)
        _uiState.value = state.copy(saveStatus = SaveStatus.Saving)
        viewModelScope.launch {
            val succeeded =
                try {
                    rubricRepository.save(rubric)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
            if (succeeded) {
                savedRubricId = id
                original = savedDraft
            }
            _uiState.update { current ->
                if (current !is RubricEditorUiState.Editing) return@update current
                // Text is trimmed on save, so a draft still equal to the pre-save one is what was stored.
                val draft = if (succeeded && current.draft == state.draft) savedDraft else current.draft
                val status =
                    when {
                        !succeeded -> SaveStatus.Failed
                        draft == savedDraft -> SaveStatus.Saved
                        else -> SaveStatus.Idle
                    }
                editing(draft, status)
            }
        }
    }

    private suspend fun load(id: String) {
        val rubric =
            try {
                rubricRepository.get(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = RubricEditorUiState.LoadFailed
                return
            }
        if (rubric == null) {
            _uiState.value = RubricEditorUiState.NotFound
            return
        }
        original = RubricDraft.from(rubric)
        _uiState.value = editing(original, SaveStatus.Idle)
    }

    private fun edit(change: (RubricDraft) -> RubricDraft) {
        _uiState.update { state ->
            if (state !is RubricEditorUiState.Editing) return@update state
            val draft = change(state.draft)
            if (draft == state.draft) {
                state
            } else {
                editing(draft, if (state.saveStatus == SaveStatus.Saving) SaveStatus.Saving else SaveStatus.Idle)
            }
        }
    }

    private fun editing(
        draft: RubricDraft,
        saveStatus: SaveStatus,
    ) = RubricEditorUiState.Editing(
        draft = draft,
        isNew = savedRubricId == null,
        isDirty = draft != original,
        saveStatus = saveStatus,
    )

    @AssistedFactory
    @ViewModelAssistedFactoryKey(RubricEditorViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): RubricEditorViewModel = create(extras[RubricIdKey])

        fun create(
            @Assisted rubricId: String?,
        ): RubricEditorViewModel
    }

    companion object {
        /** Absent or null = a new rubric. */
        val RubricIdKey: CreationExtras.Key<String> = CreationExtras.Key()
    }
}
