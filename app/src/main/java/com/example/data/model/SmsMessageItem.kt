package com.example.data.model

data class SmsMessageItem(
    val id: Long,
    val address: String,
    val body: String,
    val timestamp: Long,
    val isRead: Boolean
)
