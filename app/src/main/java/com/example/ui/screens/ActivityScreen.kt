package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ForwardLog
import com.example.data.model.ForwardStatus
import com.example.ui.LogFilter
import com.example.ui.components.CompactBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatFullTimestamp
import com.example.ui.components.formatRelativeOrShortTime
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusFailedRed
import com.example.ui.theme.StatusPausedAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    logs: List<ForwardLog>,
    activeFilter: LogFilter,
    onFilterChange: (LogFilter) -> Unit,
    onRetryLog: (ForwardLog) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedLog by remember { mutableStateOf<ForwardLog?>(null) }

    val filteredLogs = remember(logs, activeFilter) {
        logs.filter { log ->
            when (activeFilter) {
                LogFilter.ALL -> true
                LogFilter.SENT -> log.parsedStatus == ForwardStatus.SENT
                LogFilter.FAILED -> log.parsedStatus == ForwardStatus.FAILED
                LogFilter.SKIPPED -> log.parsedStatus == ForwardStatus.SKIPPED
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "log_filters") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item(key = "logs_empty") {
                    EmptyStatePanel(
                        icon = Icons.Outlined.History,
                        title = stringResource(R.string.empty_activity_title),
                        body = if (activeFilter != LogFilter.ALL) {
                            "No ${activeFilter.label.lowercase()} forwarding events recorded yet."
                        } else {
                            stringResource(R.string.empty_activity_body)
                        }
                    )
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    ActivityLogCard(
                        log = log,
                        onClick = { selectedLog = log },
                        onRetry = { onRetryLog(log) }
                    )
                }
            }
        }
    }

    selectedLog?.let { log ->
        LogDetailSheet(
            log = log,
            onDismiss = { selectedLog = null },
            onRetry = {
                onRetryLog(log)
                selectedLog = null
            }
        )
    }
}

@Composable
private fun ActivityLogCard(
    log: ForwardLog,
    onClick: () -> Unit,
    onRetry: () -> Unit
) {
    val (statusColor, statusIcon) = when (log.parsedStatus) {
        ForwardStatus.SENT -> StatusActiveGreen to Icons.Outlined.CheckCircle
        ForwardStatus.FAILED -> StatusFailedRed to Icons.Outlined.ErrorOutline
        ForwardStatus.SKIPPED -> StatusPausedAmber to Icons.Outlined.Block
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("log_card_${log.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = log.parsedStatus.label,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = log.ruleName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CompactBadge(
                    text = if (log.isManual) "MANUAL" else log.parsedStatus.label.uppercase(),
                    containerColor = statusColor.copy(alpha = 0.14f),
                    contentColor = statusColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = log.sender,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = log.destination,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = log.formattedBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatRelativeOrShortTime(log.timestamp)}${if (log.detail.isNotBlank()) " · ${log.detail}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (log.parsedStatus == ForwardStatus.FAILED) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("retry_log_${log.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogDetailSheet(
    log: ForwardLog,
    onDismiss: () -> Unit,
    onRetry: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = log.ruleName,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${log.parsedStatus.label} · ${formatFullTimestamp(log.timestamp)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            DetailBlock(label = "Route", value = "${log.sender} → ${log.destination} (${log.parsedDestinationType.label})")
            if (log.detail.isNotBlank()) {
                DetailBlock(label = "Status Detail", value = log.detail)
            }
            DetailBlock(label = "Original SMS", value = log.originalBody)
            DetailBlock(label = "Forwarded Payload", value = log.formattedBody)

            if (log.parsedStatus == ForwardStatus.FAILED) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry Forward")
                }
            }
        }
    }
}

@Composable
private fun DetailBlock(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
