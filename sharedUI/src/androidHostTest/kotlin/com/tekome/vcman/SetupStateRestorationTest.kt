package com.tekome.vcman

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.StateRestorationTester
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import com.tekome.vcman.presentation.AnalysisUiState
import com.tekome.vcman.presentation.RubricOptions
import com.tekome.vcman.ui.ComposeUiTestRunner
import com.tekome.vcman.ui.SetupScreenTags
import com.tekome.vcman.ui.pickRubric
import kotlin.test.Test

/** StateRestorationTester is not implemented on iOS (skiko), so this lives in androidHostTest. */
@OptIn(ExperimentalTestApi::class)
class SetupStateRestorationTest : ComposeUiTestRunner() {
    private val rubrics =
        listOf(
            testRubric("older", title = "Older", updatedAtEpochMillis = 1L).summary(),
            testRubric("newest", title = "Newest", updatedAtEpochMillis = 2L).summary(),
        )

    @Test
    fun rubricChoiceAndSubject_surviveStateRestoration() =
        runComposeUiTest {
            val restorationTester = StateRestorationTester(this)
            restorationTester.setContent {
                AppContent(
                    uiState = AnalysisUiState.Idle,
                    rubrics = RubricOptions.Loaded(rubrics),
                    onAnalyze = { _, _ -> },
                    onAnalyzeAgain = {},
                )
            }
            pickRubric("older")
            onNodeWithTag(SetupScreenTags.SUBJECT).performTextInput("Bitcoin")

            restorationTester.emulateSaveAndRestore()

            onNodeWithTag(SetupScreenTags.RUBRIC_PICKER)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Older")))
            onNodeWithTag(SetupScreenTags.SUBJECT)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Bitcoin")))
        }
}
