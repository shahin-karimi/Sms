package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DestinationType
import com.example.data.model.ForwardLog
import com.example.data.model.ForwardRule
import com.example.data.model.ForwardStatus
import com.example.data.repository.RulesRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.IncomingSms
import com.example.domain.RulesEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class ForwardDispatchResult(
    val success: Boolean,
    val detail: String
)

class SmsForwarder(
    private val context: Context,
    private val rulesRepository: RulesRepository,
    private val settingsRepository: SettingsRepository
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val notificationIdCounter = AtomicInteger(1000)

    fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    suspend fun processIncomingSms(sms: IncomingSms) = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getCurrentSettings()
        if (!settings.masterForwardingEnabled) {
            return@withContext
        }

        if (settings.preventDuplicates && rulesRepository.hasRecentDuplicate(sms.sender, sms.body)) {
            rulesRepository.insertLog(
                ForwardLog(
                    ruleId = null,
                    ruleName = "Duplicate Guard",
                    sender = sms.sender,
                    originalBody = sms.body,
                    formattedBody = sms.body,
                    destinationType = DestinationType.SMS.name,
                    destination = "-",
                    status = ForwardStatus.SKIPPED.name,
                    detail = "Skipped duplicate SMS received within 10s",
                    isManual = false,
                    timestamp = sms.timestamp
                )
            )
            return@withContext
        }

        val enabledRules = rulesRepository.getEnabledRules()
        if (enabledRules.isEmpty()) return@withContext

        val evaluations = RulesEngine.evaluateAll(sms, enabledRules, includeDisabled = false)
        var forwardedCount = 0

        for (evaluation in evaluations) {
            val rule = evaluation.rule
            if (!evaluation.matched) {
                // Only record notable skips (exclude keyword / loop prevention) so logs stay clean
                val reason = evaluation.skippedReason.orEmpty()
                if (evaluation.excludedByKeyword != null || reason.startsWith("Loop prevention")) {
                    rulesRepository.insertLog(
                        ForwardLog(
                            ruleId = rule.id,
                            ruleName = rule.name,
                            sender = sms.sender,
                            originalBody = sms.body,
                            formattedBody = evaluation.formattedMessage,
                            destinationType = rule.destinationType,
                            destination = rule.destination,
                            status = ForwardStatus.SKIPPED.name,
                            detail = reason,
                            isManual = false,
                            timestamp = sms.timestamp
                        )
                    )
                }
                continue
            }

            val dispatchResult = dispatch(
                destinationType = rule.parsedDestinationType,
                destination = rule.destination,
                formattedBody = evaluation.formattedMessage,
                ruleName = rule.name,
                sms = sms
            )

            rulesRepository.insertLog(
                ForwardLog(
                    ruleId = rule.id,
                    ruleName = rule.name,
                    sender = sms.sender,
                    originalBody = sms.body,
                    formattedBody = evaluation.formattedMessage,
                    destinationType = rule.destinationType,
                    destination = rule.destination,
                    status = if (dispatchResult.success) ForwardStatus.SENT.name else ForwardStatus.FAILED.name,
                    detail = dispatchResult.detail,
                    isManual = false,
                    timestamp = System.currentTimeMillis()
                )
            )

            if (dispatchResult.success) {
                rulesRepository.recordRuleTrigger(rule.id, System.currentTimeMillis())
                forwardedCount++
                if (settings.notifyOnForward) {
                    showForwardedNotification(rule.name, sms.sender, rule.destination)
                }
            }
        }
    }

    suspend fun forwardManually(
        sms: IncomingSms,
        destinationType: DestinationType,
        destination: String,
        formattedBody: String,
        rule: ForwardRule? = null
    ): ForwardDispatchResult = withContext(Dispatchers.IO) {
        val ruleName = rule?.name ?: "Manual Forward"
        val result = dispatch(
            destinationType = destinationType,
            destination = destination,
            formattedBody = formattedBody,
            ruleName = ruleName,
            sms = sms
        )

        rulesRepository.insertLog(
            ForwardLog(
                ruleId = rule?.id,
                ruleName = ruleName,
                sender = sms.sender,
                originalBody = sms.body,
                formattedBody = formattedBody,
                destinationType = destinationType.name,
                destination = destination.trim(),
                status = if (result.success) ForwardStatus.SENT.name else ForwardStatus.FAILED.name,
                detail = if (result.success) "Manually sent · ${result.detail}" else result.detail,
                isManual = true,
                timestamp = System.currentTimeMillis()
            )
        )

        if (result.success && rule != null) {
            rulesRepository.recordRuleTrigger(rule.id, System.currentTimeMillis())
        }

        result
    }

    suspend fun retryLog(log: ForwardLog): ForwardDispatchResult = withContext(Dispatchers.IO) {
        val sms = IncomingSms(
            sender = log.sender,
            body = log.originalBody,
            timestamp = log.timestamp
        )
        val result = dispatch(
            destinationType = log.parsedDestinationType,
            destination = log.destination,
            formattedBody = log.formattedBody,
            ruleName = log.ruleName,
            sms = sms
        )

        rulesRepository.insertLog(
            ForwardLog(
                ruleId = log.ruleId,
                ruleName = log.ruleName,
                sender = log.sender,
                originalBody = log.originalBody,
                formattedBody = log.formattedBody,
                destinationType = log.destinationType,
                destination = log.destination,
                status = if (result.success) ForwardStatus.SENT.name else ForwardStatus.FAILED.name,
                detail = "Retry · ${result.detail}",
                isManual = true,
                timestamp = System.currentTimeMillis()
            )
        )
        result
    }

    private fun dispatch(
        destinationType: DestinationType,
        destination: String,
        formattedBody: String,
        ruleName: String,
        sms: IncomingSms
    ): ForwardDispatchResult {
        return when (destinationType) {
            DestinationType.SMS -> sendSms(destination.trim(), formattedBody)
            DestinationType.WEBHOOK -> sendWebhook(destination.trim(), formattedBody, ruleName, sms)
        }
    }

    private fun sendSms(destination: String, message: String): ForwardDispatchResult {
        if (!RulesEngine.isValidPhoneDestination(destination)) {
            return ForwardDispatchResult(false, "Invalid destination phone number")
        }
        val hasSendPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSendPermission) {
            return ForwardDispatchResult(false, "SEND_SMS permission not granted")
        }

        return try {
            val smsManager = getSmsManager()
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(destination, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(destination, null, message, null, null)
            }
            ForwardDispatchResult(
                success = true,
                detail = if (parts.size > 1) "Dispatched (${parts.size} SMS parts)" else "Dispatched via SMS"
            )
        } catch (e: SecurityException) {
            ForwardDispatchResult(false, "SMS permission denied: ${e.message ?: "check settings"}")
        } catch (e: Exception) {
            ForwardDispatchResult(false, "SMS send failed: ${e.message ?: "unknown error"}")
        }
    }

    @Suppress("DEPRECATION")
    private fun getSmsManager(): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
                ?: SmsManager.getDefault()
        } else {
            SmsManager.getDefault()
        }
    }

    private fun sendWebhook(
        url: String,
        formattedBody: String,
        ruleName: String,
        sms: IncomingSms
    ): ForwardDispatchResult {
        val uri = runCatching { URI(url) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            return ForwardDispatchResult(false, "Webhook requires a valid https:// URL")
        }

        return try {
            val payload = JSONObject().apply {
                put("rule", ruleName)
                put("sender", sms.sender)
                put("body", sms.body)
                put("formatted", formattedBody)
                put("timestamp", sms.timestamp)
            }.toString()

            val requestBody = payload.toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .header("Content-Type", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ForwardDispatchResult(true, "Webhook HTTP ${response.code}")
                } else {
                    ForwardDispatchResult(false, "Webhook returned HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            ForwardDispatchResult(false, "Webhook failed: ${e.message ?: "network error"}")
        }
    }

    private fun showForwardedNotification(ruleName: String, sender: String, destination: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_relay)
            .setContentTitle("Forwarded via $ruleName")
            .setContentText("From $sender → $destination")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdCounter.incrementAndGet(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "relay_sms_forwarded"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
