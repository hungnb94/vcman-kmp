package com.tekome.vcman.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import com.tekome.vcman.presentation.RubricOptions
import com.tekome.vcman.summary
import com.tekome.vcman.testRubric
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val older = testRubric("older", title = "Older", updatedAtEpochMillis = 1L).summary()
private val newest = testRubric("newest", title = "Newest", updatedAtEpochMillis = 30L).summary()
private val middle = testRubric("middle", title = "Middle", updatedAtEpochMillis = 20L).summary()
private val empty = testRubric("empty", title = "Empty", updatedAtEpochMillis = 40L, questionCount = 0).summary()
private val rubrics = listOf(older, newest, middle)

@Composable
private fun StatefulSetupScreen(
    loading: Boolean,
    error: String?,
    onAnalyze: (rubricId: String, subject: String) -> Unit,
    rubricList: RubricOptions = RubricOptions.Loaded(rubrics),
    onOpenSettings: () -> Unit = {},
    onManageRubrics: () -> Unit = {},
    initialInput: SetupInput = SetupInput(),
    onInputChange: (SetupInput) -> Unit = {},
) {
    var input by remember { mutableStateOf(initialInput) }
    SetupScreen(
        input = input,
        onInputChange = {
            input = it
            onInputChange(it)
        },
        rubrics = rubricList,
        loading = loading,
        error = error,
        onAnalyze = onAnalyze,
        onOpenSettings = onOpenSettings,
        onManageRubrics = onManageRubrics,
    )
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertPickerShows(title: String) {
    onNodeWithTag(SetupScreenTags.RUBRIC_PICKER)
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(title)))
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pickRubric(id: String) {
    onNodeWithTag(SetupScreenTags.RUBRIC_PICKER).performClick()
    waitForIdle()
    onNodeWithTag(SetupScreenTags.rubricOption(id)).performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
class SetupScreenTest : ComposeUiTestRunner() {
    @Test
    fun analyze_forwardsSelectedRubricAndSubjectExactlyOnce() =
        runComposeUiTest {
            val calls = mutableListOf<Pair<String, String>>()
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { id, subject -> calls += id to subject })
            }

            onNodeWithTag(SetupScreenTags.SUBJECT).performTextInput(" Bitcoin ")
            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()
            waitForIdle()

            assertEquals(listOf(newest.id to " Bitcoin "), calls)
        }

    @Test
    fun analyze_withEmptySubject_stillForwards() =
        runComposeUiTest {
            val calls = mutableListOf<Pair<String, String>>()
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { id, subject -> calls += id to subject })
            }

            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()
            waitForIdle()

            assertEquals(listOf(newest.id to ""), calls)
        }

    @Test
    fun defaultSelection_isMostRecentlyUpdatedRubric() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            assertPickerShows("Newest")
        }

    @Test
    fun pickingRubric_showsAndForwardsIt() =
        runComposeUiTest {
            val calls = mutableListOf<Pair<String, String>>()
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { id, subject -> calls += id to subject })
            }

            pickRubric(older.id)
            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()
            waitForIdle()

            assertPickerShows("Older")
            assertEquals(listOf(older.id to ""), calls)
        }

    @Test
    fun pickingRubric_callsOnInputChange_withRubricIdOnly() =
        runComposeUiTest {
            val changes = mutableListOf<SetupInput>()
            setContent {
                SetupScreen(
                    input = SetupInput(subject = "Bitcoin"),
                    onInputChange = { changes += it },
                    rubrics = RubricOptions.Loaded(rubrics),
                    loading = false,
                    error = null,
                    onAnalyze = { _, _ -> },
                    onOpenSettings = {},
                    onManageRubrics = {},
                )
            }

            pickRubric(middle.id)

            assertEquals(listOf(SetupInput(rubricId = middle.id, subject = "Bitcoin")), changes)
        }

    @Test
    fun selectionNoLongerListed_fallsBackToMostRecent() =
        runComposeUiTest {
            val calls = mutableListOf<String>()
            setContent {
                StatefulSetupScreen(
                    loading = false,
                    error = null,
                    onAnalyze = { id, _ -> calls += id },
                    initialInput = SetupInput(rubricId = "deleted"),
                )
            }

            assertPickerShows("Newest")
            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()
            waitForIdle()
            assertEquals(listOf(newest.id), calls)
        }

    @Test
    fun rubricWithoutQuestions_disablesAnalyze_andExplainsWhy() =
        runComposeUiTest {
            val calls = mutableListOf<String>()
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { id, _ -> calls += id }, rubricList = RubricOptions.Loaded(rubrics + empty))
            }

            assertPickerShows("Empty")
            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsNotEnabled()
            onNodeWithTag(SetupScreenTags.RUBRIC_NO_QUESTIONS, useUnmergedTree = true).assertExists()
            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()
            assertTrue(calls.isEmpty())

            pickRubric(newest.id)

            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsEnabled()
            onNodeWithTag(SetupScreenTags.RUBRIC_NO_QUESTIONS, useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun noRubrics_showsEmptyState_andDisablesAnalyze() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }, rubricList = RubricOptions.Loaded(emptyList())) }

            onNodeWithTag(SetupScreenTags.NO_RUBRICS).assertExists()
            onNodeWithTag(SetupScreenTags.RUBRIC_PICKER).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsNotEnabled()
        }

    @Test
    fun rubricsNotLoadedYet_showsLoading_notEmptyState() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }, rubricList = RubricOptions.Loading) }

            onNodeWithTag(SetupScreenTags.RUBRICS_LOADING).assertExists()
            onNodeWithTag(SetupScreenTags.NO_RUBRICS).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.RUBRIC_PICKER).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsNotEnabled()
        }

    @Test
    fun rubricsLoadFailed_showsError_andDisablesAnalyze() =
        runComposeUiTest {
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }, rubricList = RubricOptions.LoadFailed)
            }

            onNodeWithTag(SetupScreenTags.RUBRICS_LOAD_FAILED).assertExists()
            onNodeWithTag(SetupScreenTags.RUBRICS_LOADING).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.NO_RUBRICS).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.RUBRIC_PICKER).assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsNotEnabled()
        }

    @Test
    fun rubricsLoaded_hidesLoading() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag(SetupScreenTags.RUBRICS_LOADING).assertDoesNotExist()
        }

    @Test
    fun manageRubrics_invokesCallbackOnce() =
        runComposeUiTest {
            var opened = 0
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }, onManageRubrics = { opened++ })
            }

            onNodeWithTag(SetupScreenTags.MANAGE_RUBRICS).performClick()

            assertEquals(1, opened)
        }

    @Test
    fun freeTextRubricFieldsAreGone() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag("setup_rubric_title").assertDoesNotExist()
            onNodeWithTag("setup_rubric_text").assertDoesNotExist()
            onNodeWithTag("setup_load_sample").assertDoesNotExist()
            onNodeWithTag(SetupScreenTags.NO_RUBRICS).assertDoesNotExist()
        }

    @Test
    fun apiKeyField_isGone() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag("setup_api_key").assertDoesNotExist()
        }

    @Test
    fun openSettings_invokesCallbackOnce() =
        runComposeUiTest {
            var opened = 0
            setContent {
                StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }, onOpenSettings = { opened++ })
            }

            onNodeWithTag(SetupScreenTags.OPEN_SETTINGS).performClick()

            assertEquals(1, opened)
        }

    @Test
    fun openSettings_isAvailableWhileLoading() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = true, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag(SetupScreenTags.OPEN_SETTINGS).assertIsEnabled()
        }

    @Test
    fun loading_disablesAnalyze_andShowsIndicator() =
        runComposeUiTest {
            val calls = mutableListOf<String>()
            setContent { StatefulSetupScreen(loading = true, error = null, onAnalyze = { id, _ -> calls += id }) }

            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsNotEnabled()
            onNodeWithTag(SetupScreenTags.LOADING).assertExists()
            onNodeWithTag(SetupScreenTags.ANALYZE).performScrollTo().performClick()

            assertTrue(calls.isEmpty())
        }

    @Test
    fun notLoading_hidesIndicator_andEnablesAnalyze() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag(SetupScreenTags.ANALYZE).assertIsEnabled()
            onNodeWithTag(SetupScreenTags.LOADING).assertDoesNotExist()
        }

    @Test
    fun error_isDisplayed() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = "Subject is required", onAnalyze = { _, _ -> }) }

            onNodeWithTag(SetupScreenTags.ERROR).assertTextEquals("Subject is required")
        }

    @Test
    fun errorCleared_removesMessage() =
        runComposeUiTest {
            var currentError by mutableStateOf<String?>("Boom")
            setContent { StatefulSetupScreen(loading = false, error = currentError, onAnalyze = { _, _ -> }) }
            onNodeWithTag(SetupScreenTags.ERROR).assertExists()

            currentError = null
            waitForIdle()

            onNodeWithTag(SetupScreenTags.ERROR).assertDoesNotExist()
        }

    @Test
    fun noError_hidesErrorMessageFromTheStart() =
        runComposeUiTest {
            setContent { StatefulSetupScreen(loading = false, error = null, onAnalyze = { _, _ -> }) }

            onNodeWithTag(SetupScreenTags.ERROR).assertDoesNotExist()
        }

    @Test
    fun input_fromOutside_isRenderedInNonSecretFields() =
        runComposeUiTest {
            setContent {
                SetupScreen(
                    input = SetupInput(rubricId = middle.id, subject = "Bitcoin"),
                    onInputChange = {},
                    rubrics = RubricOptions.Loaded(rubrics),
                    loading = false,
                    error = null,
                    onAnalyze = { _, _ -> },
                    onOpenSettings = {},
                    onManageRubrics = {},
                )
            }

            onNodeWithTag(SetupScreenTags.SUBJECT)
                .assert(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.EditableText,
                        AnnotatedString("Bitcoin"),
                    ),
                )
            assertPickerShows("Middle")
        }

    @Test
    fun typing_callsOnInputChange_withCopyOfChangedFieldOnly() =
        runComposeUiTest {
            val changes = mutableListOf<SetupInput>()
            setContent {
                SetupScreen(
                    input = SetupInput(rubricId = middle.id),
                    onInputChange = { changes += it },
                    rubrics = RubricOptions.Loaded(rubrics),
                    loading = false,
                    error = null,
                    onAnalyze = { _, _ -> },
                    onOpenSettings = {},
                    onManageRubrics = {},
                )
            }

            onNodeWithTag(SetupScreenTags.SUBJECT).performTextInput("X")

            assertEquals(listOf(SetupInput(rubricId = middle.id, subject = "X")), changes)
        }
}

class SetupInputTest {
    @Test
    fun defaultConstructor_hasNoRubricAndBlankSubject() {
        assertEquals(SetupInput(null, ""), SetupInput())
    }

    @Test
    fun selectedRubric_prefersStoredIdWhenListed() {
        assertEquals(older, SetupInput(rubricId = older.id).selectedRubric(rubrics))
    }

    @Test
    fun selectedRubric_withoutChoiceIsMostRecentlyUpdated() {
        assertEquals(newest, SetupInput().selectedRubric(rubrics))
    }

    @Test
    fun selectedRubric_unknownIdFallsBackToMostRecentlyUpdated() {
        assertEquals(newest, SetupInput(rubricId = "deleted").selectedRubric(rubrics))
    }

    @Test
    fun selectedRubric_emptyListIsNull() {
        assertNull(SetupInput(rubricId = older.id).selectedRubric(emptyList()))
    }
}
