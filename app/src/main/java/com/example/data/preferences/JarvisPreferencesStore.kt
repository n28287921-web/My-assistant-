package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.JarvisLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_vip_prefs")

data class JarvisSettings(
    val language: JarvisLanguage = JarvisLanguage.BILINGUAL,
    val femaleVoiceEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val saveAiMemory: Boolean = true,
    val confirmSensitiveActions: Boolean = true
)

class JarvisPreferencesStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("preferred_language")
        val FEMALE_VOICE = booleanPreferencesKey("female_voice_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val SAVE_MEMORY = booleanPreferencesKey("save_ai_memory")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            language = JarvisLanguage.safeValueOf(prefs[Keys.LANGUAGE]),
            femaleVoiceEnabled = prefs[Keys.FEMALE_VOICE] ?: true,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: true,
            saveAiMemory = prefs[Keys.SAVE_MEMORY] ?: true,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true
        )
    }

    suspend fun setLanguage(language: JarvisLanguage) {
        context.jarvisDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setFemaleVoiceEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.FEMALE_VOICE] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun setSaveAiMemory(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.SAVE_MEMORY] = enabled }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
    }
}
