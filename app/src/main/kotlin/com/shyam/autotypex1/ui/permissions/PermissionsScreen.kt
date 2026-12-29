package com.shyam.autotypex1.ui.permissions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shyam.autotypex1.R
import com.shyam.autotypex1.permissions.AppPermission
import com.shyam.autotypex1.permissions.PermissionItem

/**
 * Displays required Bluetooth and optional notification permissions with their grant status.
 */
@Composable
fun PermissionsScreen(
    uiState: PermissionsUiState,
    onGrantPermissionsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bluetoothItems = uiState.items.filter { it.permission.isBlocking }
    val notificationItems = uiState.items.filterNot { it.permission.isBlocking }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.permissions_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            if (bluetoothItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                PermissionSectionHeader(text = stringResource(R.string.permissions_section_bluetooth))
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    bluetoothItems.forEach { item ->
                        PermissionCard(item = item)
                    }
                }
            }

            if (notificationItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                PermissionSectionHeader(text = stringResource(R.string.permissions_section_notifications))
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    notificationItems.forEach { item ->
                        PermissionCard(item = item)
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            val buttonLabel = if (uiState.shouldOpenSettings) {
                stringResource(R.string.action_open_app_settings)
            } else {
                stringResource(R.string.action_grant_permissions)
            }

            Button(
                onClick = if (uiState.shouldOpenSettings) onOpenSettingsClick else onGrantPermissionsClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun PermissionSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PermissionCard(item: PermissionItem) {
    val (titleRes, rationaleRes) = permissionStrings(item.permission)
    val statusText = when {
        item.isGranted -> stringResource(R.string.permission_status_granted)
        item.permission.isBlocking -> stringResource(R.string.permission_status_required)
        else -> stringResource(R.string.permission_status_optional)
    }

    Card(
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
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(
                    id = if (item.isGranted) R.drawable.ic_check_circle else R.drawable.ic_radio_unchecked
                ),
                contentDescription = stringResource(
                    id = if (item.isGranted) R.string.cd_permission_granted else R.string.cd_permission_missing
                ),
                tint = if (item.isGranted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.isGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(rationaleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun permissionStrings(permission: AppPermission): Pair<Int, Int> {
    return when (permission) {
        AppPermission.BLUETOOTH_SCAN ->
            R.string.permission_bluetooth_scan_title to R.string.permission_bluetooth_scan_rationale
        AppPermission.BLUETOOTH_CONNECT ->
            R.string.permission_bluetooth_connect_title to R.string.permission_bluetooth_connect_rationale
        AppPermission.BLUETOOTH_ADVERTISE ->
            R.string.permission_bluetooth_advertise_title to R.string.permission_bluetooth_advertise_rationale
        AppPermission.POST_NOTIFICATIONS ->
            R.string.permission_notifications_title to R.string.permission_notifications_rationale
    }
}
