package com.tekome.vcman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tekome.vcman.presentation.QuestionDraft
import com.tekome.vcman.presentation.RubricDraft
import com.tekome.vcman.presentation.RubricEditorActions
import com.tekome.vcman.presentation.RubricFieldError
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.rubric_cancel
import vcman.sharedui.generated.resources.rubric_discard_confirm
import vcman.sharedui.generated.resources.rubric_discard_text
import vcman.sharedui.generated.resources.rubric_discard_title
import vcman.sharedui.generated.resources.rubric_done
import vcman.sharedui.generated.resources.rubric_keep_editing
import vcman.sharedui.generated.resources.rubric_question_dialog_title_edit
import vcman.sharedui.generated.resources.rubric_question_dialog_title_new
import vcman.sharedui.generated.resources.rubric_question_guidance_label
import vcman.sharedui.generated.resources.rubric_question_text_label
import vcman.sharedui.generated.resources.rubric_question_weight_label
import vcman.sharedui.generated.resources.rubric_section_dialog_title_new
import vcman.sharedui.generated.resources.rubric_section_dialog_title_rename
import vcman.sharedui.generated.resources.rubric_section_name_label

@Composable
internal fun EditorDialogs(
    dialog: EditorDialog?,
    draft: RubricDraft?,
    actions: RubricEditorActions,
    onLeave: () -> Unit,
    onClose: () -> Unit,
) {
    when (dialog) {
        null -> {}

        EditorDialog.Discard -> {
            DiscardChangesDialog(
                onDiscard = {
                    onClose()
                    onLeave()
                },
                onKeepEditing = onClose,
            )
        }

        EditorDialog.NewSection -> {
            SectionNameDialog(
                isNew = true,
                initialName = "",
                onConfirm = { name ->
                    onClose()
                    actions.addSection(name)
                },
                onDismiss = onClose,
            )
        }

        is EditorDialog.RenameSection -> {
            val section = draft?.sections?.firstOrNull { it.id == dialog.sectionId }
            if (section != null) {
                SectionNameDialog(
                    isNew = false,
                    initialName = section.name,
                    onConfirm = { name ->
                        onClose()
                        actions.renameSection(section.id, name)
                    },
                    onDismiss = onClose,
                )
            }
        }

        is EditorDialog.NewQuestion -> {
            QuestionEditDialog(
                initial = null,
                onConfirm = { text, weight, guidance ->
                    onClose()
                    actions.addQuestion(dialog.sectionId, text, weight, guidance)
                },
                onDismiss = onClose,
            )
        }

        is EditorDialog.EditQuestion -> {
            val question = draft?.sections?.flatMap { it.questions }?.firstOrNull { it.id == dialog.questionId }
            if (question != null) {
                QuestionEditDialog(
                    initial = question,
                    onConfirm = { text, weight, guidance ->
                        onClose()
                        actions.editQuestion(question.id, text, weight, guidance)
                    },
                    onDismiss = onClose,
                )
            }
        }
    }
}

@Composable
internal fun DiscardChangesDialog(
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = { Text(stringResource(Res.string.rubric_discard_title)) },
        text = { Text(stringResource(Res.string.rubric_discard_text)) },
        confirmButton = {
            TextButton(onClick = onDiscard, modifier = Modifier.testTag(RubricEditorScreenTags.DISCARD_CONFIRM)) {
                Text(stringResource(Res.string.rubric_discard_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing, modifier = Modifier.testTag(RubricEditorScreenTags.DISCARD_CANCEL)) {
                Text(stringResource(Res.string.rubric_keep_editing))
            }
        },
        modifier = Modifier.testTag(RubricEditorScreenTags.DISCARD_DIALOG),
    )
}

@Composable
internal fun SectionNameDialog(
    isNew: Boolean,
    initialName: String,
    onConfirm: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val error = RubricFieldError.BlankSectionName(sectionId = "").takeIf { name.isBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (isNew) Res.string.rubric_section_dialog_title_new else Res.string.rubric_section_dialog_title_rename))
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(Res.string.rubric_section_name_label)) },
                singleLine = true,
                isError = error != null,
                supportingText =
                    error?.let { { Text(it.asText(), modifier = Modifier.testTag(RubricEditorScreenTags.SECTION_DIALOG_ERROR)) } },
                modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.SECTION_DIALOG_NAME),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = error == null,
                modifier = Modifier.testTag(RubricEditorScreenTags.SECTION_DIALOG_CONFIRM),
            ) {
                Text(stringResource(Res.string.rubric_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(RubricEditorScreenTags.SECTION_DIALOG_CANCEL)) {
                Text(stringResource(Res.string.rubric_cancel))
            }
        },
        modifier = Modifier.testTag(RubricEditorScreenTags.SECTION_DIALOG),
    )
}

