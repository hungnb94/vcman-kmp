package com.tekome.vcman.presentation

import com.tekome.vcman.data.AnalysisError
import com.tekome.vcman.data.AnalysisException
import com.tekome.vcman.data.FakeSettingsRepository
import com.tekome.vcman.data.WebSearchToolConfig
import com.tekome.vcman.data.WebSearchSettings
import com.tekome.vcman.data.ApiKey
import com.tekome.vcman.data.LlmProviderType
import com.tekome.vcman.data.LlmRequestConfig
import com.tekome.vcman.data.ScoreAnalysisService
import com.tekome.vcman.data.rubric.FakeRubricRepository
import com.tekome.vcman.data.testRubric
import com.tekome.vcman.data.validSettings
import com.tekome.vcman.domain.LanguageTag
import com.tekome.vcman.domain.ProjectScoreReport
import com.tekome.vcman.domain.Rubric
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
import kotlin.test.assertNull
import kotlin.test.assertSame

private val VI = LanguageTag.parse("vi")

@OptIn(ExperimentalCoroutinesApi::class)
class ScoreAnalysisViewModelTest {
    /** Records every call and defers to [pending] so a test can hold the job in `Loading`. */
    private class FakeScoreAnalysisService(
        private val pending: CompletableDeferred<Result<ProjectScoreReport>> = CompletableDeferred(),
    ) : ScoreAnalysisService {
        var calls = 0
            private set
        var lastRubric: Rubric? = null
            private set
        var lastSubjectQuery: String? = null
            private set
        var lastConfig: LlmRequestConfig? = null
            private set
        var lastOutputLanguage: LanguageTag? = null
            private set

        override suspend fun analyze(
            rubric: Rubric,
            subjectQuery: String,
            config: LlmRequestConfig,
            outputLanguage: LanguageTag,
        ): Result<ProjectScoreReport> {
            calls++
            lastRubric = rubric
            lastSubjectQuery = subjectQuery
            lastConfig = config
            lastOutputLanguage = outputLanguage
            return pending.await()
        }

        fun complete(result: Result<ProjectScoreReport>) = pending.complete(result)
    }

    private fun sampleReport(): ProjectScoreReport =
        ProjectScoreReport(
            subjectName = "Acme Inc",
            rubricTitle = "Series A rubric",
            overallSummary = "Strong fit",
            sections = emptyList(),
            generatedAtEpochMillis = 1L,
        )

    private fun viewModel(
        settings: FakeSettingsRepository = FakeSettingsRepository(validSettings()),
        service: ScoreAnalysisService = FakeScoreAnalysisService(),
        rubrics: FakeRubricRepository = FakeRubricRepository(listOf(testRubric)),
    ) = ScoreAnalysisViewModel(settings, rubrics, service)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun uiState_initialValueIsIdle() {
        val vm = viewModel(FakeSettingsRepository(validSettings()), FakeScoreAnalysisService())

        assertEquals(AnalysisUiState.Idle, vm.uiState.value)
    }

    @Test
    fun analyze_blankSubjectEmitsErrorWithoutCallingService() =
        runTest {
            val blankVariants = listOf("", "   ", "\t")
            for (blank in blankVariants) {
                val service = FakeScoreAnalysisService()
                val vm = viewModel(service = service)

                vm.analyze(testRubric.id, blank, VI)

                val state = assertIs<AnalysisUiState.Error>(vm.uiState.value)
                assertEquals(0, service.calls)
                assertEquals(AnalysisFailure.MissingFields(listOf(RequiredFieldId.Subject)), state.failure)
                assertFalse("sk-valid-key" in state.toString())
            }
        }

    @Test
    fun analyze_unknownRubricEmitsRubricNotFoundWithoutCallingService() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(service = service)

            vm.analyze("deleted-rubric", "Acme", VI)

