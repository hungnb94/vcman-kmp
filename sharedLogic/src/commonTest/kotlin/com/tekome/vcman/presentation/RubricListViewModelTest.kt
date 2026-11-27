package com.tekome.vcman.presentation

import com.tekome.vcman.data.rubric.FakeRubricRepository
import com.tekome.vcman.data.rubric.RubricRepository
import com.tekome.vcman.data.testRubric
import com.tekome.vcman.domain.Rubric
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class RubricListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private val older = testRubric.copy(id = "r0", title = "Older", sections = emptyList(), updatedAtEpochMillis = 1L)

    private fun TestScope.subscribe(vm: RubricListViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun uiState_isLoadingUntilRepositoryEmitsThenContentNewestFirst() =
        runTest(dispatcher) {
            val vm = RubricListViewModel(FakeRubricRepository(listOf(older, testRubric)))

            assertEquals(RubricListUiState.Loading, vm.uiState.value)

            subscribe(vm)
            runCurrent()

            assertEquals(
                RubricListUiState.Content(
                    listOf(
                        RubricSummary(testRubric.id, testRubric.title, 3, testRubric.updatedAtEpochMillis),
                        RubricSummary("r0", "Older", 0, 1L),
                    ),
                ),
                vm.uiState.value,
            )
        }

    @Test
    fun uiState_emptyRepositoryIsEmptyContentNotLoading() =
        runTest(dispatcher) {
            val vm = RubricListViewModel(FakeRubricRepository())
            subscribe(vm)
            runCurrent()

            assertEquals(RubricListUiState.Content(emptyList()), vm.uiState.value)
        }

    @Test
    fun uiState_observeFailureIsLoadFailed() =
        runTest(dispatcher) {
            val vm = RubricListViewModel(FailingRubricRepository())
            subscribe(vm)
            runCurrent()

            assertEquals(RubricListUiState.LoadFailed, vm.uiState.value)
        }

    @Test
    fun uiState_cancellationFromRepositoryIsNotReportedAsLoadFailed() =
        runTest(dispatcher) {
            val vm = RubricListViewModel(CancellingRubricRepository())
            subscribe(vm)
            runCurrent()

            assertEquals(RubricListUiState.Loading, vm.uiState.value)
        }

    @Test
    fun delete_removesRubricFromRepositoryAndList() =
        runTest(dispatcher) {
            val repository = FakeRubricRepository(listOf(older, testRubric))
            val vm = RubricListViewModel(repository)
            subscribe(vm)
            runCurrent()

            vm.delete(testRubric.id)
            runCurrent()

            assertEquals(listOf("r0"), repository.current.map { it.id })
            assertEquals(RubricListUiState.Content(listOf(RubricSummary("r0", "Older", 0, 1L))), vm.uiState.value)
        }

    @Test
    fun delete_repositoryFailureDoesNotCrash() =
        runTest(dispatcher) {
            val vm = RubricListViewModel(FailingRubricRepository())

            vm.delete("r1")
            runCurrent()
        }
}

private class FailingRubricRepository : RubricRepository {
    override fun observeAll(): Flow<List<Rubric>> = flow { error("read failed") }

    override suspend fun get(id: String): Rubric? = error("read failed")

    override suspend fun save(rubric: Rubric) = error("write failed")

    override suspend fun delete(id: String) = error("write failed")
}

private class CancellingRubricRepository : RubricRepository by FakeRubricRepository() {
    override fun observeAll(): Flow<List<Rubric>> = flow { throw CancellationException("observer cancelled") }
}
