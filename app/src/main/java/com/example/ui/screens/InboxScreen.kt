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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DestinationType
import com.example.data.model.ForwardRule
import com.example.data.model.SmsMessageItem
import com.example.domain.RulesEngine
import com.example.ui.InboxFilter
import com.example.ui.components.CompactBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatFullTimestamp
import com.example.ui.components.formatRelativeOrShortTime
import com.example.ui.permissions.SmsPermissionStatus
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InboxScreen(
    messages: List<SmsMessageItem>,
    isLoading: Boolean,
    searchQuery: String,
    activeFilter: InboxFilter,
    permissionStatus: SmsPermissionStatus,
    getMatchingRules: (SmsMessageItem) -> List<ForwardRule>,
    onSearchChange: (String) -> Unit,
    onFilterChange: (InboxFilter) -> Unit,
    onCreateRuleFromSender: (String) -> Unit,
    onForwardNow: (SmsMessageItem, DestinationType, String, String, ForwardRule?) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMessage by remember { mutableStateOf<SmsMessageItem?>(null) }

    val enrichedMessages = remember(messages, searchQuery, activeFilter) {
        messages.map { msg -> msg to getMatchingRules(msg) }
            .filter { (msg, matches) ->
                val passesFilter = when (activeFilter) {
                    InboxFilter.ALL -> true
                    InboxFilter.MATCHED -> matches.isNotEmpty()
                    InboxFilter.UNMATCHED -> matches.isEmpty()
                }
                val q = searchQuery.trim()
                val passesSearch = q.isEmpty() ||
                    msg.address.contains(q, ignoreCase = true) ||
                    msg.body.contains(q, ignoreCase = true)
                passesFilter && passesSearch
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
            if (!permissionStatus.readSms) {
                item(key = "inbox_permission_hero") {
                    PermissionHeroBanner(
                        permissionStatus = permissionStatus,
                        onGrantClick = onRequestPermissions,
                        onOpenSettings = onOpenSettings
                    )
                }
                return@LazyColumn
            }

            item(key = "inbox_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search sender or message text") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_search_clear)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inbox_search_input")
                )
            }

            item(key = "inbox_filters") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InboxFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("inbox_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (isLoading) {
                item(key = "inbox_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (enrichedMessages.isEmpty()) {
                item(key = "inbox_empty") {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Inbox,
                        title = stringResource(R.string.empty_inbox_title),
                        body = if (searchQuery.isNotBlank() || activeFilter != InboxFilter.ALL) {
                            "No SMS messages match the current search or filter."
                        } else {
                            stringResource(R.string.empty_inbox_body)
                        }
                    )
                }
            } else {
                items(enrichedMessages, key = { it.first.id }) { (msg, matches) ->
                    SmsMessageCard(
                        message = msg,
                        matchingRules = matches,
                        onClick = { selectedMessage = msg }
                    )
                }
            }
        }
    }

    selectedMessage?.let { msg ->
        val matches = remember(msg) { getMatchingRules(msg) }
        SmsDetailSheet(
            message = msg,
            matchingRules = matches,
            onDismiss = { selectedMessage = null },
            onCreateRuleFromSender = {
                selectedMessage = null
                onCreateRuleFromSender(msg.address)
            },
            onForwardNow = { destType, dest, rule ->
                val template = rule?.messageTemplate ?: ForwardRule.DEFAULT_TEMPLATE
                onForwardNow(msg, destType, dest, template, rule)
                selectedMessage = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmsMessageCard(
    message: SmsMessageItem,
    matchingRules: List<ForwardRule>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("sms_item_${message.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (matchingRules.isNotEmpty()) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.address,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatRelativeOrShortTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (matchingRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matchingRules.take(3).forEach { rule ->
                        CompactBadge(
                            text = "Matches: ${rule.name}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            useMono = false
                        )
                    }
                    if (matchingRules.size > 3) {
                        CompactBadge(
                            text = "+${matchingRules.size - 3}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmsDetailSheet(
    message: SmsMessageItem,
    matchingRules: List<ForwardRule>,
    onDismiss: () -> Unit,
    onCreateRuleFromSender: () -> Unit,
    onForwardNow: (DestinationType, String, ForwardRule?) -> Unit
) {
    var customDest by remember { mutableStateOf("") }
    var destError by remember { mutableStateOf<String?>(null) }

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
                text = message.address,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily)
            )
            Text(
                text = formatFullTimestamp(message.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }

            OutlinedButton(
                onClick = onCreateRuleFromSender,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_rule_from_sms_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Rule, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Auto-Forward Rule from Sender")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (matchingRules.isNotEmpty()) {
                Text(
                    text = "Quick Forward via Matching Rule",
                    style = MaterialTheme.typography.titleSmall
                )
                matchingRules.forEach { rule ->
                    Button(
                        onClick = { onForwardNow(rule.parsedDestinationType, rule.destination, rule) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${rule.name} → ${rule.destination}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Text(
                text = "Forward Manually to Phone Number",
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedTextField(
                value = customDest,
                onValueChange = {
                    customDest = it
                    destError = null
                },
                label = { Text("Destination Phone Number") },
                placeholder = { Text("+15559876543") },
                singleLine = true,
                isError = destError != null,
                supportingText = destError?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_forward_dest_input")
            )
            Button(
                onClick = {
                    if (!RulesEngine.isValidPhoneDestination(customDest)) {
                        destError = "Enter a valid phone number"
                    } else {
                        onForwardNow(DestinationType.SMS, customDest.trim(), null)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_forward_send_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Forward Now")
            }
        }
    }
}
