package com.a1157.mobilehub.core

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SecureSettingsStore(
    context: Context,
    private val json: Json,
) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private val _settingsFlow = MutableStateFlow(loadSettings())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow

    fun current(): AppSettings = _settingsFlow.value

    suspend fun save(settings: AppSettings) {
        withContext(Dispatchers.IO) {
            prefs.edit()
                .putString(KEY_SETTINGS_JSON, json.encodeToString(settings))
                .commit()
            _settingsFlow.value = settings
        }
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null) ?: return AppSettings()
        return runCatching {
            json.decodeFromString<AppSettings>(raw)
        }.getOrElse {
            AppSettings()
        }
    }

    private companion object {
        const val FILE_NAME = "secure_settings.xml"
        const val KEY_SETTINGS_JSON = "settings_json"
    }
}
