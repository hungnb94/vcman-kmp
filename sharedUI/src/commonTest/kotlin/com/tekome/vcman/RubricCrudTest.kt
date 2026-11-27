package com.tekome.vcman

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.tekome.vcman.data.LlmRequestConfig
import com.tekome.vcman.data.ScoreAnalysisService
import com.tekome.vcman.domain.LanguageTag
import com.tekome.vcman.domain.ProjectScoreReport
import com.tekome.vcman.domain.Rubric
import com.tekome.vcman.presentation.RubricEditorViewModel
import com.tekome.vcman.presentation.RubricListViewModel
import com.tekome.vcman.presentation.ScoreAnalysisViewModel
import com.tekome.vcman.ui.ComposeUiTestRunner
import com.tekome.vcman.ui.RubricEditorScreenTags
import com.tekome.vcman.ui.RubricListScreenTags
import com.tekome.vcman.ui.SetupScreenTags
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.ExperimentalTime

private const val SAVED_AT = 1_000L

private object UnusedScoreAnalysisService : ScoreAnalysisService {
    override suspend fun analyze(
        rubric: Rubric,
        subjectQuery: String,
        config: LlmRequestConfig,
        outputLanguage: LanguageTag,
    ): Result<ProjectScoreReport> = error("analysis is not exercised by RubricCrudTest")
}

/** Shows the whole app, opened on the rubric list, backed by [repository]. */
@OptIn(ExperimentalTestApi::class, ExperimentalTime::class)
internal fun ComposeUiTest.openRubricList(repository: InMemoryRubricRepository) {
    val ids = SequentialIdGenerator()
    val clock = FixedClock(SAVED_AT)
    val factory =
        TestViewModelFactory(
            RubricListViewModel::class to { RubricListViewModel(repository) },
            assisted =
                mapOf(
                    RubricEditorViewModel::class to { extras ->
                        RubricEditorViewModel(extras[RubricEditorViewModel.RubricIdKey], repository, ids, clock)
                    },
                ),
        )
    val analysisViewModel = ScoreAnalysisViewModel(InMemorySettingsRepository(), repository, UnusedScoreAnalysisService)
    setContent {
        CompositionLocalProvider(LocalMetroViewModelFactory provides factory) {
            App(viewModel = analysisViewModel)
        }
    }
    onNodeWithTag(SetupScreenTags.MANAGE_RUBRICS).performClick()
    waitForIdle()
    onNodeWithTag(RubricListScreenTags.TITLE).assertExists()
}

