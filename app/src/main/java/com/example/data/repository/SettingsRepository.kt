package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "relay_sms_settings"
)

data class AppSettings(
    val masterForwardingEnabled: Boolean = true,
    val notifyOnForward: Boolean = true,
    val preventDuplicates: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_forwarding_enabled")
        val NOTIFY_ON_FORWARD = booleanPreferencesKey("notify_on_forward")
        val PREVENT_DUPLICATES = booleanPreferencesKey("prevent_duplicates")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            masterForwardingEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            notifyOnForward = prefs[Keys.NOTIFY_ON_FORWARD] ?: true,
            preventDuplicates = prefs[Keys.PREVENT_DUPLICATES] ?: true
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun setMasterForwardingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MASTER_ENABLED] = enabled }
    }

    suspend fun setNotifyOnForward(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFY_ON_FORWARD] = enabled }
    }

    suspend fun setPreventDuplicates(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PREVENT_DUPLICATES] = enabled }
    }
}
