package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DestinationType
import com.example.data.model.ForwardRule
import com.example.data.model.MatchCondition
import com.example.data.repository.AppSettings
import com.example.ui.components.CompactBadge
import com.example.ui.components.CriteriaTokenRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusDot
import com.example.ui.components.formatRelativeOrShortTime
import com.example.ui.permissions.SmsPermissionStatus
import com.example.ui.theme.HeroNavy
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPausedAmber

@Composable
fun RulesScreen(
    rules: List<ForwardRule>,
    settings: AppSettings,
    forwardedTodayCount: Int,
    permissionStatus: SmsPermissionStatus,
    onToggleMaster: (Boolean) -> Unit,
    onToggleRule: (ForwardRule, Boolean) -> Unit,
    onEditRule: (ForwardRule) -> Unit,
    onDuplicateRule: (ForwardRule) -> Unit,
    onDeleteRule: (ForwardRule) -> Unit,
    onCreateRule: () -> Unit,
    onTestRule: (ForwardRule) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDeleteRule by remember { mutableStateOf<ForwardRule?>(null) }

    val activeRulesCount = remember(rules) { rules.count { it.isEnabled } }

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
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "engine_status") {
                EngineStatusCard(
                    isMasterEnabled = settings.masterForwardingEnabled,
                    activeRulesCount = activeRulesCount,
                    totalRulesCount = rules.size,
                    forwardedToday = forwardedTodayCount,
                    smsReady = permissionStatus.coreSmsGranted,
                    onToggleMaster = onToggleMaster
                )
            }

            item(key = "permission_banner") {
                AnimatedVisibility(visible = !permissionStatus.coreSmsGranted) {
                    PermissionHeroBanner(
                        permissionStatus = permissionStatus,
                        onGrantClick = onRequestPermissions,
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            if (rules.isNotEmpty()) {
                item(key = "rules_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Forwarding Rules",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Priority order",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(rules, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        masterEnabled = settings.masterForwardingEnabled,
                        onToggle = { enabled -> onToggleRule(rule, enabled) },
                        onEdit = { onEditRule(rule) },
                        onDuplicate = { onDuplicateRule(rule) },
                        onTest = { onTestRule(rule) },
                        onDelete = { pendingDeleteRule = rule }
                    )
                }
            } else {
                item(key = "empty_rules") {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Outlined.Rule,
                        title = stringResource(R.string.empty_rules_title),
                        body = stringResource(R.string.empty_rules_body),
                        actionLabel = stringResource(R.string.action_new_rule),
                        actionTestTag = "empty_create_rule_button",
                        onAction = onCreateRule
                    )
                }
            }
        }
    }

    pendingDeleteRule?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            title = { Text("Delete Rule") },
            text = {
                Text("Delete \"${target.name}\"? Future SMS matching this rule will no longer be forwarded.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRule(target)
                        pendingDeleteRule = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_rule_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRule = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun EngineStatusCard(
    isMasterEnabled: Boolean,
    activeRulesCount: Int,
    totalRulesCount: Int,
    forwardedToday: Int,
    smsReady: Boolean,
    onToggleMaster: (Boolean) -> Unit
) {
    val statusColor = when {
        !isMasterEnabled -> StatusPausedAmber
        !smsReady -> StatusPausedAmber
        else -> StatusActiveGreen
    }
    val statusLabel = when {
        !isMasterEnabled -> "Paused"
        !smsReady -> "Permissions Needed"
        activeRulesCount == 0 -> "Idle · No Active Rules"
        else -> "Listening for SMS"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isMasterEnabled && smsReady) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = statusColor)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isMasterEnabled) {
                            "Auto-forwarding engine is armed"
                        } else {
                            "All automatic forwarding is temporarily paused"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isMasterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.testTag("master_forwarding_switch")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricTile(
                    label = "Active Rules",
                    value = "$activeRulesCount / $totalRulesCount",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Sent Today",
                    value = "$forwardedToday",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "SMS Access",
                    value = if (smsReady) "Ready" else "Missing",
                    valueColor = if (smsReady) StatusActiveGreen else StatusPausedAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PermissionHeroBanner(
    permissionStatus: SmsPermissionStatus,
    onGrantClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = HeroNavy),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.relay_onboarding_hero_1797618409081),
                    contentDescription = stringResource(R.string.cd_onboarding_hero),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    HeroNavy.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = Color(0xFF2DD4BF),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.permission_banner_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.permission_banner_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactBadge(
                        text = "RECEIVE",
                        containerColor = if (permissionStatus.receiveSms) {
                            Color(0xFF065F46)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        contentColor = if (permissionStatus.receiveSms) Color(0xFF6EE7B7) else Color(0xFFE2E8F0)
                    )
                    CompactBadge(
                        text = "READ",
                        containerColor = if (permissionStatus.readSms) {
                            Color(0xFF065F46)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        contentColor = if (permissionStatus.readSms) Color(0xFF6EE7B7) else Color(0xFFE2E8F0)
                    )
                    CompactBadge(
                        text = "SEND",
                        containerColor = if (permissionStatus.sendSms) {
                            Color(0xFF065F46)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        contentColor = if (permissionStatus.sendSms) Color(0xFF6EE7B7) else Color(0xFFE2E8F0)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onGrantClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2DD4BF),
                            contentColor = Color(0xFF042F2E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grant_sms_permissions_button")
                    ) {
                        Text(stringResource(R.string.action_grant_permissions))
                    }
                    OutlinedButton(
                        onClick = onOpenSettings,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.testTag("open_app_settings_button")
                    ) {
                        Text("Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCard(
    rule: ForwardRule,
    masterEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val effectivelyActive = masterEnabled && rule.isEnabled

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onEdit)
            .testTag("rule_card_${rule.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (effectivelyActive) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (effectivelyActive) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        CompactBadge(
                            text = rule.parsedCondition.shortLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CompactBadge(
                            text = "P${rule.priority}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(rule.parsedCondition.label)
                            if (rule.stopOnMatch) append(" · Stop on match")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("rule_toggle_${rule.id}")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (rule.parsedCondition == MatchCondition.ALL_MESSAGES) {
                CompactBadge(
                    text = "Matches every incoming SMS",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    useMono = false
                )
            } else {
                CriteriaTokenRow(
                    senders = rule.senderList,
                    keywords = rule.keywordList,
                    excludeKeywords = rule.excludeKeywordList
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Destination route pill
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (rule.parsedDestinationType == DestinationType.WEBHOOK) {
                            Icons.Outlined.Http
                        } else {
                            Icons.Outlined.Sms
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = rule.destination,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (rule.lastTriggeredAt != null) {
                        "${rule.matchCount} forwarded · ${formatRelativeOrShortTime(rule.lastTriggeredAt)}"
                    } else {
                        "${rule.matchCount} forwarded"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTest,
                        modifier = Modifier.testTag("test_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(R.string.cd_test_rules),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("duplicate_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_duplicate_rule),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.cd_edit_rule),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_rule_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_rule),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
