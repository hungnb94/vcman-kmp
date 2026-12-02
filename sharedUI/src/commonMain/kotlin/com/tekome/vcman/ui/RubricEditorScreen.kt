package com.tekome.vcman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tekome.vcman.presentation.MoveDirection
import com.tekome.vcman.presentation.QuestionDraft
import com.tekome.vcman.presentation.RubricDraft
import com.tekome.vcman.presentation.RubricEditorActions
import com.tekome.vcman.presentation.RubricEditorUiState
import com.tekome.vcman.presentation.RubricFieldError
import com.tekome.vcman.presentation.SaveStatus
import com.tekome.vcman.presentation.SectionDraft
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.rubric_cancel
import vcman.sharedui.generated.resources.rubric_discard_confirm
import vcman.sharedui.generated.resources.rubric_discard_text
import vcman.sharedui.generated.resources.rubric_discard_title
import vcman.sharedui.generated.resources.rubric_done
import vcman.sharedui.generated.resources.rubric_editor_add_question
import vcman.sharedui.generated.resources.rubric_editor_add_section
import vcman.sharedui.generated.resources.rubric_editor_delete_question
import vcman.sharedui.generated.resources.rubric_editor_delete_section
import vcman.sharedui.generated.resources.rubric_editor_description_label
import vcman.sharedui.generated.resources.rubric_editor_edit_question
import vcman.sharedui.generated.resources.rubric_editor_load_failed
import vcman.sharedui.generated.resources.rubric_editor_move_question_down
import vcman.sharedui.generated.resources.rubric_editor_move_question_up
import vcman.sharedui.generated.resources.rubric_editor_move_section_down
import vcman.sharedui.generated.resources.rubric_editor_move_section_up
import vcman.sharedui.generated.resources.rubric_editor_name_label
import vcman.sharedui.generated.resources.rubric_editor_no_questions
import vcman.sharedui.generated.resources.rubric_editor_no_sections
import vcman.sharedui.generated.resources.rubric_editor_not_found
import vcman.sharedui.generated.resources.rubric_editor_question_title
import vcman.sharedui.generated.resources.rubric_editor_question_weight
import vcman.sharedui.generated.resources.rubric_editor_rename_section
import vcman.sharedui.generated.resources.rubric_editor_save
import vcman.sharedui.generated.resources.rubric_editor_save_failed
import vcman.sharedui.generated.resources.rubric_editor_title_edit
import vcman.sharedui.generated.resources.rubric_editor_title_new
import vcman.sharedui.generated.resources.rubric_editor_untitled_section
import vcman.sharedui.generated.resources.rubric_keep_editing
import vcman.sharedui.generated.resources.rubric_question_dialog_title_edit
import vcman.sharedui.generated.resources.rubric_question_dialog_title_new
import vcman.sharedui.generated.resources.rubric_question_guidance_label
import vcman.sharedui.generated.resources.rubric_question_text_label
import vcman.sharedui.generated.resources.rubric_question_weight_label
import vcman.sharedui.generated.resources.rubric_section_dialog_title_new
import vcman.sharedui.generated.resources.rubric_section_dialog_title_rename
import vcman.sharedui.generated.resources.rubric_section_name_label
import vcman.sharedui.generated.resources.settings_back

internal object RubricEditorScreenTags {
    const val TITLE = "rubric_editor_title"
    const val BACK = "rubric_editor_back"
    const val SAVE = "rubric_editor_save"
    const val LOADING = "rubric_editor_loading"
    const val NOT_FOUND = "rubric_editor_not_found"
    const val LOAD_FAILED = "rubric_editor_load_failed"
    const val SAVE_FAILED = "rubric_editor_save_failed"
    const val NAME = "rubric_editor_name"
    const val NAME_ERROR = "rubric_editor_name_error"
    const val DESCRIPTION = "rubric_editor_description"
    const val NO_SECTIONS = "rubric_editor_no_sections"
    const val ADD_SECTION = "rubric_editor_add_section"

    const val DISCARD_DIALOG = "rubric_editor_discard_dialog"
    const val DISCARD_CONFIRM = "rubric_editor_discard_confirm"
    const val DISCARD_CANCEL = "rubric_editor_discard_cancel"

    const val SECTION_DIALOG = "rubric_section_dialog"
    const val SECTION_DIALOG_NAME = "rubric_section_dialog_name"
    const val SECTION_DIALOG_ERROR = "rubric_section_dialog_error"
    const val SECTION_DIALOG_CONFIRM = "rubric_section_dialog_confirm"
    const val SECTION_DIALOG_CANCEL = "rubric_section_dialog_cancel"

