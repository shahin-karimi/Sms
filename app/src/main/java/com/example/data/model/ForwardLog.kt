package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ForwardStatus(val label: String) {
    SENT("Sent"),
    FAILED("Failed"),
    SKIPPED("Skipped")
}

@Entity(tableName = "forward_logs")
data class ForwardLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleId: Long?,
    val ruleName: String,
    val sender: String,
    val originalBody: String,
    val formattedBody: String,
    val destinationType: String,
    val destination: String,
    val status: String,
    val detail: String = "",
    val isManual: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) {
    val parsedStatus: ForwardStatus
        get() = ForwardStatus.entries.firstOrNull { it.name == status } ?: ForwardStatus.FAILED

    val parsedDestinationType: DestinationType
        get() = DestinationType.entries.firstOrNull { it.name == destinationType }
            ?: DestinationType.SMS
}
