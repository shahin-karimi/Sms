package com.example.domain

import com.example.data.model.DestinationType
import com.example.data.model.ForwardRule
import com.example.data.model.KeywordMatchMode
import com.example.data.model.MatchCondition
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IncomingSms(
    val sender: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class RuleEvaluation(
    val rule: ForwardRule,
    val matched: Boolean,
    val skippedReason: String? = null,
    val matchedSenders: List<String> = emptyList(),
    val matchedKeywords: List<String> = emptyList(),
    val excludedByKeyword: String? = null,
    val formattedMessage: String = ""
)

data class RuleValidationResult(
    val isValid: Boolean,
    val errors: Map<String, String> = emptyMap()
)

object RulesEngine {

    private val PHONE_ALLOWED_REGEX = Regex("^[+]?[0-9\\s\\-().]{3,25}$")
    private val NON_DIGIT_REGEX = Regex("[^0-9]")

    fun evaluateAll(
        sms: IncomingSms,
        rules: List<ForwardRule>,
        includeDisabled: Boolean = false
    ): List<RuleEvaluation> {
        val sorted = rules
            .filter { includeDisabled || it.isEnabled }
            .sortedWith(compareBy<ForwardRule> { it.priority }.thenByDescending { it.createdAt })

        val results = mutableListOf<RuleEvaluation>()
        var stoppedByRuleName: String? = null

        for (rule in sorted) {
            if (stoppedByRuleName != null) {
                results.add(
                    RuleEvaluation(
                        rule = rule,
                        matched = false,
                        skippedReason = "Halted by stop-on-match rule \"$stoppedByRuleName\""
                    )
                )
                continue
            }

            val eval = evaluateRule(sms, rule)
            results.add(eval)

            if (eval.matched && eval.rule.isEnabled && eval.rule.stopOnMatch) {
                stoppedByRuleName = rule.name
            }
        }
        return results
    }

    fun evaluateRule(sms: IncomingSms, rule: ForwardRule): RuleEvaluation {
        val formatted = formatMessage(rule.messageTemplate, rule.name, sms)

        if (!rule.isEnabled) {
            return RuleEvaluation(
                rule = rule,
                matched = false,
                skippedReason = "Rule is disabled",
                formattedMessage = formatted
            )
        }

        // Loop prevention: avoid re-forwarding messages sent from the rule's SMS destination
        if (rule.parsedDestinationType == DestinationType.SMS &&
            isSamePhoneNumber(sms.sender, rule.destination)
        ) {
            return RuleEvaluation(
                rule = rule,
                matched = false,
                skippedReason = "Loop prevention: sender matches destination",
                formattedMessage = formatted
            )
        }

        // Exclude keywords check (always evaluated first)
        val excludeHits = rule.excludeKeywordList.filter { keyword ->
            containsKeyword(sms.body, keyword, KeywordMatchMode.ANY, rule.caseSensitive)
        }
        if (excludeHits.isNotEmpty()) {
            return RuleEvaluation(
                rule = rule,
                matched = false,
                excludedByKeyword = excludeHits.first(),
                skippedReason = "Excluded by keyword \"${excludeHits.first()}\"",
                formattedMessage = formatted
            )
        }

        val senderPatterns = rule.senderList
        val keywords = rule.keywordList

        val matchedSenders = senderPatterns.filter { matchesSender(sms.sender, it) }
        val keywordMode = rule.parsedKeywordMode
        val matchedKeywords = keywords.filter {
            containsKeyword(sms.body, it, keywordMode, rule.caseSensitive)
        }

        val senderSatisfied = senderPatterns.isNotEmpty() && matchedSenders.isNotEmpty()
        val keywordSatisfied = when {
            keywords.isEmpty() -> false
            keywordMode == KeywordMatchMode.ALL -> matchedKeywords.size == keywords.size
            else -> matchedKeywords.isNotEmpty()
        }

        val isMatch = when (rule.parsedCondition) {
            MatchCondition.ALL_MESSAGES -> true
            MatchCondition.SENDER_ONLY -> senderSatisfied
            MatchCondition.KEYWORD_ONLY -> keywordSatisfied
            MatchCondition.SENDER_OR_KEYWORD -> senderSatisfied || keywordSatisfied
            MatchCondition.SENDER_AND_KEYWORD -> {
                val senderOk = if (senderPatterns.isEmpty()) true else senderSatisfied
                val keywordOk = if (keywords.isEmpty()) true else keywordSatisfied
                (senderPatterns.isNotEmpty() || keywords.isNotEmpty()) && senderOk && keywordOk
            }
        }

        return RuleEvaluation(
            rule = rule,
            matched = isMatch,
            matchedSenders = matchedSenders,
            matchedKeywords = matchedKeywords,
            formattedMessage = formatted,
            skippedReason = if (!isMatch) "Criteria not matched" else null
        )
    }

    fun matchesSender(actualSender: String, pattern: String): Boolean {
        val cleanActual = actualSender.trim()
        val cleanPattern = pattern.trim()
        if (cleanActual.isEmpty() || cleanPattern.isEmpty()) return false
        if (cleanPattern == "*") return true

        // Wildcard support (e.g., +1555* or *BANK)
        if (cleanPattern.contains("*")) {
            val regexPattern = cleanPattern
                .split("*")
                .joinToString(".*") { Regex.escape(it) }
            return Regex("^$regexPattern$", RegexOption.IGNORE_CASE).matches(cleanActual)
        }

        // Exact case-insensitive match (covers alphanumeric sender IDs like "CHASE" or "VERIFY")
        if (cleanActual.equals(cleanPattern, ignoreCase = true)) return true

        // Normalized phone number matching (handles +1, spaces, dashes, parentheses)
        val actualDigits = normalizeDigits(cleanActual)
        val patternDigits = normalizeDigits(cleanPattern)
        if (actualDigits.length >= 4 && patternDigits.length >= 4) {
            if (actualDigits == patternDigits) return true
            // Match trailing national number when one includes country code
            val minCompare = minOf(actualDigits.length, patternDigits.length)
            if (minCompare >= 7 && (actualDigits.endsWith(patternDigits) || patternDigits.endsWith(actualDigits))) {
                return true
            }
        }

        // Substring fallback for alphanumeric short tags (min 3 chars)
        return cleanPattern.length >= 3 &&
            cleanPattern.any { it.isLetter() } &&
            cleanActual.contains(cleanPattern, ignoreCase = true)
    }

    fun isSamePhoneNumber(a: String, b: String): Boolean {
        val da = normalizeDigits(a)
        val db = normalizeDigits(b)
        if (da.length < 4 || db.length < 4) return a.trim().equals(b.trim(), ignoreCase = true)
        if (da == db) return true
        val minLen = minOf(da.length, db.length)
        return minLen >= 7 && (da.endsWith(db) || db.endsWith(da))
    }

    fun normalizeDigits(input: String): String = input.replace(NON_DIGIT_REGEX, "")

    private fun containsKeyword(
        body: String,
        keyword: String,
        mode: KeywordMatchMode,
        caseSensitive: Boolean
    ): Boolean {
        val cleanKeyword = keyword.trim()
        if (cleanKeyword.isEmpty()) return false
        return if (mode == KeywordMatchMode.EXACT) {
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val pattern = Regex("(?<!\\w)${Regex.escape(cleanKeyword)}(?!\\w)", options)
            pattern.containsMatchIn(body)
        } else {
            body.contains(cleanKeyword, ignoreCase = !caseSensitive)
        }
    }

    fun formatMessage(template: String, ruleName: String, sms: IncomingSms): String {
        val effectiveTemplate = template.ifBlank { ForwardRule.DEFAULT_TEMPLATE }
        val timeString = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(sms.timestamp))
        return effectiveTemplate
            .replace("{sender}", sms.sender)
            .replace("{body}", sms.body)
            .replace("{time}", timeString)
            .replace("{rule}", ruleName)
    }

    fun validateRule(
        name: String,
        condition: MatchCondition,
        senders: List<String>,
        keywords: List<String>,
        destinationType: DestinationType,
        destination: String
    ): RuleValidationResult {
        val errors = mutableMapOf<String, String>()

        if (name.trim().isEmpty()) {
            errors["name"] = "Enter a rule name"
        }

        val cleanDest = destination.trim()
        when (destinationType) {
            DestinationType.SMS -> {
                val digits = normalizeDigits(cleanDest)
                if (cleanDest.isEmpty() || !PHONE_ALLOWED_REGEX.matches(cleanDest) || digits.length < 3) {
                    errors["destination"] = "Enter a valid destination phone number"
                }
            }
            DestinationType.WEBHOOK -> {
                val uri = runCatching { URI(cleanDest) }.getOrNull()
                if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
                    errors["destination"] = "Enter a valid https:// webhook URL"
                }
            }
        }

        when (condition) {
            MatchCondition.SENDER_ONLY -> {
                if (senders.isEmpty()) errors["senders"] = "Add at least one sender number or ID"
            }
            MatchCondition.KEYWORD_ONLY -> {
                if (keywords.isEmpty()) errors["keywords"] = "Add at least one keyword"
            }
            MatchCondition.SENDER_OR_KEYWORD, MatchCondition.SENDER_AND_KEYWORD -> {
                if (senders.isEmpty() && keywords.isEmpty()) {
                    errors["criteria"] = "Add at least one sender number or keyword"
                }
            }
            MatchCondition.ALL_MESSAGES -> Unit
        }

        return RuleValidationResult(isValid = errors.isEmpty(), errors = errors)
    }

    fun isValidPhoneDestination(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.isNotEmpty() &&
            PHONE_ALLOWED_REGEX.matches(trimmed) &&
            normalizeDigits(trimmed).length >= 3
    }
}
