package com.shyam.autotypex1.ui.typing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.core.typing.ElapsedTimeFormatter
import com.shyam.autotypex1.core.typing.TypingState
import com.shyam.autotypex1.ui.components.AppBarTitle

/**
 * Displays the connected device, selected script preview, and live typing controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypingSessionScreen(
    uiState: TypingSessionUiState,
    onBackClick: () -> Unit,
    onStartClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onRestartClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { AppBarTitle(text = stringResource(R.string.typing_session_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val statusDevice = when (val state = uiState.connectionState) {
            is ConnectionState.Connected -> state.device
            is ConnectionState.Connecting -> state.device
            is ConnectionState.Pairing -> state.device
            else -> null
        }
        val deviceText = when (val state = uiState.connectionState) {
            is ConnectionState.Connected -> state.device.name
            is ConnectionState.Connecting -> stringResource(R.string.connection_status_connecting)
            is ConnectionState.Failed -> when {
                state.isHidUnsupported -> stringResource(R.string.hid_unsupported_title)
                state.isHidInitializationFailure ->
                    stringResource(R.string.hid_initialization_failed_title)
                else -> stringResource(R.string.connection_status_not_connected)
            }
            else -> stringResource(R.string.connection_status_not_connected)
        }
        val deviceDetail = when {
            (uiState.connectionState as? ConnectionState.Failed)?.isHidUnsupported == true ->
                stringResource(R.string.hid_unsupported_description)
            (uiState.connectionState as? ConnectionState.Failed)?.isHidInitializationFailure == true ->
                stringResource(R.string.hid_initialization_failed_description)
            statusDevice != null -> stringResource(statusDevice.deviceType.labelRes)
            else -> stringResource(R.string.connection_status_ready)
        }

        val missingMessage = when {
            !uiState.isConnected && uiState.selectedScript == null ->
                stringResource(R.string.typing_session_missing_both)
            !uiState.isConnected ->
                stringResource(R.string.typing_session_missing_device)
            uiState.selectedScript == null ->
                stringResource(R.string.typing_session_missing_script)
            else -> null
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isCompact = maxHeight < 560.dp
            Column(
                modifier = if (isCompact) {
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                },
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(
                                    statusDevice?.deviceType?.iconRes ?: R.drawable.ic_link_off
                                ),
                                contentDescription = stringResource(R.string.cd_connection_status),
                                tint = if (uiState.isConnected) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.typing_session_device_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = deviceText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = deviceDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isCompact) {
                                Modifier.height(220.dp)
                            } else {
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 220.dp)
                            }
                        ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.typing_session_script_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.selectedScript?.title
                            ?: stringResource(R.string.home_scripts_subtitle),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.selectedScript != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        KaraokeScriptText(
                            scriptContent = uiState.selectedScript.content,
                            typingState = uiState.typingState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }

            if (uiState.unsupportedReport.hasUnsupported) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            .heightIn(max = 96.dp)
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }

            TypingProgressSection(
                typingState = uiState.typingState,
                isConnected = uiState.isConnected,
                canResume = uiState.canResume
            )

            if (missingMessage != null) {
                Text(
                    text = missingMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            TypingControlsRow(
                canStart = uiState.canStart,
                isConnected = uiState.isConnected,
                canResume = uiState.canResume,
                typingState = uiState.typingState,
                onStartClick = onStartClick,
                onPauseClick = onPauseClick,
                onResumeClick = onResumeClick,
                onRestartClick = onRestartClick,
                onStopClick = onStopClick
            )
            }
        }
    }
}

@Composable
private fun TypingProgressSection(
    typingState: TypingState,
    isConnected: Boolean,
    canResume: Boolean
) {
    val statusText = when (typingState) {
        TypingState.Idle -> null
        is TypingState.Starting -> stringResource(R.string.typing_status_starting)
        is TypingState.Typing -> stringResource(R.string.typing_status_typing)
        is TypingState.Paused -> if (typingState.linkLost) {
            stringResource(R.string.typing_status_paused_link_lost)
        } else {
            stringResource(R.string.typing_status_paused)
        }
        is TypingState.Completed -> stringResource(R.string.typing_status_completed)
        is TypingState.Stopped -> stringResource(R.string.typing_status_stopped)
        is TypingState.Interrupted -> typingState.reason
    }

    val progressInfo: Triple<Int, Int, Long>? = when (typingState) {
        TypingState.Idle -> null
        is TypingState.Starting -> Triple(typingState.committed, typingState.total, typingState.elapsedMillis)
        is TypingState.Typing -> Triple(typingState.committed, typingState.total, typingState.elapsedMillis)
        is TypingState.Paused -> Triple(typingState.committed, typingState.total, typingState.elapsedMillis)
        is TypingState.Completed -> Triple(typingState.total, typingState.total, typingState.elapsedMillis)
        is TypingState.Stopped -> Triple(typingState.committed, typingState.total, typingState.elapsedMillis)
        is TypingState.Interrupted -> Triple(typingState.committed, typingState.total, typingState.elapsedMillis)
    }

    if (statusText == null && progressInfo == null) return

    val isWarningState = typingState is TypingState.Interrupted ||
        (typingState is TypingState.Paused && typingState.linkLost)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = if (isWarningState) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (isWarningState) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (statusText != null) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isWarningState) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
            if (progressInfo != null && progressInfo.second > 0) {
                val (sent, total, elapsedMillis) = progressInfo
                LinearProgressIndicator(
                    progress = { sent.toFloat() / total.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(
                        R.string.typing_progress,
                        sent,
                        total,
                        ElapsedTimeFormatter.format(elapsedMillis)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.typing_local_acceptance_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isWarningState) {
                Text(
                    text = if (isConnected && !canResume) {
                        stringResource(R.string.typing_different_device_restart_only)
                    } else {
                        stringResource(R.string.typing_resume_warning)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun TypingControlsRow(
    canStart: Boolean,
    isConnected: Boolean,
    canResume: Boolean,
    typingState: TypingState,
    onStartClick: () -> Unit,
    onPauseClick: () -> Unit,
    onResumeClick: () -> Unit,
    onRestartClick: () -> Unit,
    onStopClick: () -> Unit
) {
    when (typingState) {
        TypingState.Idle,
        is TypingState.Completed,
        is TypingState.Stopped -> {
            Button(
                onClick = onStartClick,
                enabled = canStart,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(text = stringResource(R.string.action_start))
            }
        }
        is TypingState.Starting,
        is TypingState.Typing -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onPauseClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = stringResource(R.string.action_pause))
                }
                Button(
                    onClick = onStopClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(text = stringResource(R.string.action_stop))
                }
            }
        }
        is TypingState.Paused,
        is TypingState.Interrupted -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canResume) {
                    Button(
                        onClick = onResumeClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = stringResource(R.string.action_resume))
                    }
                    OutlinedButton(
                        onClick = onRestartClick,
                        enabled = isConnected,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = stringResource(R.string.action_restart))
                    }
                } else {
                    Button(
                        onClick = onRestartClick,
                        enabled = isConnected,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = stringResource(R.string.action_restart))
                    }
                    OutlinedButton(
                        onClick = onStopClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(text = stringResource(R.string.action_stop))
                    }
                }
            }
        }
    }
}