    const val QUESTION_DIALOG = "rubric_question_dialog"
    const val QUESTION_DIALOG_TEXT = "rubric_question_dialog_text"
    const val QUESTION_DIALOG_TEXT_ERROR = "rubric_question_dialog_text_error"
    const val QUESTION_DIALOG_WEIGHT = "rubric_question_dialog_weight"
    const val QUESTION_DIALOG_WEIGHT_ERROR = "rubric_question_dialog_weight_error"
    const val QUESTION_DIALOG_GUIDANCE = "rubric_question_dialog_guidance"
    const val QUESTION_DIALOG_CONFIRM = "rubric_question_dialog_confirm"
    const val QUESTION_DIALOG_CANCEL = "rubric_question_dialog_cancel"

    fun section(id: String) = "rubric_editor_section_$id"

    fun sectionName(id: String) = "rubric_editor_section_name_$id"

    fun sectionError(id: String) = "rubric_editor_section_error_$id"

    fun renameSection(id: String) = "rubric_editor_rename_section_$id"

    fun deleteSection(id: String) = "rubric_editor_delete_section_$id"

    fun moveSectionUp(id: String) = "rubric_editor_move_section_up_$id"

    fun moveSectionDown(id: String) = "rubric_editor_move_section_down_$id"

    fun noQuestions(sectionId: String) = "rubric_editor_no_questions_$sectionId"

    fun addQuestion(sectionId: String) = "rubric_editor_add_question_$sectionId"

    fun question(id: String) = "rubric_editor_question_$id"

    fun questionText(id: String) = "rubric_editor_question_text_$id"

    fun questionError(id: String) = "rubric_editor_question_error_$id"

    fun editQuestion(id: String) = "rubric_editor_edit_question_$id"

    fun deleteQuestion(id: String) = "rubric_editor_delete_question_$id"

    fun moveQuestionUp(id: String) = "rubric_editor_move_question_up_$id"

    fun moveQuestionDown(id: String) = "rubric_editor_move_question_down_$id"
}

