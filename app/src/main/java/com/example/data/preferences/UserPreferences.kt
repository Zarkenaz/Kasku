package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "kasku_prefs")

data class AppSettings(
    val hideBalance: Boolean = false,
    val autoSyncMasterEnabled: Boolean = true,
    val budgetNotificationsEnabled: Boolean = true,
    val syncNotificationsEnabled: Boolean = true,
    val defaultAlertThreshold: Int = 80,
    val lastGlobalSyncAt: Long = 0L
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val HIDE_BALANCE = booleanPreferencesKey("hide_balance")
        val AUTO_SYNC_MASTER = booleanPreferencesKey("auto_sync_master")
        val BUDGET_NOTIF = booleanPreferencesKey("budget_notif")
        val SYNC_NOTIF = booleanPreferencesKey("sync_notif")
        val DEFAULT_THRESHOLD = intPreferencesKey("default_threshold")
        val LAST_GLOBAL_SYNC = longPreferencesKey("last_global_sync")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            hideBalance = prefs[Keys.HIDE_BALANCE] ?: false,
            autoSyncMasterEnabled = prefs[Keys.AUTO_SYNC_MASTER] ?: true,
            budgetNotificationsEnabled = prefs[Keys.BUDGET_NOTIF] ?: true,
            syncNotificationsEnabled = prefs[Keys.SYNC_NOTIF] ?: true,
            defaultAlertThreshold = prefs[Keys.DEFAULT_THRESHOLD] ?: 80,
            lastGlobalSyncAt = prefs[Keys.LAST_GLOBAL_SYNC] ?: 0L
        )
    }

    suspend fun setHideBalance(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_BALANCE] = hide }
    }

    suspend fun setAutoSyncMasterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_MASTER] = enabled }
    }

    suspend fun setBudgetNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGET_NOTIF] = enabled }
    }

    suspend fun setSyncNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SYNC_NOTIF] = enabled }
    }

    suspend fun setLastGlobalSyncAt(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_GLOBAL_SYNC] = timestamp }
    }
}
