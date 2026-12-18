package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.data.model.SmsMessageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SmsInboxRepository(private val context: Context) {

    fun hasReadSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadInboxMessages(limit: Int = 200): List<SmsMessageItem> =
        withContext(Dispatchers.IO) {
            if (!hasReadSmsPermission()) return@withContext emptyList()

            val messages = mutableListOf<SmsMessageItem>()
            val projection = arrayOf(
                Telephony.Sms.Inbox._ID,
                Telephony.Sms.Inbox.ADDRESS,
                Telephony.Sms.Inbox.BODY,
                Telephony.Sms.Inbox.DATE,
                Telephony.Sms.Inbox.READ
            )

            try {
                context.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.Inbox.DATE} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(Telephony.Sms.Inbox._ID)
                    val addrCol = cursor.getColumnIndexOrThrow(Telephony.Sms.Inbox.ADDRESS)
                    val bodyCol = cursor.getColumnIndexOrThrow(Telephony.Sms.Inbox.BODY)
                    val dateCol = cursor.getColumnIndexOrThrow(Telephony.Sms.Inbox.DATE)
                    val readCol = cursor.getColumnIndexOrThrow(Telephony.Sms.Inbox.READ)

                    while (cursor.moveToNext() && messages.size < limit) {
                        val id = cursor.getLong(idCol)
                        val address = cursor.getString(addrCol).orEmpty().ifBlank { "Unknown" }
                        val body = cursor.getString(bodyCol).orEmpty()
                        val date = cursor.getLong(dateCol)
                        val isRead = cursor.getInt(readCol) == 1
                        messages.add(
                            SmsMessageItem(
                                id = id,
                                address = address,
                                body = body,
                                timestamp = date,
                                isRead = isRead
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList()
            } catch (_: Exception) {
                return@withContext emptyList()
            }

            messages
        }
}
