package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MatchCondition(val label: String, val shortLabel: String) {
    SENDER_OR_KEYWORD("Sender OR Keyword", "OR"),
    SENDER_AND_KEYWORD("Sender AND Keyword", "AND"),
    SENDER_ONLY("Sender Only", "SENDER"),
    KEYWORD_ONLY("Keyword Only", "KEYWORD"),
    ALL_MESSAGES("All Incoming SMS", "ALL")
}

enum class KeywordMatchMode(val label: String) {
    ANY("Any keyword"),
    ALL("All keywords"),
    EXACT("Exact word")
}

enum class DestinationType(val label: String) {
    SMS("SMS"),
    WEBHOOK("HTTPS")
}

@Entity(tableName = "forward_rules")
data class ForwardRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val isEnabled: Boolean = true,
    val senderPatterns: String = "",
    val keywords: String = "",
    val excludeKeywords: String = "",
    val matchCondition: String = MatchCondition.SENDER_OR_KEYWORD.name,
    val keywordMatchMode: String = KeywordMatchMode.ANY.name,
    val caseSensitive: Boolean = false,
    val destinationType: String = DestinationType.SMS.name,
    val destination: String,
    val messageTemplate: String = DEFAULT_TEMPLATE,
    val priority: Int = 10,
    val stopOnMatch: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastTriggeredAt: Long? = null,
    val matchCount: Int = 0
) {
    val parsedCondition: MatchCondition
        get() = MatchCondition.entries.firstOrNull { it.name == matchCondition }
            ?: MatchCondition.SENDER_OR_KEYWORD

    val parsedKeywordMode: KeywordMatchMode
        get() = KeywordMatchMode.entries.firstOrNull { it.name == keywordMatchMode }
            ?: KeywordMatchMode.ANY

    val parsedDestinationType: DestinationType
        get() = DestinationType.entries.firstOrNull { it.name == destinationType }
            ?: DestinationType.SMS

    val senderList: List<String>
        get() = splitTokens(senderPatterns)

    val keywordList: List<String>
        get() = splitTokens(keywords)

    val excludeKeywordList: List<String>
        get() = splitTokens(excludeKeywords)

    companion object {
        const val DEFAULT_TEMPLATE = "Fwd [{sender}]: {body}"

        fun splitTokens(raw: String): List<String> =
            raw.split(",", "\n", ";")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

        fun joinTokens(tokens: List<String>): String =
            tokens.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ")
    }
}