@OptIn(ExperimentalTestApi::class)
class RubricCrudTest : ComposeUiTestRunner() {
    /** For nodes inside the scrolling editor form. */
    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performScrollTo().performClick()
        waitForIdle()
    }

    /** For app bars, the FAB, list rows and dialogs, which do not scroll. */
    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.addSection(name: String) {
        click(RubricEditorScreenTags.ADD_SECTION)
        onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_NAME).performTextInput(name)
        onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_CONFIRM).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.addQuestion(
        sectionId: String,
        text: String,
        weight: String,
    ) {
        click(RubricEditorScreenTags.addQuestion(sectionId))
        onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT).performTextInput(text)
        onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT).performTextInput(weight)
        onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM).performClick()
        waitForIdle()
    }

    @Test
    fun createRubric_withSectionsAndQuestions_savesAndShowsItInTheList() =
        runComposeUiTest {
            val repository = InMemoryRubricRepository()
            openRubricList(repository)
            onNodeWithTag(RubricListScreenTags.EMPTY).assertExists()

            tap(RubricListScreenTags.CREATE)
            onNodeWithTag(RubricEditorScreenTags.NAME).performTextInput("Team rubric")
            addSection("Team")
            // Ids come from SequentialIdGenerator: section id1, then questions id2, id3, id4.
            addQuestion("id1", "First", "1")
            addQuestion("id1", "Second", "2,5")
            addQuestion("id1", "Third", "3")

            click(RubricEditorScreenTags.editQuestion("id2"))
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT).performTextClearance()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT).performTextInput("First edited")
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM).performClick()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.questionText("id2")).assertTextContains("First edited", substring = true)

            click(RubricEditorScreenTags.deleteQuestion("id4"))
            onNodeWithTag(RubricEditorScreenTags.question("id4")).assertDoesNotExist()

            onNodeWithTag(RubricEditorScreenTags.moveQuestionUp("id2")).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.moveQuestionDown("id3")).assertIsNotEnabled()
            click(RubricEditorScreenTags.moveQuestionUp("id3"))
            onNodeWithTag(RubricEditorScreenTags.moveQuestionUp("id3")).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.moveQuestionDown("id2")).assertIsNotEnabled()

            tap(RubricEditorScreenTags.SAVE)

            onNodeWithTag(RubricListScreenTags.TITLE).assertExists()
            onNodeWithTag(RubricEditorScreenTags.NAME).assertDoesNotExist()
            // The rubric id is drawn on save, after the four ids above.
            onNodeWithTag(RubricListScreenTags.item("id5")).assertTextContains("Team rubric", substring = true)
            val saved = repository.stored.single()
            assertEquals("Team rubric", saved.title)
            assertEquals(listOf("Team"), saved.sections.map { it.name })
            assertEquals(
                listOf("Second", "First edited"),
                saved.sections
                    .single()
                    .questions
                    .map { it.text },
            )
            assertEquals(
                listOf(2.5, 1.0),
                saved.sections
                    .single()
                    .questions
                    .map { it.weight },
            )
            assertEquals(SAVED_AT, saved.updatedAtEpochMillis)
        }

    @Test
    fun moveQuestionDown_changesTheSavedOrder() =
        runComposeUiTest {
            val repository = InMemoryRubricRepository(listOf(testRubric("r", title = "Stored", questionCount = 2)))
            openRubricList(repository)

            tap(RubricListScreenTags.item("r"))
            click(RubricEditorScreenTags.moveQuestionDown("r.q0"))
            tap(RubricEditorScreenTags.SAVE)

            assertEquals(
                listOf("Question 1", "Question 0"),
                repository.stored
                    .single()
                    .sections
                    .single()
                    .questions
                    .map { it.text },
            )
        }

    @Test
    fun save_isDisabledWhileTheDraftHasErrors() =
        runComposeUiTest {
            openRubricList(InMemoryRubricRepository())
            tap(RubricListScreenTags.CREATE)

            onNodeWithTag(RubricEditorScreenTags.SAVE).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.NAME_ERROR, useUnmergedTree = true).assertDoesNotExist()

            onNodeWithTag(RubricEditorScreenTags.NAME).performTextInput("Named")
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.SAVE).assertIsEnabled()
            onNodeWithTag(RubricEditorScreenTags.NAME_ERROR, useUnmergedTree = true).assertDoesNotExist()

            onNodeWithTag(RubricEditorScreenTags.NAME).performTextClearance()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.SAVE).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.NAME_ERROR, useUnmergedTree = true).assertExists()
        }

    @Test
    fun nameError_showsOnceAnotherEditMakesTheNewDraftDirty() =
        runComposeUiTest {
            openRubricList(InMemoryRubricRepository())
            tap(RubricListScreenTags.CREATE)

            onNodeWithTag(RubricEditorScreenTags.DESCRIPTION).performTextInput("Notes")
            waitForIdle()

            onNodeWithTag(RubricEditorScreenTags.NAME_ERROR, useUnmergedTree = true).assertExists()
            onNodeWithTag(RubricEditorScreenTags.SAVE).assertIsNotEnabled()
        }

    @Test
    fun questionDialog_showsFieldErrors_andBlocksConfirm() =
        runComposeUiTest {
            openRubricList(InMemoryRubricRepository())
            tap(RubricListScreenTags.CREATE)
            addSection("Team")
            click(RubricEditorScreenTags.addQuestion("id1"))

            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT_ERROR, useUnmergedTree = true).assertExists()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT_ERROR, useUnmergedTree = true).assertExists()

            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT).performTextInput("Q")
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT).performTextInput("101")
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT_ERROR, useUnmergedTree = true).assertDoesNotExist()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT_ERROR, useUnmergedTree = true).assertExists()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM).assertIsNotEnabled()

            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT).performTextClearance()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT).performTextInput("10")
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM).assertIsEnabled()

            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG_CANCEL).performClick()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.QUESTION_DIALOG).assertDoesNotExist()
            onNodeWithTag(RubricEditorScreenTags.noQuestions("id1")).assertExists()
        }

    @Test
    fun sectionDialog_renamesAndBlocksBlankNames() =
        runComposeUiTest {
            openRubricList(InMemoryRubricRepository())
            tap(RubricListScreenTags.CREATE)
            addSection("Team")

            click(RubricEditorScreenTags.renameSection("id1"))
            onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_NAME).performTextClearance()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_CONFIRM).assertIsNotEnabled()
            onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_ERROR, useUnmergedTree = true).assertExists()
            onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_NAME).performTextInput("People")
            onNodeWithTag(RubricEditorScreenTags.SECTION_DIALOG_CONFIRM).performClick()
            waitForIdle()

            onNodeWithTag(RubricEditorScreenTags.sectionName("id1")).assertTextContains("People")
            click(RubricEditorScreenTags.deleteSection("id1"))
            onNodeWithTag(RubricEditorScreenTags.section("id1")).assertDoesNotExist()
            onNodeWithTag(RubricEditorScreenTags.NO_SECTIONS).assertExists()
        }

    @Test
    fun deleteRubric_asksFirst_andOnlyDeletesOnConfirm() =
        runComposeUiTest {
            val repository = InMemoryRubricRepository(listOf(testRubric("r", title = "Stored")))
            openRubricList(repository)

            tap(RubricListScreenTags.delete("r"))
            onNodeWithTag(RubricListScreenTags.DELETE_DIALOG).assertExists()
            onNodeWithTag(RubricListScreenTags.DELETE_CANCEL).performClick()
            waitForIdle()

            onNodeWithTag(RubricListScreenTags.DELETE_DIALOG).assertDoesNotExist()
            onNodeWithTag(RubricListScreenTags.item("r")).assertExists()
            assertEquals(listOf("r"), repository.stored.map { it.id })

            tap(RubricListScreenTags.delete("r"))
            onNodeWithTag(RubricListScreenTags.DELETE_CONFIRM).performClick()
            waitForIdle()

            onNodeWithTag(RubricListScreenTags.item("r")).assertDoesNotExist()
            onNodeWithTag(RubricListScreenTags.EMPTY).assertExists()
            assertEquals(emptyList(), repository.stored)
        }

    @Test
    fun back_withUnsavedChanges_asksBeforeDiscarding() =
        runComposeUiTest {
            val repository = InMemoryRubricRepository(listOf(testRubric("r", title = "Stored")))
            openRubricList(repository)
            tap(RubricListScreenTags.item("r"))
            onNodeWithTag(RubricEditorScreenTags.NAME).performTextInput(" edited")
            waitForIdle()

            tap(RubricEditorScreenTags.BACK)
            onNodeWithTag(RubricEditorScreenTags.DISCARD_DIALOG).assertExists()
            onNodeWithTag(RubricEditorScreenTags.DISCARD_CANCEL).performClick()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.DISCARD_DIALOG).assertDoesNotExist()
            onNodeWithTag(RubricEditorScreenTags.NAME).assertExists()

            tap(RubricEditorScreenTags.BACK)
            onNodeWithTag(RubricEditorScreenTags.DISCARD_CONFIRM).performClick()
            waitForIdle()

            onNodeWithTag(RubricListScreenTags.TITLE).assertExists()
            onNodeWithTag(RubricEditorScreenTags.NAME).assertDoesNotExist()
            assertEquals("Stored", repository.stored.single().title)
        }

    @Test
    fun back_withoutChanges_leavesAtOnce() =
        runComposeUiTest {
            openRubricList(InMemoryRubricRepository(listOf(testRubric("r", title = "Stored"))))
            tap(RubricListScreenTags.item("r"))
            onNodeWithTag(RubricEditorScreenTags.NAME).assertExists()

            tap(RubricEditorScreenTags.BACK)

            onNodeWithTag(RubricEditorScreenTags.DISCARD_DIALOG).assertDoesNotExist()
            onNodeWithTag(RubricListScreenTags.TITLE).assertExists()
        }

    @Test
    fun listBack_returnsToSetup_whichShowsTheNewRubric() =
        runComposeUiTest {
            val repository = InMemoryRubricRepository()
            openRubricList(repository)
            tap(RubricListScreenTags.CREATE)
            onNodeWithTag(RubricEditorScreenTags.NAME).performTextInput("Fresh")
            tap(RubricEditorScreenTags.SAVE)

            tap(RubricListScreenTags.BACK)

            onNodeWithTag(SetupScreenTags.RUBRIC_PICKER).assertExists()
            onNodeWithTag(SetupScreenTags.NO_RUBRICS).assertDoesNotExist()
            assertNotNull(repository.stored.singleOrNull { it.title == "Fresh" })
        }
}
