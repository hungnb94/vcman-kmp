package com.tekome.vcman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tekome.vcman.presentation.RubricOptions
import com.tekome.vcman.presentation.RubricSummary
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.rubric_list_load_failed
import vcman.sharedui.generated.resources.setup_analyze
import vcman.sharedui.generated.resources.setup_manage_rubrics
import vcman.sharedui.generated.resources.setup_no_rubrics
import vcman.sharedui.generated.resources.setup_open_settings
import vcman.sharedui.generated.resources.setup_rubric_label
import vcman.sharedui.generated.resources.setup_rubric_no_questions
import vcman.sharedui.generated.resources.setup_subject_label

/** [rubricId] is the user's explicit choice; null until they pick one. */
data class SetupInput(
    val rubricId: String? = null,
    val subject: String = "",
)

/** The chosen rubric if it still exists, otherwise the most recently edited one. */
internal fun SetupInput.selectedRubric(rubrics: List<RubricSummary>): RubricSummary? =
    rubrics.firstOrNull { it.id == rubricId } ?: rubrics.maxByOrNull { it.updatedAtEpochMillis }

internal object SetupScreenTags {
    const val RUBRIC_PICKER = "setup_rubric_picker"
    const val NO_RUBRICS = "setup_no_rubrics"
    const val RUBRICS_LOADING = "setup_rubrics_loading"
    const val RUBRICS_LOAD_FAILED = "setup_rubrics_load_failed"
    const val MANAGE_RUBRICS = "setup_manage_rubrics"
    const val RUBRIC_NO_QUESTIONS = "setup_rubric_no_questions"
    const val SUBJECT = "setup_subject"
    const val OPEN_SETTINGS = "setup_open_settings"
    const val ANALYZE = "setup_analyze"
    const val LOADING = "setup_loading"
    const val ERROR = "setup_error"

    fun rubricOption(id: String) = "setup_rubric_option_$id"
}

@Composable
fun SetupScreen(
    modifier: Modifier = Modifier,
    input: SetupInput,
    onInputChange: (SetupInput) -> Unit,
    rubrics: RubricOptions,
    loading: Boolean,
    error: String?,
    onAnalyze: (rubricId: String, subject: String) -> Unit,
    onOpenSettings: () -> Unit,
    onManageRubrics: () -> Unit,
) {
    val selected = (rubrics as? RubricOptions.Loaded)?.let { input.selectedRubric(it.rubrics) }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.align(Alignment.End)) {
            TextButton(onClick = onManageRubrics, modifier = Modifier.testTag(SetupScreenTags.MANAGE_RUBRICS)) {
                Text(stringResource(Res.string.setup_manage_rubrics))
            }
            TextButton(onClick = onOpenSettings, modifier = Modifier.testTag(SetupScreenTags.OPEN_SETTINGS)) {
                Text(stringResource(Res.string.setup_open_settings))
            }
        }
        when (rubrics) {
            RubricOptions.Loading ->
                CircularProgressIndicator(
                    modifier =
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag(SetupScreenTags.RUBRICS_LOADING),
                )

            RubricOptions.LoadFailed ->
                Text(
                    text = stringResource(Res.string.rubric_list_load_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(SetupScreenTags.RUBRICS_LOAD_FAILED),
                )

            is RubricOptions.Loaded ->
                if (selected == null) {
                    Text(
                        text = stringResource(Res.string.setup_no_rubrics),
                        modifier = Modifier.testTag(SetupScreenTags.NO_RUBRICS),
                    )
                } else {
                    RubricPicker(
                        rubrics = rubrics.rubrics,
                        selected = selected,
                        onSelect = { onInputChange(input.copy(rubricId = it.id)) },
                    )
                }
        }
        OutlinedTextField(
            value = input.subject,
            onValueChange = { onInputChange(input.copy(subject = it)) },
            label = { Text(stringResource(Res.string.setup_subject_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(SetupScreenTags.SUBJECT),
        )
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                modifier =
                    Modifier
                        .testTag(SetupScreenTags.ERROR)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            onClick = { selected?.let { onAnalyze(it.id, input.subject) } },
            enabled = !loading && selected != null && selected.questionCount > 0,
            modifier = Modifier.fillMaxWidth().testTag(SetupScreenTags.ANALYZE),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier =
                        Modifier
                            .size(18.dp)
                            .testTag(SetupScreenTags.LOADING),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(Res.string.setup_analyze))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RubricPicker(
    rubrics: List<RubricSummary>,
    selected: RubricSummary,
    onSelect: (RubricSummary) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.title,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(Res.string.setup_rubric_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            supportingText =
                if (selected.questionCount == 0) {
                    {
                        Text(
                            text = stringResource(Res.string.setup_rubric_no_questions),
                            modifier = Modifier.testTag(SetupScreenTags.RUBRIC_NO_QUESTIONS),
                        )
                    }
                } else {
                    null
                },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .testTag(SetupScreenTags.RUBRIC_PICKER),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            rubrics.forEach { rubric ->
                DropdownMenuItem(
                    text = { Text(rubric.title) },
                    onClick = {
                        expanded = false
                        onSelect(rubric)
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    modifier = Modifier.testTag(SetupScreenTags.rubricOption(rubric.id)),
                )
            }
        }
    }
}

@Composable
@Preview
private fun SetupScreenPreview() {
    MaterialTheme {
        SetupScreen(
            input = SetupInput(subject = "Bitcoin"),
            onInputChange = {},
            rubrics =
                RubricOptions.Loaded(
                    listOf(RubricSummary(id = "demo", title = "Demo", questionCount = 3, updatedAtEpochMillis = 0L)),
                ),
            loading = false,
            error = "Vi du thong bao loi",
            onAnalyze = { _, _ -> },
            onOpenSettings = {},
            onManageRubrics = {},
        )
    }
}
