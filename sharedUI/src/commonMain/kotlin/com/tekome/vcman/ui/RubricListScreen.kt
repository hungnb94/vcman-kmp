package com.tekome.vcman.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tekome.vcman.presentation.RubricListUiState
import com.tekome.vcman.presentation.RubricSummary
import org.jetbrains.compose.resources.stringResource
import vcman.sharedui.generated.resources.Res
import vcman.sharedui.generated.resources.rubric_cancel
import vcman.sharedui.generated.resources.rubric_delete
import vcman.sharedui.generated.resources.rubric_delete_confirm
import vcman.sharedui.generated.resources.rubric_delete_confirm_text
import vcman.sharedui.generated.resources.rubric_delete_confirm_title
import vcman.sharedui.generated.resources.rubric_list_create
import vcman.sharedui.generated.resources.rubric_list_empty
import vcman.sharedui.generated.resources.rubric_list_load_failed
import vcman.sharedui.generated.resources.rubric_list_title
import vcman.sharedui.generated.resources.rubric_question_count
import vcman.sharedui.generated.resources.settings_back

internal object RubricListScreenTags {
    const val TITLE = "rubric_list_title"
    const val BACK = "rubric_list_back"
    const val CREATE = "rubric_list_create"
    const val LOADING = "rubric_list_loading"
    const val EMPTY = "rubric_list_empty"
    const val LOAD_FAILED = "rubric_list_load_failed"
    const val DELETE_DIALOG = "rubric_list_delete_dialog"
    const val DELETE_CONFIRM = "rubric_list_delete_confirm"
    const val DELETE_CANCEL = "rubric_list_delete_cancel"

    fun item(id: String) = "rubric_list_item_$id"

    fun delete(id: String) = "rubric_list_delete_$id"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RubricListScreen(
    modifier: Modifier = Modifier,
    state: RubricListUiState,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (rubricId: String) -> Unit,
    onDelete: (rubricId: String) -> Unit,
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.rubric_list_title),
                        modifier = Modifier.testTag(RubricListScreenTags.TITLE).semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag(RubricListScreenTags.BACK)) {
                        Icon(imageVector = VcmanIcons.ArrowBack, contentDescription = stringResource(Res.string.settings_back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreate,
                modifier = Modifier.testTag(RubricListScreenTags.CREATE),
            ) {
                Icon(imageVector = VcmanIcons.Add, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(Res.string.rubric_list_create))
            }
        },
    ) { innerPadding ->
        when (state) {
            RubricListUiState.Loading -> {
                CenteredBox(innerPadding) {
                    CircularProgressIndicator(modifier = Modifier.testTag(RubricListScreenTags.LOADING))
                }
            }

            RubricListUiState.LoadFailed -> {
                CenteredBox(innerPadding) {
                    Text(
                        text = stringResource(Res.string.rubric_list_load_failed),
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(RubricListScreenTags.LOAD_FAILED),
                    )
                }
            }

            is RubricListUiState.Content -> {
                if (state.rubrics.isEmpty()) {
                    CenteredBox(innerPadding) {
                        Text(
                            text = stringResource(Res.string.rubric_list_empty),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag(RubricListScreenTags.EMPTY),
                        )
                    }
                } else {
                    LazyColumn(contentPadding = innerPadding, modifier = Modifier.fillMaxSize()) {
                        items(state.rubrics, key = { it.id }) { rubric ->
                            RubricListItem(
                                rubric = rubric,
                                onOpen = { onOpen(rubric.id) },
                                onDelete = { pendingDeleteId = rubric.id },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    val pendingDelete = (state as? RubricListUiState.Content)?.rubrics?.firstOrNull { it.id == pendingDeleteId }
    if (pendingDelete != null) {
        DeleteRubricDialog(
            title = pendingDelete.title,
            onConfirm = {
                pendingDeleteId = null
                onDelete(pendingDelete.id)
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
}

@Composable
private fun CenteredBox(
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
private fun RubricListItem(
    rubric: RubricSummary,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(rubric.title) },
        supportingContent = { Text(stringResource(Res.string.rubric_question_count, rubric.questionCount)) },
        trailingContent = {
            IconButton(onClick = onDelete, modifier = Modifier.testTag(RubricListScreenTags.delete(rubric.id))) {
                Icon(
                    imageVector = VcmanIcons.Delete,
                    contentDescription = stringResource(Res.string.rubric_delete, rubric.title),
                )
            }
        },
        modifier =
            Modifier
                .clickable(onClick = onOpen)
                .testTag(RubricListScreenTags.item(rubric.id)),
    )
}

@Composable
private fun DeleteRubricDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.rubric_delete_confirm_title)) },
        text = { Text(stringResource(Res.string.rubric_delete_confirm_text, title)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag(RubricListScreenTags.DELETE_CONFIRM)) {
                Text(stringResource(Res.string.rubric_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(RubricListScreenTags.DELETE_CANCEL)) {
                Text(stringResource(Res.string.rubric_cancel))
            }
        },
        modifier = Modifier.testTag(RubricListScreenTags.DELETE_DIALOG),
    )
}

@Composable
@Preview
private fun RubricListScreenPreview() {
    MaterialTheme {
        RubricListScreen(
            state =
                RubricListUiState.Content(
                    listOf(RubricSummary(id = "demo", title = "Demo", questionCount = 3, updatedAtEpochMillis = 0L)),
                ),
            onBack = {},
            onCreate = {},
            onOpen = {},
            onDelete = {},
        )
    }
}
