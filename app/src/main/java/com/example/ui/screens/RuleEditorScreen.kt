package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DestinationType
import com.example.data.model.ForwardRule
import com.example.data.model.KeywordMatchMode
import com.example.data.model.MatchCondition
import com.example.domain.IncomingSms
import com.example.domain.RulesEngine
import com.example.ui.RuleEditorDraft
import com.example.ui.components.RemovableTokenChip
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorScreen(
    draft: RuleEditorDraft,
    availableInboxSenders: List<String>,
    onUpdateDraft: ((RuleEditorDraft) -> RuleEditorDraft) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)

    var senderInput by remember { mutableStateOf("") }
    var keywordInput by remember { mutableStateOf("") }
    var excludeInput by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(draft.priority != 10 || draft.stopOnMatch) }
    var showSenderPicker by remember { mutableStateOf(false) }

    val showSendersSection = draft.condition != MatchCondition.KEYWORD_ONLY &&
        draft.condition != MatchCondition.ALL_MESSAGES
    val showKeywordsSection = draft.condition != MatchCondition.SENDER_ONLY &&
        draft.condition != MatchCondition.ALL_MESSAGES

    fun addSenderTokens() {
        val tokens = ForwardRule.splitTokens(senderInput)
        if (tokens.isNotEmpty()) {
            onUpdateDraft { current ->
                current.copy(
                    senders = (current.senders + tokens).distinct(),
                    errors = current.errors - "senders" - "criteria"
                )
            }
            senderInput = ""
        }
    }

    fun addKeywordTokens() {
        val tokens = ForwardRule.splitTokens(keywordInput)
        if (tokens.isNotEmpty()) {
            onUpdateDraft { current ->
                current.copy(
                    keywords = (current.keywords + tokens).distinct(),
                    errors = current.errors - "keywords" - "criteria"
                )
            }
            keywordInput = ""
        }
    }

    fun addExcludeTokens() {
        val tokens = ForwardRule.splitTokens(excludeInput)
        if (tokens.isNotEmpty()) {
            onUpdateDraft { current ->
                current.copy(excludeKeywords = (current.excludeKeywords + tokens).distinct())
            }
            excludeInput = ""
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (draft.id == 0L) "New Forwarding Rule" else "Edit Rule",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            // Flush any typed but not-yet-submitted token inputs before saving
                            addSenderTokens()
                            addKeywordTokens()
                            addExcludeTokens()
                            onSave()
                        },
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("save_rule_button")
                    ) {
                        Text(stringResource(R.string.action_save_rule))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Rule Name & Enabled
                EditorSectionCard(title = "Rule Details") {
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { value ->
                            onUpdateDraft { it.copy(name = value, errors = it.errors - "name") }
                        },
                        label = { Text("Rule Name") },
                        placeholder = { Text("e.g., Bank OTPs, Work Alerts") },
                        singleLine = true,
                        isError = draft.errors.containsKey("name"),
                        supportingText = draft.errors["name"]?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rule_name_input")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Enable rule immediately",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = draft.isEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateDraft { it.copy(isEnabled = enabled) }
                            },
                            modifier = Modifier.testTag("editor_enabled_switch")
                        )
                    }
                }

                // Match Condition
                EditorSectionCard(title = "Trigger Condition") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MatchCondition.entries.forEach { condition ->
                            FilterChip(
                                selected = draft.condition == condition,
                                onClick = {
                                    onUpdateDraft {
                                        it.copy(
                                            condition = condition,
                                            errors = it.errors - "senders" - "keywords" - "criteria"
                                        )
                                    }
                                },
                                label = { Text(condition.label) },
                                modifier = Modifier.testTag("condition_chip_${condition.name.lowercase()}")
                            )
                        }
                    }

                    draft.errors["criteria"]?.let { err ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Sender Patterns
                AnimatedVisibility(visible = showSendersSection) {
                    EditorSectionCard(
                        title = "Sender Numbers or IDs",
                        subtitle = "Supports full numbers, alphanumeric IDs (e.g., CHASE), or wildcards (+1555*)."
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = senderInput,
                                onValueChange = { senderInput = it },
                                label = { Text("Phone or Sender ID") },
                                placeholder = { Text("+15551234567") },
                                singleLine = true,
                                isError = draft.errors.containsKey("senders"),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addSenderTokens() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sender_pattern_input")
                            )
                            Button(
                                onClick = { addSenderTokens() },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .height(48.dp)
                                    .testTag("add_sender_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        if (availableInboxSenders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showSenderPicker = true },
                                modifier = Modifier.testTag("pick_sender_from_inbox_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Contacts,
                                    contentDescription = stringResource(R.string.cd_pick_sender),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Pick from SMS Inbox")
                            }
                        }

                        draft.errors["senders"]?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (draft.senders.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                draft.senders.forEach { sender ->
                                    RemovableTokenChip(
                                        label = sender,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        onRemove = {
                                            onUpdateDraft {
                                                it.copy(senders = it.senders - sender)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Keywords
                AnimatedVisibility(visible = showKeywordsSection) {
                    EditorSectionCard(
                        title = "Keywords & Phrases",
                        subtitle = "Match incoming SMS message text. Separate multiple values with commas."
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = keywordInput,
                                onValueChange = { keywordInput = it },
                                label = { Text("Keyword or phrase") },
                                placeholder = { Text("OTP, verification, urgent") },
                                singleLine = true,
                                isError = draft.errors.containsKey("keywords"),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addKeywordTokens() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("keyword_input")
                            )
                            Button(
                                onClick = { addKeywordTokens() },
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .height(48.dp)
                                    .testTag("add_keyword_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        draft.errors["keywords"]?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (draft.keywords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                draft.keywords.forEach { kw ->
                                    RemovableTokenChip(
                                        label = kw,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        onRemove = {
                                            onUpdateDraft {
                                                it.copy(keywords = it.keywords - kw)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Keyword Match Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KeywordMatchMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.keywordMatchMode == mode,
                                    onClick = { onUpdateDraft { it.copy(keywordMatchMode = mode) } },
                                    label = { Text(mode.label) }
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
                                text = "Case-sensitive matching",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = draft.caseSensitive,
                                onCheckedChange = { checked ->
                                    onUpdateDraft { it.copy(caseSensitive = checked) }
                                },
                                modifier = Modifier.testTag("case_sensitive_switch")
                            )
                        }
                    }
                }

                // Exclude Keywords
                EditorSectionCard(
                    title = "Exclude Keywords (Optional)",
                    subtitle = "Skip forwarding if the message contains any of these words."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = excludeInput,
                            onValueChange = { excludeInput = it },
                            label = { Text("Block keyword") },
                            placeholder = { Text("unsubscribe, promo") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addExcludeTokens() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exclude_keyword_input")
                        )
                        OutlinedButton(
                            onClick = { addExcludeTokens() },
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .height(48.dp)
                                .testTag("add_exclude_button")
                        ) {
                            Text("Add")
                        }
                    }
                    if (draft.excludeKeywords.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            draft.excludeKeywords.forEach { ex ->
                                RemovableTokenChip(
                                    label = ex,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    onRemove = {
                                        onUpdateDraft {
                                            it.copy(excludeKeywords = it.excludeKeywords - ex)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Destination
                EditorSectionCard(
                    title = "Forward Destination",
                    subtitle = "Route matched SMS messages to another phone number or an HTTPS webhook."
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        DestinationType.entries.forEachIndexed { index, type ->
                            SegmentedButton(
                                selected = draft.destinationType == type,
                                onClick = {
                                    onUpdateDraft {
                                        it.copy(
                                            destinationType = type,
                                            errors = it.errors - "destination"
                                        )
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = DestinationType.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = if (type == DestinationType.SMS) {
                                            Icons.Outlined.Sms
                                        } else {
                                            Icons.Outlined.Http
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("dest_type_${type.name.lowercase()}")
                            ) {
                                Text(if (type == DestinationType.SMS) "SMS Number" else "HTTPS Webhook")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = draft.destination,
                        onValueChange = { value ->
                            onUpdateDraft {
                                it.copy(destination = value, errors = it.errors - "destination")
                            }
                        },
                        label = {
                            Text(
                                if (draft.destinationType == DestinationType.SMS) {
                                    "Destination Phone Number"
                                } else {
                                    "HTTPS Webhook URL"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (draft.destinationType == DestinationType.SMS) {
                                    "+15559876543"
                                } else {
                                    "https://hooks.example.com/sms"
                                }
                            )
                        },
                        singleLine = true,
                        isError = draft.errors.containsKey("destination"),
                        supportingText = draft.errors["destination"]?.let { err -> { Text(err) } },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (draft.destinationType == DestinationType.SMS) {
                                KeyboardType.Phone
                            } else {
                                KeyboardType.Uri
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("destination_input")
                    )
                }

                // Message Format & Live Preview
                EditorSectionCard(title = "Message Format") {
                    OutlinedTextField(
                        value = draft.messageTemplate,
                        onValueChange = { value ->
                            onUpdateDraft { it.copy(messageTemplate = value) }
                        },
                        label = { Text("Template") },
                        minLines = 2,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("template_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("{sender}", "{body}", "{time}", "{rule}").forEach { token ->
                            SuggestionChip(
                                onClick = {
                                    onUpdateDraft {
                                        it.copy(messageTemplate = it.messageTemplate + token)
                                    }
                                },
                                label = {
                                    Text(
                                        text = token,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val previewText = remember(draft.messageTemplate, draft.name) {
                        RulesEngine.formatMessage(
                            template = draft.messageTemplate,
                            ruleName = draft.name.ifBlank { "My Rule" },
                            sms = IncomingSms(
                                sender = draft.senders.firstOrNull() ?: "+15550199",
                                body = "Sample code 482910 expires in 5 min."
                            )
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Preview",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Advanced
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAdvanced = !showAdvanced }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Advanced Routing",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Icon(
                                imageVector = if (showAdvanced) {
                                    Icons.Outlined.ExpandLess
                                } else {
                                    Icons.Outlined.ExpandMore
                                },
                                contentDescription = null
                            )
                        }
                        AnimatedVisibility(visible = showAdvanced) {
                            Column(
                                modifier = Modifier
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Priority Order",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "Lower numbers run first",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                onUpdateDraft {
                                                    it.copy(priority = (it.priority - 1).coerceAtLeast(1))
                                                }
                                            },
                                            modifier = Modifier.testTag("priority_dec_button")
                                        ) {
                                            Icon(Icons.Outlined.Remove, contentDescription = "Decrease priority")
                                        }
                                        Text(
                                            text = "${draft.priority}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                onUpdateDraft {
                                                    it.copy(priority = (it.priority + 1).coerceAtMost(999))
                                                }
                                            },
                                            modifier = Modifier.testTag("priority_inc_button")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = "Increase priority")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Stop on match",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "Skip lower-priority rules if this rule matches",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = draft.stopOnMatch,
                                        onCheckedChange = { checked ->
                                            onUpdateDraft { it.copy(stopOnMatch = checked) }
                                        },
                                        modifier = Modifier.testTag("stop_on_match_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSenderPicker) {
        ModalBottomSheet(
            onDismissRequest = { showSenderPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Select Inbox Sender",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap any sender from your SMS inbox to add it to this rule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableInboxSenders, key = { it }) { sender ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateDraft { current ->
                                        current.copy(
                                            senders = (current.senders + sender).distinct(),
                                            errors = current.errors - "senders" - "criteria"
                                        )
                                    }
                                    showSenderPicker = false
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = sender,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    subtitle: String? = null,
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
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
