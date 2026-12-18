package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.RelaySmsApplication
import com.example.domain.IncomingSms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsForwardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val smsMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (smsMessages.isNullOrEmpty()) return

        // Group multipart SMS PDUs by sender address
        val grouped = linkedMapOf<String, StringBuilder>()
        var timestamp = System.currentTimeMillis()
        for (message in smsMessages) {
            val sender = message.displayOriginatingAddress
                ?: message.originatingAddress
                ?: continue
            val bodyPart = message.messageBody.orEmpty()
            grouped.getOrPut(sender) { StringBuilder() }.append(bodyPart)
            if (message.timestampMillis > 0L) {
                timestamp = message.timestampMillis
            }
        }

        if (grouped.isEmpty()) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? RelaySmsApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for ((sender, bodyBuilder) in grouped) {
                    app.smsForwarder.processIncomingSms(
                        IncomingSms(
                            sender = sender,
                            body = bodyBuilder.toString(),
                            timestamp = timestamp
                        )
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
