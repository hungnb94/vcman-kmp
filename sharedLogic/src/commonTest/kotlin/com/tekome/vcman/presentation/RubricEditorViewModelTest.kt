package com.tekome.vcman.presentation

import com.tekome.vcman.data.rubric.FakeRubricRepository
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.data.testRubric
import com.tekome.vcman.domain.IdGenerator
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.domain.RubricQuestion
import com.tekome.vcman.domain.RubricSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

private const val NOW = 1_700_000_000_000L

private class SequentialIdGenerator : IdGenerator {
    private var next = 0

    override fun newId(): String = "id-${++next}"
}

@OptIn(ExperimentalTime::class)
private object FixedClock : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(NOW)
}

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
class RubricEditorViewModelTest {
    private fun viewModel(
        rubricId: String? = null,
        repository: RubricRepository = FakeRubricRepository(listOf(testRubric)),
    ) = RubricEditorViewModel(rubricId, repository, SequentialIdGenerator(), FixedClock)

    private val RubricEditorViewModel.editing: RubricEditorUiState.Editing
        get() = assertIs<RubricEditorUiState.Editing>(uiState.value)

    /** A new rubric with one section `id-1` holding one question `id-2`. */
    private fun validNewRubric(): RubricEditorViewModel =
        viewModel().apply {
            setTitle("Seed")
            addSection("Team")
            addQuestion("id-1", "Founder experience", "2", "")
        }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun newRubric_startsEmptyNotDirtyAndCannotSave() {
        val state = viewModel().editing

        assertEquals(RubricDraft.Empty, state.draft)
        assertTrue(state.isNew)
        assertFalse(state.isDirty)
        assertEquals(listOf(RubricFieldError.BlankTitle), state.errors)
        assertFalse(state.canSave)
    }

    @Test
    fun blankTitle_isTypedErrorAndBlocksSave() {
        val vm = validNewRubric()
        vm.setTitle("   ")

        assertEquals(listOf(RubricFieldError.BlankTitle), vm.editing.errors)
        assertFalse(vm.editing.canSave)
    }

    @Test
    fun blankSectionName_isTypedErrorAndBlocksSave() {
        val vm = validNewRubric()
        vm.renameSection("id-1", " ")

        assertEquals(listOf(RubricFieldError.BlankSectionName("id-1")), vm.editing.errors)
        assertFalse(vm.editing.canSave)
    }

    @Test
    fun blankQuestionText_isTypedErrorAndBlocksSave() {
        val vm = validNewRubric()
        vm.editQuestion("id-2", "", "2", "")

        assertEquals(listOf(RubricFieldError.BlankQuestionText("id-2")), vm.editing.errors)
        assertFalse(vm.editing.canSave)
    }

    @Test
    fun weightNotANumber_isTypedErrorAndBlocksSave() {
        for (weight in listOf("", "abc", "1.2.3", "NaN")) {
            val vm = validNewRubric()
            vm.editQuestion("id-2", "Founder experience", weight, "")

            assertEquals(listOf(RubricFieldError.WeightNotANumber("id-2")), vm.editing.errors, "weight '$weight'")
            assertFalse(vm.editing.canSave)
        }
    }

    @Test
    fun weightOutOfRange_isTypedErrorAndBlocksSave() {
        for (weight in listOf("0", "-1", "100.01", "Infinity")) {
            val vm = validNewRubric()
            vm.editQuestion("id-2", "Founder experience", weight, "")

            assertEquals(listOf(RubricFieldError.WeightOutOfRange("id-2")), vm.editing.errors, "weight '$weight'")
            assertFalse(vm.editing.canSave)
        }
    }

    @Test
    fun weightBoundsAndCommaDecimal_areValid() {
        for (weight in listOf("100", "0.01", "1,5", " 3 ")) {
            val vm = validNewRubric()
            vm.editQuestion("id-2", "Founder experience", weight, "")

            assertEquals(emptyList(), vm.editing.errors, "weight '$weight'")
            assertTrue(vm.editing.canSave)
        }
    }

