package com.shyam.autotypex1.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.ui.theme.LocalAppStatusColors

/**
 * Main landing screen with fixed home controls and a scrollable saved-device list.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onBluetoothIconClick: () -> Unit,
    onAddDeviceClick: () -> Unit,
    onScriptsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onReconnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit,
    onRecentDeviceClick: (RecentDeviceUiItem) -> Unit,
    onRequestDeleteRecentDevice: (RecentDeviceUiItem) -> Unit,
    onConfirmDeleteRecentDevice: () -> Unit,
    onDismissDeleteRecentDevice: () -> Unit,
    onConfirmSwitchDevice: () -> Unit,
    onDismissSwitchDevice: () -> Unit,
    onBusyNoticeShown: () -> Unit,
    onStartTypingClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = uiState.connectionState is ConnectionState.Connected
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.busyNotice) {
        val notice = uiState.busyNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        onBusyNoticeShown()
    }

    uiState.pendingDeleteDevice?.let { device ->
        AlertDialog(
            onDismissRequest = onDismissDeleteRecentDevice,
            title = { Text(text = stringResource(R.string.dialog_delete_device_title)) },
            text = { Text(text = stringResource(R.string.dialog_delete_device_message, device.name)) },
            confirmButton = {
                TextButton(onClick = onConfirmDeleteRecentDevice) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteRecentDevice) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    uiState.pendingSwitchDevice?.let { device ->
        AlertDialog(
            onDismissRequest = onDismissSwitchDevice,
            title = { Text(text = stringResource(R.string.dialog_switch_device_title)) },
            text = { Text(text = stringResource(R.string.dialog_switch_device_message, device.name)) },
            confirmButton = {
                TextButton(onClick = onConfirmSwitchDevice) {
                    Text(text = stringResource(R.string.action_switch))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSwitchDevice) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeTopSection(
                    uiState = uiState,
                    isConnected = isConnected,
                    onBluetoothIconClick = onBluetoothIconClick,
                    onSettingsClick = onSettingsClick,
                    onDisconnectClick = onDisconnectClick,
                    onReconnectClick = onReconnectClick,
                    onRetryClick = onRetryClick,
                    onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick,
                    onAddDeviceClick = onAddDeviceClick,
                    onScriptsClick = onScriptsClick,
                    onStartTypingClick = onStartTypingClick
                )
                Text(
                    text = stringResource(R.string.home_recent_devices_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.recentDevices.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.home_recent_devices_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = uiState.recentDevices,
                        key = { it.address }
                    ) { device ->
                        RecentDeviceCard(
                            device = device,
                            onClick = { onRecentDeviceClick(device) },
                            onDeleteClick = { onRequestDeleteRecentDevice(device) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopSection(
    uiState: HomeUiState,
    isConnected: Boolean,
    onBluetoothIconClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onReconnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit,
    onAddDeviceClick: () -> Unit,
    onScriptsClick: () -> Unit,
    onStartTypingClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HomeHeader(
            isBluetoothEnabled = uiState.isBluetoothEnabled,
            onBluetoothIconClick = onBluetoothIconClick,
            onSettingsClick = onSettingsClick
        )

        ConnectionStatusCard(
            connectionState = uiState.connectionState,
            isBluetoothEnabled = uiState.isBluetoothEnabled,
            reconnectTarget = uiState.reconnectTarget,
            onDisconnectClick = onDisconnectClick,
            onReconnectClick = onReconnectClick,
            onRetryClick = onRetryClick,
            onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ActionTileCard(
                iconRes = R.drawable.ic_add,
                title = stringResource(R.string.home_add_device_title),
                subtitle = stringResource(R.string.home_add_device_subtitle),
                onClick = onAddDeviceClick,
                modifier = Modifier.weight(1f)
            )
            val scriptsSubtitle = when {
                uiState.isScriptsLoading -> stringResource(R.string.home_scripts_loading)
                uiState.selectedScriptTitle != null -> uiState.selectedScriptTitle
                else -> stringResource(R.string.home_scripts_subtitle)
            }
            ActionTileCard(
                iconRes = R.drawable.ic_code,
                title = stringResource(R.string.home_scripts_title),
                subtitle = scriptsSubtitle,
                onClick = onScriptsClick,
                modifier = Modifier.weight(1f)
            )
        }

        TypingSessionCard(
            isConnected = isConnected,
            onStartTypingClick = onStartTypingClick
        )
    }
}

@Composable
private fun HomeHeader(
    isBluetoothEnabled: Boolean,
    onBluetoothIconClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_title_header),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val statusColors = LocalAppStatusColors.current
            FilledTonalIconButton(
                onClick = onBluetoothIconClick,
                colors = if (isBluetoothEnabled) {
                    IconButtonDefaults.filledTonalIconButtonColors()
                } else {
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = statusColors.warningContainer,
                        contentColor = statusColors.onWarningContainer
                    )
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (isBluetoothEnabled) R.drawable.ic_bluetooth else R.drawable.ic_bluetooth_off
                    ),
                    contentDescription = stringResource(
                        if (isBluetoothEnabled) R.string.cd_bluetooth_on else R.string.cd_bluetooth_off
                    )
                )
            }

            FilledTonalIconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.cd_settings)
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: ConnectionState,
    isBluetoothEnabled: Boolean,
    reconnectTarget: ReconnectTarget?,
    onDisconnectClick: () -> Unit,
    onReconnectClick: () -> Unit,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit
) {
    val connectedDevice = (connectionState as? ConnectionState.Connected)?.device
    val connectingDevice = when (connectionState) {
        is ConnectionState.Connecting -> connectionState.device
        is ConnectionState.Pairing -> connectionState.device
        else -> null
    }
    val statusText = when (connectionState) {
        ConnectionState.BluetoothOff,
        ConnectionState.Preparing,
        ConnectionState.Ready,
        ConnectionState.Disconnecting -> stringResource(R.string.connection_status_not_connected)
        is ConnectionState.Pairing -> stringResource(
            R.string.connection_status_connecting_to,
            connectionState.device.name
        )
        is ConnectionState.Connecting -> stringResource(
            R.string.connection_status_connecting_to,
            connectionState.device.name
        )
        is ConnectionState.Connected -> stringResource(
            R.string.connection_status_connected_to,
            connectionState.device.name
        )
        is ConnectionState.Failed -> when {
            connectionState.isHidUnsupported -> stringResource(R.string.hid_unsupported_title)
            connectionState.isHidInitializationFailure ->
                stringResource(R.string.hid_initialization_failed_title)
            else -> connectionState.reason
        }
    }

    val isConnected = connectedDevice != null
    val failedState = connectionState as? ConnectionState.Failed
    val isFailure = failedState != null
    val canShowReconnect = !isConnected &&
        connectingDevice == null &&
        !isFailure &&
        isBluetoothEnabled &&
        reconnectTarget != null

    val statusColors = LocalAppStatusColors.current
    val showAmberDisconnected = !isConnected && connectingDevice == null && !isFailure

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = if (isFailure) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (isFailure) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isConnected -> MaterialTheme.colorScheme.primaryContainer
                                    showAmberDisconnected -> statusColors.warningContainer
                                    isFailure -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                when {
                                    connectedDevice != null -> connectedDevice.deviceType.iconRes
                                    connectingDevice != null -> connectingDevice.deviceType.iconRes
                                    !isBluetoothEnabled -> R.drawable.ic_bluetooth_off
                                    else -> R.drawable.ic_link_off
                                }
                            ),
                            contentDescription = stringResource(R.string.cd_connection_status),
                            tint = when {
                                isConnected -> MaterialTheme.colorScheme.tertiary
                                showAmberDisconnected -> statusColors.onWarningContainer
                                isFailure -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isFailure) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val detailText = when {
                            connectedDevice != null ->
                                "${stringResource(connectedDevice.deviceType.labelRes)} • ${connectedDevice.address}"
                            connectingDevice != null ->
                                "${stringResource(connectingDevice.deviceType.labelRes)} • ${connectingDevice.address}"
                            failedState?.isHidUnsupported == true ->
                                stringResource(R.string.hid_unsupported_description)
                            failedState?.isHidInitializationFailure == true ->
                                stringResource(R.string.hid_initialization_failed_description)
                            failedState != null -> stringResource(R.string.connection_status_retry_hint)
                            !isBluetoothEnabled -> stringResource(R.string.status_bluetooth_off)
                            else -> stringResource(R.string.connection_status_ready)
                        }
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(
                    modifier = Modifier.width(112.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    when {
                        isConnected -> {
                            OutlinedButton(
                                onClick = onDisconnectClick,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_disconnect),
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                            }
                        }
                        canShowReconnect -> {
                            FilledTonalButton(
                                onClick = onReconnectClick,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.action_reconnect),
                                    maxLines = 1
                                )
                            }
                        }
                        failedState != null && !failedState.isHidUnsupported -> {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Button(onClick = onRetryClick) {
                                    Text(text = stringResource(R.string.action_retry), maxLines = 1)
                                }
                                if (failedState.isPairedDeviceFailure) {
                                    TextButton(onClick = onOpenBluetoothSettingsClick) {
                                        Text(
                                            text = stringResource(R.string.action_bluetooth_settings),
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        connectingDevice != null ||
                            connectionState is ConnectionState.Preparing ||
                            connectionState is ConnectionState.Disconnecting -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDeviceCard(
    device: RecentDeviceUiItem,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isConnected = device.status == RecentDeviceStatus.CONNECTED
    val isConnecting = device.status == RecentDeviceStatus.CONNECTING
    val isBluetoothOff = device.status == RecentDeviceStatus.BLUETOOTH_OFF
    val statusLabel = when (device.status) {
        RecentDeviceStatus.CONNECTED -> stringResource(R.string.recent_status_connected)
        RecentDeviceStatus.CONNECTING -> stringResource(R.string.recent_status_connecting)
        RecentDeviceStatus.TAP_TO_CONNECT -> stringResource(R.string.recent_status_tap_to_connect)
        RecentDeviceStatus.BLUETOOTH_OFF -> stringResource(R.string.status_bluetooth_off)
    }

    Card(
        onClick = onClick,
        enabled = !isBluetoothOff,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(device.deviceType.iconRes),
                contentDescription = stringResource(device.deviceType.labelRes),
                tint = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${stringResource(device.deviceType.labelRes)} • ${device.address} • $statusLabel",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.cd_remove_recent_device),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ActionTileCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 112.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TypingSessionCard(
    isConnected: Boolean,
    onStartTypingClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_keyboard),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_typing_session_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            if (isConnected) {
                                R.string.home_typing_session_subtitle_connected
                            } else {
                                R.string.home_typing_session_subtitle_disconnected
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onStartTypingClick,
                enabled = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(text = stringResource(R.string.action_start_typing))
            }
        }
    }
}
