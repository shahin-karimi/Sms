package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.RuleEvaluation
import com.example.ui.components.CompactBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPausedAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleTesterSheet(
    sender: String,
    body: String,
    results: List<RuleEvaluation>,
    hasRules: Boolean,
    onSenderChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rules Engine Tester",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Dry-run simulation — no SMS will be sent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_cancel)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = sender,
                onValueChange = onSenderChange,
                label = { Text("Simulated Sender (number or ID)") },
                placeholder = { Text("+15551234567 or CHASE") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tester_sender_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = body,
                onValueChange = onBodyChange,
                label = { Text("Simulated SMS Message") },
                placeholder = { Text("Type a message body to test matching rules...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tester_body_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            when {
                !hasRules -> {
                    Text(
                        text = "Create at least one forwarding rule first to test matching behavior.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                sender.isBlank() && body.isBlank() -> {
                    Text(
                        text = "Enter a sender or message body above to inspect which rules trigger and how output messages will be formatted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    val matchedCount = results.count { it.matched }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Evaluation Results",
                            style = MaterialTheme.typography.titleMedium
                        )
                        CompactBadge(
                            text = "$matchedCount matched",
                            containerColor = if (matchedCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (matchedCount > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        results.forEach { eval ->
                            EvaluationResultCard(eval = eval)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EvaluationResultCard(eval: RuleEvaluation) {
    val isSkippedSpecial = !eval.matched && (
        eval.excludedByKeyword != null ||
            eval.skippedReason?.startsWith("Loop") == true ||
            eval.skippedReason?.startsWith("Halted") == true
        )
    val icon = when {
        eval.matched -> Icons.Outlined.CheckCircle
        isSkippedSpecial -> Icons.Outlined.Block
        else -> Icons.Outlined.RemoveCircleOutline
    }
    val tint = when {
        eval.matched -> StatusActiveGreen
        isSkippedSpecial -> StatusPausedAmber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (eval.matched) {
                StatusActiveGreen.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = eval.rule.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                CompactBadge(
                    text = if (eval.matched) "MATCH" else "SKIP",
                    containerColor = if (eval.matched) {
                        StatusActiveGreen.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (eval.matched) StatusActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (eval.matched) {
                val reasons = buildList {
                    if (eval.matchedSenders.isNotEmpty()) add("Sender: ${eval.matchedSenders.joinToString()}")
                    if (eval.matchedKeywords.isNotEmpty()) add("Keywords: ${eval.matchedKeywords.joinToString()}")
                    if (isEmpty()) add("All incoming SMS rule")
                }.joinToString(" · ")

                Text(
                    text = reasons,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "→ ${eval.rule.destination} (${eval.rule.parsedDestinationType.label})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = eval.formattedMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Text(
                    text = eval.skippedReason ?: "Not matched",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSkippedSpecial) tint else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
