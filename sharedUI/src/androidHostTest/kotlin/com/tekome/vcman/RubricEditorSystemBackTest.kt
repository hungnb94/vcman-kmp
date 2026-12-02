package com.tekome.vcman

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runAndroidComposeUiTest
import com.tekome.vcman.ui.ComposeUiTestRunner
import com.tekome.vcman.ui.RubricEditorScreenTags
import com.tekome.vcman.ui.RubricListScreenTags
import kotlin.test.Test

/** The system back gesture goes through the Activity, so this case cannot live in commonTest. */
@OptIn(ExperimentalTestApi::class)
class RubricEditorSystemBackTest : ComposeUiTestRunner() {
    @Test
    fun systemBack_withUnsavedChanges_asksBeforeLeaving() =
        runAndroidComposeUiTest<ComponentActivity> {
            openRubricList(InMemoryRubricRepository(listOf(testRubric("r", title = "Stored"))))
            onNodeWithTag(RubricListScreenTags.item("r")).performClick()
            waitForIdle()
            onNodeWithTag(RubricEditorScreenTags.NAME).performTextInput(" edited")
            waitForIdle()

            runOnUiThread { activity!!.onBackPressedDispatcher.onBackPressed() }
            waitForIdle()

            onNodeWithTag(RubricEditorScreenTags.DISCARD_DIALOG).assertExists()
            onNodeWithTag(RubricEditorScreenTags.NAME).assertExists()
        }

    @Test
    fun systemBack_withoutChanges_leavesAtOnce() =
        runAndroidComposeUiTest<ComponentActivity> {
            openRubricList(InMemoryRubricRepository(listOf(testRubric("r", title = "Stored"))))
            onNodeWithTag(RubricListScreenTags.item("r")).performClick()
            waitForIdle()

            runOnUiThread { activity!!.onBackPressedDispatcher.onBackPressed() }
            waitForIdle()

            onNodeWithTag(RubricEditorScreenTags.DISCARD_DIALOG).assertDoesNotExist()
            onNodeWithTag(RubricListScreenTags.TITLE).assertExists()
        }
}
