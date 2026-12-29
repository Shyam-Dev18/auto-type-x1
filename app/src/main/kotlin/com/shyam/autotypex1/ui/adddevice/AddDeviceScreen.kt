package com.shyam.autotypex1.ui.adddevice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.bluetooth.BluetoothDeviceInfo
import com.shyam.autotypex1.bluetooth.ConnectionState
import com.shyam.autotypex1.ui.components.AppBarTitle
import kotlinx.coroutines.flow.Flow

/**
 * Displays paired and discovered Bluetooth devices, scan controls, and pinned pairing/connection status.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDeviceScreen(
    uiState: AddDeviceUiState,
    navigateHomeEvents: Flow<Unit>,
    onScreenOpened: () -> Unit,
    onScreenClosed: () -> Unit,
    onBackClick: () -> Unit,
    onScanClick: () -> Unit,
    onMakeVisibleClick: () -> Unit,
    onDeviceClick: (BluetoothDeviceInfo) -> Unit,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit,
    onBusyNoticeShown: () -> Unit,
    onConnectedNavigateHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(Unit) {
        onScreenOpened()
        onDispose {
            onScreenClosed()
        }
    }

    LaunchedEffect(navigateHomeEvents) {
        navigateHomeEvents.collect {
            onConnectedNavigateHome()
        }
    }

    LaunchedEffect(uiState.busyNotice) {
        val notice = uiState.busyNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(notice)
        onBusyNoticeShown()
    }

    val activeDeviceAddress = when (val state = uiState.connectionState) {
        is ConnectionState.Pairing -> state.device.address
        is ConnectionState.Connecting -> state.device.address
        else -> null
    }
    val connectedDeviceAddress = (uiState.connectionState as? ConnectionState.Connected)?.device?.address

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = { AppBarTitle(text = stringResource(R.string.add_device_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    }
                )
                if (uiState.isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onScanClick,
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                if (uiState.isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = stringResource(R.string.action_stop_scan))
                } else {
                    Text(text = stringResource(R.string.action_scan))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PinnedStatusArea(
                connectionState = uiState.connectionState,
                showLocationHint = uiState.showLocationHint,
                onRetryClick = onRetryClick,
                onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    DiscoverableHintCard(onMakeVisibleClick = onMakeVisibleClick)
                }

                if (uiState.devices.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.add_device_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                } else {
                    items(
                        items = uiState.devices,
                        key = { it.address }
                    ) { device ->
                        DeviceRowCard(
                            device = device,
                            isConnected = device.address == connectedDeviceAddress,
                            isConnecting = device.address == activeDeviceAddress,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedStatusArea(
    connectionState: ConnectionState,
    showLocationHint: Boolean,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit
) {
    val hasStatus = connectionState is ConnectionState.Preparing ||
        connectionState is ConnectionState.Disconnecting ||
        connectionState is ConnectionState.Pairing ||
        connectionState is ConnectionState.Connecting ||
        connectionState is ConnectionState.Failed ||
        showLocationHint

    if (!hasStatus) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (connectionState) {
            ConnectionState.Preparing -> {
                StatusBanner(
                    title = stringResource(R.string.status_preparing),
                    subtitle = null,
                    showProgress = true
                )
            }
            ConnectionState.Disconnecting -> {
                StatusBanner(
                    title = stringResource(R.string.status_disconnecting),
                    subtitle = null,
                    showProgress = true
                )
            }
            is ConnectionState.Pairing -> {
                StatusBanner(
                    title = stringResource(R.string.add_device_pairing_status, connectionState.device.name),
                    subtitle = stringResource(R.string.add_device_pairing_confirm_hint),
                    showProgress = true
                )
            }
            is ConnectionState.Connecting -> {
                StatusBanner(
                    title = stringResource(R.string.add_device_connecting_status, connectionState.device.name),
                    subtitle = null,
                    showProgress = true
                )
            }
            is ConnectionState.Failed -> {
                FailureBanner(
                    state = connectionState,
                    onRetryClick = onRetryClick,
                    onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick
                )
            }
            else -> Unit
        }

        if (showLocationHint) {
            StatusBanner(
                title = stringResource(R.string.add_device_location_needed),
                subtitle = null,
                showProgress = false
            )
        }
    }
}

@Composable
private fun StatusBanner(
    title: String,
    subtitle: String?,
    showProgress: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverableHintCard(onMakeVisibleClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.add_device_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onMakeVisibleClick,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(text = stringResource(R.string.action_make_phone_visible))
            }
        }
    }
}

@Composable
private fun FailureBanner(
    state: ConnectionState.Failed,
    onRetryClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = when {
                    state.isHidUnsupported -> stringResource(R.string.hid_unsupported_title)
                    state.isHidInitializationFailure ->
                        stringResource(R.string.hid_initialization_failed_title)
                    else -> state.reason
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (state.isHidUnsupported) {
                Text(
                    text = stringResource(R.string.hid_unsupported_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            } else if (state.isHidInitializationFailure) {
                Text(
                    text = stringResource(R.string.hid_initialization_failed_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Button(onClick = onRetryClick) {
                    Text(text = stringResource(R.string.action_retry))
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRetryClick) {
                        Text(text = stringResource(R.string.action_retry))
                    }
                    if (state.isPairedDeviceFailure) {
                        TextButton(onClick = onOpenBluetoothSettingsClick) {
                            Text(
                                text = stringResource(R.string.action_bluetooth_settings),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: BluetoothDeviceInfo,
    isConnected: Boolean,
    isConnecting: Boolean,
    onClick: () -> Unit
) {
    val subtitleParts = buildList {
        add(stringResource(device.deviceType.labelRes))
        add(device.address)
        if (device.isPaired) {
            add(stringResource(R.string.add_device_paired_label))
        }
        if (isConnected) {
            add(stringResource(R.string.recent_status_connected))
        }
    }
    val subtitle = subtitleParts.joinToString(" • ")

    Card(
        onClick = onClick,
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
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(device.deviceType.iconRes),
                contentDescription = stringResource(device.deviceType.labelRes),
                tint = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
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
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isConnecting) {
                Spacer(modifier = Modifier.width(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }
    }
}
