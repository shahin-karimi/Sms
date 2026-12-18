package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.AppSettings
import com.example.ui.components.StatusDot
import com.example.ui.permissions.SmsPermissionStatus
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPausedAmber

@Composable
fun SettingsScreen(
    settings: AppSettings,
    permissionStatus: SmsPermissionStatus,
    onToggleMaster: (Boolean) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onToggleDuplicates: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "engine_settings") {
                SettingsGroupCard(title = "Forwarding Engine") {
                    SettingToggleRow(
                        title = "Auto-forwarding enabled",
                        subtitle = "Master switch to arm or pause all active rules.",
                        checked = settings.masterForwardingEnabled,
                        onCheckedChange = onToggleMaster,
                        testTag = "settings_master_switch"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingToggleRow(
                        title = "Notify on forward",
                        subtitle = "Show an alert whenever an SMS matches a rule and is sent.",
                        checked = settings.notifyOnForward,
                        onCheckedChange = onToggleNotify,
                        testTag = "settings_notify_switch"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingToggleRow(
                        title = "Duplicate guard",
                        subtitle = "Skip identical SMS messages received within 10 seconds.",
                        checked = settings.preventDuplicates,
                        onCheckedChange = onToggleDuplicates,
                        testTag = "settings_duplicate_switch"
                    )
                }
            }

            item(key = "permissions_health") {
                SettingsGroupCard(title = "Permissions Health") {
                    PermissionRow("Receive SMS", "Listen for incoming messages in the background", permissionStatus.receiveSms)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PermissionRow("Read SMS", "Display inbox messages and pick senders for rules", permissionStatus.readSms)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PermissionRow("Send SMS", "Forward matched SMS to destination numbers", permissionStatus.sendSms)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PermissionRow("Notifications", "Optional alerts when rules trigger", permissionStatus.postNotifications)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRequestPermissions,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_grant_permissions_button")
                        ) {
                            Text(stringResource(R.string.action_grant_permissions))
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier.testTag("settings_open_app_settings_button")
                        ) {
                            Text("App Settings")
                        }
                    }
                }
            }

            item(key = "battery_reliability") {
                SettingsGroupCard(title = "Background Reliability") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (permissionStatus.ignoringBatteryOptimizations) {
                                Icons.Outlined.CheckCircle
                            } else {
                                Icons.Outlined.BatteryAlert
                            },
                            contentDescription = null,
                            tint = if (permissionStatus.ignoringBatteryOptimizations) {
                                StatusActiveGreen
                            } else {
                                StatusPausedAmber
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (permissionStatus.ignoringBatteryOptimizations) {
                                    "Unrestricted background usage"
                                } else {
                                    "Battery optimization is active"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Setting RelaySMS to Unrestricted helps Android keep SMS auto-forwarding responsive while asleep.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_battery_button")
                    ) {
                        Text("Open Battery Optimization Settings")
                    }
                }
            }

            item(key = "privacy_card") {
                SettingsGroupCard(title = "Privacy & On-Device Processing") {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "All forwarding rules, SMS inbox reads, and activity logs stay stored strictly on this device. Messages are only transmitted to phone numbers or HTTPS webhooks you explicitly configure in a rule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Built-in loop protection blocks rules from re-forwarding messages sent from their own destination phone number.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(color = if (granted) StatusActiveGreen else StatusPausedAmber)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = if (granted) "Granted" else "Needed",
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) StatusActiveGreen else StatusPausedAmber
        )
    }
}
