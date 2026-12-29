package com.shyam.autotypex1.ui.scripts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.core.validation.InputValidation
import com.shyam.autotypex1.ui.components.AppBarTitle

/**
 * Screen for creating or editing a script using [TextFieldState] and cache-file draft persistence.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditScriptScreen(
    scriptId: Long?,
    uiState: AddEditScriptUiState,
    onLoad: (Long?) -> Unit,
    onDraftChanged: (title: String, content: String) -> Unit,
    onClearDraft: () -> Unit,
    onSaveClick: (title: String, content: String) -> Unit,
    onBackConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(scriptId) {
        onLoad(scriptId)
    }

    if (uiState.isLoading) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        AppBarTitle(
                            text = stringResource(
                                if (scriptId == null) R.string.add_script_title else R.string.edit_script_title
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackConfirmed) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val titleState = rememberTextFieldState(initialText = uiState.draftTitle)
    val contentState = rememberTextFieldState(initialText = uiState.draftContent)
    var showDiscardDialog by remember { mutableStateOf(false) }
    var wasPasteTruncated by remember { mutableStateOf(false) }

    LaunchedEffect(titleState, contentState) {
        snapshotFlow {
            titleState.text.toString() to contentState.text.toString()
        }.collect { (title, content) ->
            onDraftChanged(title, content)
        }
    }

    val titleText = titleState.text.toString()
    val contentText = contentState.text.toString()
    val isTitleBlank = titleText.trim().isEmpty()
    val isContentEmpty = contentText.isEmpty()
    val hasUnsavedChanges = titleText != uiState.initialTitle || contentText != uiState.initialContent
    val isAtLimit = contentText.length >= InputValidation.MAX_CONTENT_LENGTH
    val canSave = !isTitleBlank && !isContentEmpty && !uiState.isSaving

    val handleBack: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onClearDraft()
            onBackConfirmed()
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(text = stringResource(R.string.dialog_discard_title)) },
            text = { Text(text = stringResource(R.string.dialog_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onClearDraft()
                        onBackConfirmed()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_discard),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(text = stringResource(R.string.action_keep_editing))
                }
            }
        )
    }

    val titleTransformation = remember {
        InputTransformation {
            val sanitized = InputValidation.sanitizeTitleInput(asCharSequence().toString())
            if (sanitized != asCharSequence().toString()) {
                replace(0, length, sanitized)
            }
        }
    }

    val contentTransformation = remember {
        InputTransformation {
            val result = InputValidation.normalizeAndCapContent(asCharSequence().toString())
            if (result.wasTruncated) {
                wasPasteTruncated = true
            }
            if (result.text != asCharSequence().toString()) {
                replace(0, length, result.text)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    AppBarTitle(
                        text = stringResource(
                            if (scriptId == null) R.string.add_script_title else R.string.edit_script_title
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { onSaveClick(titleText, contentText) },
                        enabled = canSave,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(text = stringResource(R.string.action_save))
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            val isCompact = maxHeight < 420.dp
            val containerModifier = if (isCompact) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            }

            Column(
                modifier = containerModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            OutlinedTextField(
                state = titleState,
                label = { Text(text = stringResource(R.string.script_title_label)) },
                placeholder = { Text(text = stringResource(R.string.script_title_placeholder)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = isTitleBlank,
                supportingText = if (isTitleBlank) {
                    { Text(text = stringResource(R.string.script_title_required_error)) }
                } else {
                    null
                },
                inputTransformation = titleTransformation,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (uiState.unsupportedReport.hasUnsupported) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 96.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = stringResource(
                            R.string.script_unsupported_warning,
                            uiState.unsupportedReport.distinctLabels.joinToString(", "),
                            uiState.unsupportedReport.totalCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }

            OutlinedTextField(
                state = contentState,
                label = { Text(text = stringResource(R.string.script_content_label)) },
                placeholder = { Text(text = stringResource(R.string.script_content_placeholder)) },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                inputTransformation = contentTransformation,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None
                ),
                modifier = if (isCompact) {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val limitMessage = when {
                    wasPasteTruncated -> stringResource(R.string.script_paste_truncated)
                    isAtLimit -> stringResource(R.string.script_limit_reached)
                    else -> null
                }
                if (limitMessage != null) {
                    Text(
                        text = limitMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Box(modifier = Modifier.weight(1f))
                }
                Text(
                    text = stringResource(R.string.script_char_count, contentText.length),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
    }
}
