package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "alawni_settings"
)

data class AppSettings(
    val cpuThreads: Int = 2,
    val autoUnloadSeconds: Int = 90,
    val silenceAutoStop: Boolean = true,
    val saveHistoryEnabled: Boolean = true,
    val customModelTreeUri: String? = null,
    val floatingButtonEnabled: Boolean = false,
    val installedModelVersion: String? = null
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val AUTO_UNLOAD_SECONDS = intPreferencesKey("auto_unload_seconds")
        val SILENCE_AUTO_STOP = booleanPreferencesKey("silence_auto_stop")
        val SAVE_HISTORY_ENABLED = booleanPreferencesKey("save_history_enabled")
        val CUSTOM_MODEL_TREE_URI = stringPreferencesKey("custom_model_tree_uri")
        val FLOATING_BUTTON_ENABLED = booleanPreferencesKey("floating_button_enabled")
        val INSTALLED_MODEL_VERSION = stringPreferencesKey("installed_model_version")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            cpuThreads = (prefs[Keys.CPU_THREADS] ?: 2).coerceIn(1, 4),
            autoUnloadSeconds = (prefs[Keys.AUTO_UNLOAD_SECONDS] ?: 90).coerceIn(30, 600),
            silenceAutoStop = prefs[Keys.SILENCE_AUTO_STOP] ?: true,
            saveHistoryEnabled = prefs[Keys.SAVE_HISTORY_ENABLED] ?: true,
            customModelTreeUri = prefs[Keys.CUSTOM_MODEL_TREE_URI],
            floatingButtonEnabled = prefs[Keys.FLOATING_BUTTON_ENABLED] ?: false,
            installedModelVersion = prefs[Keys.INSTALLED_MODEL_VERSION]
        )
    }

    suspend fun setCpuThreads(threads: Int) {
        context.settingsDataStore.edit { it[Keys.CPU_THREADS] = threads.coerceIn(1, 4) }
    }

    suspend fun setAutoUnloadSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_UNLOAD_SECONDS] = seconds.coerceIn(30, 600) }
    }

    suspend fun setSilenceAutoStop(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SILENCE_AUTO_STOP] = enabled }
    }

    suspend fun setSaveHistoryEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SAVE_HISTORY_ENABLED] = enabled }
    }

    suspend fun setCustomModelTreeUri(uri: String?) {
        context.settingsDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.CUSTOM_MODEL_TREE_URI)
            else it[Keys.CUSTOM_MODEL_TREE_URI] = uri
        }
    }

    suspend fun setFloatingButtonEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FLOATING_BUTTON_ENABLED] = enabled }
    }

    suspend fun setInstalledModelVersion(version: String?) {
        context.settingsDataStore.edit {
            if (version.isNullOrBlank()) it.remove(Keys.INSTALLED_MODEL_VERSION)
            else it[Keys.INSTALLED_MODEL_VERSION] = version
        }
    }
}