/** [initial] is the question being edited, or null to create one. */
@Composable
internal fun QuestionEditDialog(
    initial: QuestionDraft?,
    onConfirm: (text: String, weightText: String, guidance: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial?.text.orEmpty()) }
    var weightText by rememberSaveable { mutableStateOf(initial?.weightText.orEmpty()) }
    var guidance by rememberSaveable { mutableStateOf(initial?.guidance.orEmpty()) }
    val errors = QuestionDraft(initial?.id.orEmpty(), text, weightText, guidance).errors()
    val textError = errors.firstOrNull { !it.isWeightError }
    val weightError = errors.firstOrNull { it.isWeightError }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial ==
                        null
                    ) {
                        Res.string.rubric_question_dialog_title_new
                    } else {
                        Res.string.rubric_question_dialog_title_edit
                    },
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(Res.string.rubric_question_text_label)) },
                    isError = textError != null,
                    supportingText =
                        textError?.let {
                            { Text(it.asText(), modifier = Modifier.testTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT_ERROR)) }
                        },
                    modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.QUESTION_DIALOG_TEXT),
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text(stringResource(Res.string.rubric_question_weight_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = weightError != null,
                    supportingText =
                        weightError?.let {
                            { Text(it.asText(), modifier = Modifier.testTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT_ERROR)) }
                        },
                    modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.QUESTION_DIALOG_WEIGHT),
                )
                OutlinedTextField(
                    value = guidance,
                    onValueChange = { guidance = it },
                    label = { Text(stringResource(Res.string.rubric_question_guidance_label)) },
                    modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.QUESTION_DIALOG_GUIDANCE),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text, weightText, guidance) },
                enabled = errors.isEmpty(),
                modifier = Modifier.testTag(RubricEditorScreenTags.QUESTION_DIALOG_CONFIRM),
            ) {
                Text(stringResource(Res.string.rubric_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(RubricEditorScreenTags.QUESTION_DIALOG_CANCEL)) {
                Text(stringResource(Res.string.rubric_cancel))
            }
        },
        modifier = Modifier.testTag(RubricEditorScreenTags.QUESTION_DIALOG),
    )
}

internal sealed interface EditorDialog {
    data object Discard : EditorDialog

    data object NewSection : EditorDialog

    data class RenameSection(
        val sectionId: String,
    ) : EditorDialog

    data class NewQuestion(
        val sectionId: String,
    ) : EditorDialog

    data class EditQuestion(
        val questionId: String,
    ) : EditorDialog
}

internal val EditorDialogSaver =
    Saver<EditorDialog?, List<String>>(
        save = { dialog ->
            when (dialog) {
                null -> emptyList()
                EditorDialog.Discard -> listOf("discard")
                EditorDialog.NewSection -> listOf("new_section")
                is EditorDialog.RenameSection -> listOf("rename_section", dialog.sectionId)
                is EditorDialog.NewQuestion -> listOf("new_question", dialog.sectionId)
                is EditorDialog.EditQuestion -> listOf("edit_question", dialog.questionId)
            }
        },
        restore = { saved ->
            when (saved.firstOrNull()) {
                "discard" -> EditorDialog.Discard
                "new_section" -> EditorDialog.NewSection
                "rename_section" -> EditorDialog.RenameSection(saved[1])
                "new_question" -> EditorDialog.NewQuestion(saved[1])
                "edit_question" -> EditorDialog.EditQuestion(saved[1])
                else -> null
            }
        },
    )