            assertEquals(AnalysisUiState.Error(AnalysisFailure.RubricNotFound), vm.uiState.value)
            assertEquals(0, service.calls)
        }

    @Test
    fun analyze_rubricWithoutQuestionsDoesNotRun() =
        runTest {
            val service = FakeScoreAnalysisService()
            val empty = testRubric.copy(id = "empty", sections = testRubric.sections.map { it.copy(questions = emptyList()) })
            val vm = viewModel(service = service, rubrics = FakeRubricRepository(listOf(empty)))

            vm.analyze("empty", "Acme", VI)

            assertEquals(
                AnalysisUiState.Error(AnalysisFailure.MissingFields(listOf(RequiredFieldId.RubricQuestions))),
                vm.uiState.value,
            )
            assertEquals(0, service.calls)
        }

    @Test
    fun analyze_rubricEditedAfterSelectionIsReadAtAnalyzeTime() =
        runTest {
            val service = FakeScoreAnalysisService()
            val rubrics = FakeRubricRepository(listOf(testRubric))
            val vm = viewModel(service = service, rubrics = rubrics)
            val edited = testRubric.copy(title = "Edited")
            rubrics.save(edited)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(edited, service.lastRubric)
        }

    @Test
    fun rubrics_isLoadingBeforeTheRepositoryAnswers() =
        runTest {
            val vm = viewModel()

            assertEquals(RubricOptions.Loading, vm.rubrics.value)
        }

    @Test
    fun rubrics_observeFailureIsLoadFailed() =
        runTest {
            val vm = viewModel(rubrics = FakeRubricRepository(failOnObserve = true))
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.rubrics.collect {} }

            assertEquals(RubricOptions.LoadFailed, vm.rubrics.value)
        }

    @Test
    fun rubrics_exposesSummariesNewestFirst() =
        runTest {
            val older = testRubric.copy(id = "older", title = "Older", updatedAtEpochMillis = 1L)
            val empty = testRubric.copy(id = "empty", title = "Empty", sections = emptyList(), updatedAtEpochMillis = 20L)
            val vm = viewModel(rubrics = FakeRubricRepository(listOf(older, testRubric, empty)))
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.rubrics.collect {} }

            assertEquals(
                RubricOptions.Loaded(
                    listOf(
                        RubricSummary("empty", "Empty", questionCount = 0, updatedAtEpochMillis = 20L),
                        RubricSummary(testRubric.id, testRubric.title, questionCount = 3, updatedAtEpochMillis = 10L),
                        RubricSummary("older", "Older", questionCount = 3, updatedAtEpochMillis = 1L),
                    ),
                ),
                vm.rubrics.value,
            )
        }

    @Test
    fun rubrics_followsRepositoryChanges() =
        runTest {
            val rubrics = FakeRubricRepository(listOf(testRubric))
            val vm = viewModel(rubrics = rubrics)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.rubrics.collect {} }

            rubrics.delete(testRubric.id)

            assertEquals(RubricOptions.Loaded(emptyList()), vm.rubrics.value)
        }

    @Test
    fun analyze_validInputEmitsLoadingSynchronously() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(AnalysisUiState.Loading, vm.uiState.value)
            assertEquals(1, service.calls)
        }

    @Test
    fun analyze_usesSavedSettingsForEveryProviderWithoutSearchTool() =
        runTest {
            for (providerType in LlmProviderType.entries) {
                val service = FakeScoreAnalysisService()
                val saved = validSettings(providerType, key = "sk-${providerType.id}")
                val vm = viewModel(FakeSettingsRepository(saved), service)

                vm.analyze(testRubric.id, "Acme", VI)

                assertEquals(testRubric, service.lastRubric)
                assertEquals("Acme", service.lastSubjectQuery)
                assertEquals(VI, service.lastOutputLanguage)
                val config = service.lastConfig
                assertEquals(saved, config?.settings)
                assertNull(config?.searchTool)
            }
        }

    @Test
    fun analyze_savedFirecrawlKeyIsPassedAsSearchTool() =
        runTest {
            val service = FakeScoreAnalysisService()
            val repository = FakeSettingsRepository(validSettings(), webSearch = WebSearchSettings(ApiKey("fc-saved")))
            val vm = viewModel(repository, service)

            vm.analyze(testRubric.id, "Acme", VI)

            val searchTool = assertIs<WebSearchToolConfig.Firecrawl>(service.lastConfig?.searchTool)
            assertEquals(ApiKey("fc-saved"), searchTool.apiKey)
        }

    @Test
    fun analyze_firecrawlKeySavedAfterTheViewModelWasCreatedIsUsed() =
        runTest {
            val service = FakeScoreAnalysisService()
            val repository = FakeSettingsRepository(validSettings())
            val vm = viewModel(repository, service)
            repository.webSearch = WebSearchSettings(ApiKey("fc-later"))

            vm.analyze(testRubric.id, "Acme", VI)

            assertIs<WebSearchToolConfig.Firecrawl>(service.lastConfig?.searchTool)
        }

    @Test
    fun analyze_noSavedSettingsEmitsNotConfiguredWithoutCallingService() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(settings = null), service)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(AnalysisUiState.Error(AnalysisFailure.NotConfigured), vm.uiState.value)
            assertEquals(0, service.calls)
        }

    @Test
    fun analyze_invalidSavedSettingsEmitNotConfiguredWithoutCallingService() =
        runTest {
            val service = FakeScoreAnalysisService()
            val blankKey = validSettings(key = "  ")
            val vm = viewModel(FakeSettingsRepository(blankKey), service)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(AnalysisUiState.Error(AnalysisFailure.NotConfigured), vm.uiState.value)
            assertEquals(0, service.calls)
        }

    @Test
    fun analyze_repositoryFailureEmitsUnexpected() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings(), failOnLoad = true), service)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(AnalysisUiState.Error(AnalysisFailure.Unexpected), vm.uiState.value)
            assertEquals(0, service.calls)
        }

    @Test
    fun analyze_successResultEmitsSuccessWithSameReport() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)
            val report = sampleReport()

            vm.analyze(testRubric.id, "Acme", VI)
            service.complete(Result.success(report))

            val state = assertIs<AnalysisUiState.Success>(vm.uiState.value)
            assertSame(report, state.report)
        }

    @Test
    fun analyze_analysisExceptionFailureEmitsMappedError() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)

            vm.analyze(testRubric.id, "Acme", VI)
            service.complete(Result.failure(AnalysisException(AnalysisError.Network)))

            val state = assertIs<AnalysisUiState.Error>(vm.uiState.value)
            assertEquals(AnalysisFailure.Network, state.failure)
        }

    @Test
    fun analyze_unknownFailureEmitsFallbackError() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)

            vm.analyze(testRubric.id, "Acme", VI)
            service.complete(Result.failure(IllegalStateException("apiKey=sk-123 boom")))

            val state = assertIs<AnalysisUiState.Error>(vm.uiState.value)
            assertEquals(AnalysisFailure.Unexpected, state.failure)
            assertFalse("sk-123" in state.toString())
        }

    @Test
    fun analyze_whileLoadingIsNoOp() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)

            vm.analyze(testRubric.id, "Acme", VI)
            vm.analyze(testRubric.id, "Other", VI)

            assertEquals(AnalysisUiState.Loading, vm.uiState.value)
            assertEquals(1, service.calls)
        }

    @Test
    fun reset_duringLoadingCancelsJobSoLateResultCannotOverwriteIdle() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)

            vm.analyze(testRubric.id, "Acme", VI)
            vm.reset()
            service.complete(Result.success(sampleReport()))

            assertEquals(AnalysisUiState.Idle, vm.uiState.value)
        }

    @Test
    fun reset_fromSuccessReturnsIdle() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)
            vm.analyze(testRubric.id, "Acme", VI)
            service.complete(Result.success(sampleReport()))
            assertIs<AnalysisUiState.Success>(vm.uiState.value)

            vm.reset()

            assertEquals(AnalysisUiState.Idle, vm.uiState.value)
        }

    @Test
    fun reset_fromErrorReturnsIdle() =
        runTest {
            val vm = viewModel(FakeSettingsRepository(validSettings()), FakeScoreAnalysisService())
            vm.analyze(testRubric.id, "", VI)
            assertIs<AnalysisUiState.Error>(vm.uiState.value)

            vm.reset()

            assertEquals(AnalysisUiState.Idle, vm.uiState.value)
        }

    @Test
    fun clearError_fromErrorReturnsIdle() =
        runTest {
            val vm = viewModel(FakeSettingsRepository(settings = null), FakeScoreAnalysisService())
            vm.analyze(testRubric.id, "Acme", VI)
            assertEquals(AnalysisUiState.Error(AnalysisFailure.NotConfigured), vm.uiState.value)

            vm.clearError()

            assertEquals(AnalysisUiState.Idle, vm.uiState.value)
        }

    @Test
    fun clearError_whileLoadingKeepsRequestRunning() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)
            vm.analyze(testRubric.id, "Acme", VI)

            vm.clearError()
            assertEquals(AnalysisUiState.Loading, vm.uiState.value)
            service.complete(Result.success(sampleReport()))

            assertIs<AnalysisUiState.Success>(vm.uiState.value)
        }

    @Test
    fun analyze_afterResetStartsNewRequest() =
        runTest {
            val firstService = FakeScoreAnalysisService()
            val secondService = FakeScoreAnalysisService()
            var current: ScoreAnalysisService = firstService
            val delegatingService =
                object : ScoreAnalysisService {
                    override suspend fun analyze(
                        rubric: Rubric,
                        subjectQuery: String,
                        config: LlmRequestConfig,
                        outputLanguage: LanguageTag,
                    ) = current.analyze(rubric, subjectQuery, config, outputLanguage)
                }
            val vm = viewModel(FakeSettingsRepository(validSettings()), delegatingService)

            vm.analyze(testRubric.id, "Acme", VI)
            vm.reset()
            current = secondService
            secondService.complete(Result.success(sampleReport()))
            vm.analyze(testRubric.id, "Beta", VI)

            assertIs<AnalysisUiState.Success>(vm.uiState.value)
            assertEquals(1, firstService.calls)
            assertEquals(1, secondService.calls)
        }

    @Test
    fun analyze_afterErrorStartsNewRequest() =
        runTest {
            val service = FakeScoreAnalysisService()
            val vm = viewModel(FakeSettingsRepository(validSettings()), service)
            vm.analyze(testRubric.id, "", VI)
            assertIs<AnalysisUiState.Error>(vm.uiState.value)

            vm.analyze(testRubric.id, "Acme", VI)

            assertEquals(AnalysisUiState.Loading, vm.uiState.value)
            assertEquals(1, service.calls)
        }
}
