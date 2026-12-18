package com.example

import android.app.Application
import com.example.data.SmsForwarder
import com.example.data.db.AppDatabase
import com.example.data.repository.RulesRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.SmsInboxRepository

class RelaySmsApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val rulesRepository: RulesRepository by lazy {
        RulesRepository(database.forwardRuleDao(), database.forwardLogDao())
    }
    val smsInboxRepository: SmsInboxRepository by lazy { SmsInboxRepository(this) }
    val smsForwarder: SmsForwarder by lazy {
        SmsForwarder(this, rulesRepository, settingsRepository)
    }

    override fun onCreate() {
        super.onCreate()
        smsForwarder.ensureNotificationChannel()
    }
}