    @Test
    fun save_validNewRubricWritesTrimmedRubricInOrderAndEmitsSaved() =
        runTest {
            val repository = FakeRubricRepository()
            val vm = viewModel(repository = repository)
            vm.setTitle(" Seed ")
            vm.setDescription("Early")
            vm.addSection("Team")
            vm.addSection("Market")
            vm.addQuestion("id-1", "Founder", "2", "Exits")
            vm.addQuestion("id-1", "Size", "1,5", "")
            vm.addQuestion("id-2", "TAM", "1", "")

            vm.save()

            val expected =
                Rubric(
                    id = "id-6",
                    title = "Seed",
                    description = "Early",
                    sections =
                        listOf(
                            RubricSection(
                                "id-1",
                                "Team",
                                listOf(RubricQuestion("id-3", "Founder", 2.0, "Exits"), RubricQuestion("id-4", "Size", 1.5, "")),
                            ),
                            RubricSection("id-2", "Market", listOf(RubricQuestion("id-5", "TAM", 1.0, ""))),
                        ),
                    updatedAtEpochMillis = NOW,
                )
            assertEquals(listOf(expected), repository.current)
            val state = vm.editing
            assertEquals(SaveStatus.Saved, state.saveStatus)
            assertFalse(state.isNew)
            assertFalse(state.isDirty)
            assertFalse(state.canSave)
        }

    @Test
    fun save_secondSaveKeepsTheSameRubricId() =
        runTest {
            val repository = FakeRubricRepository()
            val vm = viewModel(repository = repository)
            vm.setTitle("Seed")
            vm.save()
            vm.setTitle("Seed v2")

            assertEquals(SaveStatus.Idle, vm.editing.saveStatus)
            vm.save()

            assertEquals(listOf("id-1"), repository.current.map { it.id })
            assertEquals("Seed v2", repository.current.single().title)
            assertEquals(2, repository.saveCount)
        }

    @Test
    fun save_invalidDraftDoesNotWrite() =
        runTest {
            val repository = FakeRubricRepository()
            val vm = viewModel(repository = repository)
            vm.addSection("Team")

            vm.save()

            assertEquals(0, repository.saveCount)
        }

    @Test
    fun save_repositoryFailureReportsFailedAndStaysDirty() =
        runTest {
            val repository = FakeRubricRepository(failOnSave = true)
            val vm = viewModel(repository = repository)
            vm.setTitle("Seed")

            vm.save()

            assertEquals(SaveStatus.Failed, vm.editing.saveStatus)
            assertTrue(vm.editing.isNew)
            assertTrue(vm.editing.canSave)
        }

    @Test
    fun save_ignoredWhileSaving() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val repository = GatedRubricRepository(gate)
            val vm = viewModel(repository = repository)
            vm.setTitle("Seed")

            vm.save()
            assertEquals(SaveStatus.Saving, vm.editing.saveStatus)
            assertFalse(vm.editing.canSave)
            vm.save()
            gate.complete(Unit)