/**
 * [onLeave] closes the screen without asking; the screen asks first itself when there are unsaved
 * changes, for both the top-bar arrow and the system back gesture. [onLeave] is also called once the
 * rubric is saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RubricEditorScreen(
    modifier: Modifier = Modifier,
    state: RubricEditorUiState,
    actions: RubricEditorActions,
    onLeave: () -> Unit,
) {
    var dialog by rememberSaveable(stateSaver = EditorDialogSaver) { mutableStateOf<EditorDialog?>(null) }
    val editing = state as? RubricEditorUiState.Editing
    val hasUnsavedChanges = editing?.isDirty == true
    val requestLeave = { if (hasUnsavedChanges) dialog = EditorDialog.Discard else onLeave() }

    PlatformBackHandler(enabled = hasUnsavedChanges, onBack = { dialog = EditorDialog.Discard })

    val saved = editing?.saveStatus == SaveStatus.Saved
    LaunchedEffect(saved) {
        if (saved) onLeave()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text =
                            stringResource(
                                if (editing?.isNew == true) Res.string.rubric_editor_title_new else Res.string.rubric_editor_title_edit,
                            ),
                        modifier = Modifier.testTag(RubricEditorScreenTags.TITLE).semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = requestLeave, modifier = Modifier.testTag(RubricEditorScreenTags.BACK)) {
                        Icon(imageVector = VcmanIcons.ArrowBack, contentDescription = stringResource(Res.string.settings_back))
                    }
                },
                actions = {
                    if (editing != null) {
                        TextButton(
                            onClick = actions::save,
                            enabled = editing.canSave,
                            modifier = Modifier.testTag(RubricEditorScreenTags.SAVE),
                        ) {
                            Text(stringResource(Res.string.rubric_editor_save))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        when (state) {
            RubricEditorUiState.Loading -> {
                Message(innerPadding) {
                    CircularProgressIndicator(modifier = Modifier.testTag(RubricEditorScreenTags.LOADING))
                }
            }

            RubricEditorUiState.NotFound -> {
                Message(innerPadding) {
                    ErrorText(stringResource(Res.string.rubric_editor_not_found), RubricEditorScreenTags.NOT_FOUND)
                }
            }

            RubricEditorUiState.LoadFailed -> {
                Message(innerPadding) {
                    ErrorText(stringResource(Res.string.rubric_editor_load_failed), RubricEditorScreenTags.LOAD_FAILED)
                }
            }

            is RubricEditorUiState.Editing -> {
                EditorForm(
                    innerPadding = innerPadding,
                    state = state,
                    actions = actions,
                    onOpenDialog = { dialog = it },
                )
            }
        }
    }

    EditorDialogs(
        dialog = dialog,
        draft = editing?.draft,
        actions = actions,
        onLeave = onLeave,
        onClose = { dialog = null },
    )
}

@Composable
private fun EditorDialogs(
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
private fun Message(
    innerPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ErrorText(
    text: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier =
            modifier
                .testTag(tag)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun EditorForm(
    innerPadding: PaddingValues,
    state: RubricEditorUiState.Editing,
    actions: RubricEditorActions,
    onOpenDialog: (EditorDialog) -> Unit,
) {
    val draft = state.draft
    val titleError = state.errors.firstOrNull { it == RubricFieldError.BlankTitle }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.saveStatus == SaveStatus.Failed) {
            ErrorText(stringResource(Res.string.rubric_editor_save_failed), RubricEditorScreenTags.SAVE_FAILED)
        }
        OutlinedTextField(
            value = draft.title,
            onValueChange = actions::setTitle,
            label = { Text(stringResource(Res.string.rubric_editor_name_label)) },
            singleLine = true,
            isError = titleError != null,
            supportingText =
                titleError?.let { error ->
                    { Text(error.asText(), modifier = Modifier.testTag(RubricEditorScreenTags.NAME_ERROR)) }
                },
            modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.NAME),
        )
        OutlinedTextField(
            value = draft.description,
            onValueChange = actions::setDescription,
            label = { Text(stringResource(Res.string.rubric_editor_description_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.DESCRIPTION),
        )
        if (draft.sections.isEmpty()) {
            Text(
                text = stringResource(Res.string.rubric_editor_no_sections),
                modifier = Modifier.testTag(RubricEditorScreenTags.NO_SECTIONS),
            )
        }
        draft.sections.forEachIndexed { index, section ->
            SectionCard(
                section = section,
                isFirst = index == 0,
                isLast = index == draft.sections.lastIndex,
                errors = state.errors,
                actions = actions,
                onOpenDialog = onOpenDialog,
            )
        }
        OutlinedButton(
            onClick = { onOpenDialog(EditorDialog.NewSection) },
            modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.ADD_SECTION),
        ) {
            Text(stringResource(Res.string.rubric_editor_add_section))
        }
    }
}

@Composable
private fun SectionCard(
    section: SectionDraft,
    isFirst: Boolean,
    isLast: Boolean,
    errors: List<RubricFieldError>,
    actions: RubricEditorActions,
    onOpenDialog: (EditorDialog) -> Unit,
) {
    val sectionError = errors.firstOrNull { it is RubricFieldError.BlankSectionName && it.targetId == section.id }
    val label = section.name.ifBlank { stringResource(Res.string.rubric_editor_untitled_section) }
    OutlinedCard(modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.section(section.id))) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).testTag(RubricEditorScreenTags.sectionName(section.id)).semantics { heading() },
                )
                ReorderButtons(
                    isFirst = isFirst,
                    isLast = isLast,
                    upTag = RubricEditorScreenTags.moveSectionUp(section.id),
                    downTag = RubricEditorScreenTags.moveSectionDown(section.id),
                    upDescription = stringResource(Res.string.rubric_editor_move_section_up, label),
                    downDescription = stringResource(Res.string.rubric_editor_move_section_down, label),
                    onMove = { actions.moveSection(section.id, it) },
                )
                ActionIcon(
                    icon = VcmanIcons.Edit,
                    description = stringResource(Res.string.rubric_editor_rename_section, label),
                    tag = RubricEditorScreenTags.renameSection(section.id),
                    onClick = { onOpenDialog(EditorDialog.RenameSection(section.id)) },
                )
                ActionIcon(
                    icon = VcmanIcons.Delete,
                    description = stringResource(Res.string.rubric_editor_delete_section, label),
                    tag = RubricEditorScreenTags.deleteSection(section.id),
                    onClick = { actions.deleteSection(section.id) },
                )
            }
            if (sectionError != null) {
                ErrorText(sectionError.asText(), RubricEditorScreenTags.sectionError(section.id))
            }
            if (section.questions.isEmpty()) {
                Text(
                    text = stringResource(Res.string.rubric_editor_no_questions),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag(RubricEditorScreenTags.noQuestions(section.id)),
                )
            }
            section.questions.forEachIndexed { index, question ->
                QuestionRow(
                    sectionId = section.id,
                    question = question,
                    number = index + 1,
                    isFirst = index == 0,
                    isLast = index == section.questions.lastIndex,
                    errors = errors.filter { it.targetId == question.id },
                    actions = actions,
                    onOpenDialog = onOpenDialog,
                )
            }
            TextButton(
                onClick = { onOpenDialog(EditorDialog.NewQuestion(section.id)) },
                modifier = Modifier.testTag(RubricEditorScreenTags.addQuestion(section.id)),
            ) {
                Icon(imageVector = VcmanIcons.Add, contentDescription = null)
                Text(stringResource(Res.string.rubric_editor_add_question))
            }
        }
    }
}

@Composable
private fun QuestionRow(
    sectionId: String,
    question: QuestionDraft,
    number: Int,
    isFirst: Boolean,
    isLast: Boolean,
    errors: List<RubricFieldError>,
    actions: RubricEditorActions,
    onOpenDialog: (EditorDialog) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().testTag(RubricEditorScreenTags.question(question.id))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.rubric_editor_question_title, number, question.text),
                    modifier = Modifier.testTag(RubricEditorScreenTags.questionText(question.id)),
                )
                Text(
                    text = stringResource(Res.string.rubric_editor_question_weight, question.weightText.trim()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            ReorderButtons(
                isFirst = isFirst,
                isLast = isLast,
                upTag = RubricEditorScreenTags.moveQuestionUp(question.id),
                downTag = RubricEditorScreenTags.moveQuestionDown(question.id),
                upDescription = stringResource(Res.string.rubric_editor_move_question_up, number),
                downDescription = stringResource(Res.string.rubric_editor_move_question_down, number),
                onMove = { actions.moveQuestion(sectionId, question.id, it) },
            )
            ActionIcon(
                icon = VcmanIcons.Edit,
                description = stringResource(Res.string.rubric_editor_edit_question, number),
                tag = RubricEditorScreenTags.editQuestion(question.id),
                onClick = { onOpenDialog(EditorDialog.EditQuestion(question.id)) },
            )
            ActionIcon(
                icon = VcmanIcons.Delete,
                description = stringResource(Res.string.rubric_editor_delete_question, number),
                tag = RubricEditorScreenTags.deleteQuestion(question.id),
                onClick = { actions.deleteQuestion(question.id) },
            )
        }
        errors.firstOrNull()?.let { error ->
            ErrorText(error.asText(), RubricEditorScreenTags.questionError(question.id))
        }
    }
}

@Composable
private fun ReorderButtons(
    isFirst: Boolean,
    isLast: Boolean,
    upTag: String,
    downTag: String,
    upDescription: String,
    downDescription: String,
    onMove: (MoveDirection) -> Unit,
) {
    ActionIcon(
        icon = VcmanIcons.ArrowUpward,
        description = upDescription,
        tag = upTag,
        enabled = !isFirst,
        onClick = { onMove(MoveDirection.Up) },
    )
    ActionIcon(
        icon = VcmanIcons.ArrowDownward,
        description = downDescription,
        tag = downTag,
        enabled = !isLast,
        onClick = { onMove(MoveDirection.Down) },
    )
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    description: String,
    tag: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.testTag(tag)) {
        Icon(imageVector = icon, contentDescription = description)
    }
}

@Composable
private fun DiscardChangesDialog(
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
private fun SectionNameDialog(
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
private fun QuestionEditDialog(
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

private sealed interface EditorDialog {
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

private val EditorDialogSaver =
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

private object NoOpRubricEditorActions : RubricEditorActions {
    override fun setTitle(title: String) = Unit

    override fun setDescription(description: String) = Unit

    override fun addSection(name: String) = Unit

    override fun renameSection(
        sectionId: String,
        name: String,
    ) = Unit

    override fun deleteSection(sectionId: String) = Unit

    override fun moveSection(
        sectionId: String,
        direction: MoveDirection,
    ) = Unit

    override fun addQuestion(
        sectionId: String,
        text: String,
        weightText: String,
        guidance: String,
    ) = Unit

    override fun editQuestion(
        questionId: String,
        text: String,
        weightText: String,
        guidance: String,
    ) = Unit

    override fun deleteQuestion(questionId: String) = Unit

    override fun moveQuestion(
        sectionId: String,
        questionId: String,
        direction: MoveDirection,
    ) = Unit

    override fun save() = Unit
}

@Composable
@Preview
private fun RubricEditorScreenPreview() {
    MaterialTheme {
        RubricEditorScreen(
            state =
                RubricEditorUiState.Editing(
                    draft =
                        RubricDraft(
                            title = "Demo",
                            description = "",
                            sections =
                                listOf(
                                    SectionDraft(
                                        id = "s1",
                                        name = "Team",
                                        questions =
                                            listOf(
                                                QuestionDraft(id = "q1", text = "Is the team public?", weightText = "1.5", guidance = ""),
                                            ),
                                    ),
                                ),
                        ),
                    isNew = false,
                    isDirty = true,
                    saveStatus = SaveStatus.Idle,
                ),
            actions = NoOpRubricEditorActions,
            onLeave = {},
        )
    }
}