            assertEquals(1, repository.saves)
            assertEquals(SaveStatus.Saved, vm.editing.saveStatus)
        }

    @Test
    fun loadExisting_showsDraftOfStoredRubric() {
        val state = viewModel(testRubric.id).editing

        assertEquals(RubricDraft.from(testRubric), state.draft)
        assertEquals(
            "2",
            state.draft.sections[0]
                .questions[0]
                .weightText,
        )
        assertEquals(
            "1.5",
            state.draft.sections[1]
                .questions[0]
                .weightText,
        )
        assertFalse(state.isNew)
        assertFalse(state.isDirty)
        assertFalse(state.canSave)
    }

    @Test
    fun loadExisting_editThenRevertTogglesDirty() {
        val vm = viewModel(testRubric.id)

        vm.setTitle("Changed")
        assertTrue(vm.editing.isDirty)
        assertTrue(vm.editing.canSave)

        vm.setTitle(testRubric.title)
        assertFalse(vm.editing.isDirty)
        assertFalse(vm.editing.canSave)
    }

    @Test
    fun loadExisting_saveOverwritesSameId() =
        runTest {
            val repository = FakeRubricRepository(listOf(testRubric))
            val vm = viewModel(testRubric.id, repository)
            vm.deleteQuestion("q2")

            vm.save()

            val saved = repository.current.single()
            assertEquals(testRubric.id, saved.id)
            assertEquals(listOf("q1"), saved.sections[0].questions.map { it.id })
            assertEquals(NOW, saved.updatedAtEpochMillis)
        }

    @Test
    fun loadMissingId_isNotFoundAndIgnoresEdits() {
        val vm = viewModel("missing")

        assertEquals(RubricEditorUiState.NotFound, vm.uiState.value)
        vm.setTitle("x")
        vm.save()
        assertEquals(RubricEditorUiState.NotFound, vm.uiState.value)
    }

    @Test
    fun loadFailure_isLoadFailed() {
        val vm = viewModel("r1", GatedRubricRepository(CompletableDeferred(), failOnGet = true))

        assertEquals(RubricEditorUiState.LoadFailed, vm.uiState.value)
    }

    @Test
    fun loadPending_isLoading() {
        val vm = viewModel("r1", GatedRubricRepository(CompletableDeferred()))

        assertEquals(RubricEditorUiState.Loading, vm.uiState.value)
    }

    @Test
    fun moveSection_swapsNeighboursAndIsNoOpAtEdges() {
        val vm = viewModel(testRubric.id)

        vm.moveSection("s1", MoveDirection.Up)
        vm.moveSection("s2", MoveDirection.Down)
        assertEquals(
            listOf("s1", "s2"),
            vm.editing.draft.sections
                .map { it.id },
        )
        assertFalse(vm.editing.isDirty)

        vm.moveSection("s1", MoveDirection.Down)
        assertEquals(
            listOf("s2", "s1"),
            vm.editing.draft.sections
                .map { it.id },
        )

        vm.moveSection("s1", MoveDirection.Up)
        assertEquals(
            listOf("s1", "s2"),
            vm.editing.draft.sections
                .map { it.id },
        )
    }

    @Test
    fun moveQuestion_swapsNeighboursAndIsNoOpAtEdges() {
        val vm = viewModel(testRubric.id)
        val team = {
            vm.editing.draft.sections[0]
                .questions
                .map { it.id }
        }

        vm.moveQuestion("s1", "q1", MoveDirection.Up)
        vm.moveQuestion("s1", "q2", MoveDirection.Down)
        vm.moveQuestion("s2", "q3", MoveDirection.Up)
        vm.moveQuestion("s2", "q3", MoveDirection.Down)
        assertEquals(listOf("q1", "q2"), team())
        assertFalse(vm.editing.isDirty)

        vm.moveQuestion("s1", "q2", MoveDirection.Up)
        assertEquals(listOf("q2", "q1"), team())

        vm.moveQuestion("s1", "q2", MoveDirection.Down)
        assertEquals(listOf("q1", "q2"), team())
    }

    @Test
    fun deleteSection_removesItAndItsQuestions() {
        val vm = viewModel(testRubric.id)

        vm.deleteSection("s1")

        assertEquals(
            listOf("s2"),
            vm.editing.draft.sections
                .map { it.id },
        )
        assertTrue(vm.editing.isDirty)
    }

    @Test
    fun deleteQuestion_removesOnlyThatQuestion() {
        val vm = viewModel(testRubric.id)

        vm.deleteQuestion("q1")

        assertEquals(
            listOf(listOf("q2"), listOf("q3")),
            vm.editing.draft.sections
                .map { s -> s.questions.map { it.id } },
        )
    }

    @Test
    fun editQuestion_replacesTextWeightAndGuidance() {
        val vm = viewModel(testRubric.id)

        vm.editQuestion("q3", "Market growth", "4", "CAGR")

        assertEquals(
            QuestionDraft("q3", "Market growth", "4", "CAGR"),
            vm.editing.draft.sections[1]
                .questions
                .single(),
        )
        assertTrue(vm.editing.canSave)
    }

    @Test
    fun errors_listedInDraftOrder() {
        val vm = viewModel()
        vm.addSection("")
        vm.addQuestion("id-1", "", "x", "")

        assertEquals(
            listOf(
                RubricFieldError.BlankTitle,
                RubricFieldError.BlankSectionName("id-1"),
                RubricFieldError.BlankQuestionText("id-2"),
                RubricFieldError.WeightNotANumber("id-2"),
            ),
            vm.editing.errors,
        )
    }
}

private class GatedRubricRepository(
    private val gate: CompletableDeferred<Unit>,
    private val failOnGet: Boolean = false,
) : RubricRepository {
    var saves = 0
        private set

    override fun observeAll(): Flow<List<Rubric>> = error("not used")

    override suspend fun get(id: String): Rubric? {
        if (failOnGet) error("read failed")
        gate.await()
        return testRubric
    }

    override suspend fun save(rubric: Rubric) {
        saves++
        gate.await()
    }

    override suspend fun delete(id: String) = error("not used")
}
