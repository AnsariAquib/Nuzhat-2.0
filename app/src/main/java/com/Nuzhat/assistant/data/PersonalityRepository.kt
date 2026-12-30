package com.Nuzhat.assistant.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.Nuzhat.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.assistantSettingsDataStore by preferencesDataStore(name = "assistant_settings")

/**
 * Single source of truth for the assistant's live settings (personality, language,
 * name, voice). Values are mirrored to [NovaPreferences] for fast synchronous reads,
 * and every setter nudges [VoiceSessionManager.refreshInstructions] so a running session
 * picks the change up without the user having to restart it.
 */
object PersonalityRepository {

    private val KEY_PERSONALITY = stringPreferencesKey("personality")
    private val KEY_LANGUAGE = stringPreferencesKey("language")
    private val KEY_ASSISTANT_NAME = stringPreferencesKey("assistant_name")
    private val KEY_VOICE_NAME = stringPreferencesKey("voice_name")

    private fun <T> Context.safeData(key: androidx.datastore.preferences.core.Preferences.Key<T>, default: T): Flow<T> =
        assistantSettingsDataStore.data
            .catch { e -> if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e }
            .map { prefs -> prefs[key] ?: default }

    fun personalityFlow(context: Context): Flow<Personality> {
        val fallback = NovaPreferences.getString(context, NovaPreferences.Keys.PERSONALITY, Personality.DEFAULT)
        return context.safeData(KEY_PERSONALITY, fallback).map { Personality.fromStorage(it) }
    }

    fun languageFlow(context: Context): Flow<LanguagePreference> {
        val fallback = NovaPreferences.getString(context, NovaPreferences.Keys.LANGUAGE, LanguagePreference.AUTO.name)
        return context.safeData(KEY_LANGUAGE, fallback).map { LanguagePreference.fromStorage(it) }
    }

    fun assistantNameFlow(context: Context): Flow<String> {
        val fallback = NovaPreferences.getString(context, NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME)
        return context.safeData(KEY_ASSISTANT_NAME, fallback)
            .map { it.ifBlank { AssistantBrand.NAME } }
    }

    fun voiceNameFlow(context: Context): Flow<String> {
        val fallback = NovaPreferences.getString(context, NovaPreferences.Keys.VOICE_NAME, "Aoede")
        return context.safeData(KEY_VOICE_NAME, fallback).map { it.ifBlank { "Aoede" } }
    }

    suspend fun getPersonality(context: Context): Personality =
        Personality.fromStorage(NovaPreferences.getString(context, NovaPreferences.Keys.PERSONALITY, Personality.DEFAULT))

    suspend fun getLanguage(context: Context): LanguagePreference =
        LanguagePreference.fromStorage(NovaPreferences.getString(context, NovaPreferences.Keys.LANGUAGE, LanguagePreference.AUTO.name))

    suspend fun getAssistantName(context: Context): String =
        NovaPreferences.getString(context, NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME).ifBlank { AssistantBrand.NAME }

    suspend fun getVoiceName(context: Context): String =
        NovaPreferences.getString(context, NovaPreferences.Keys.VOICE_NAME, "Aoede").ifBlank { "Aoede" }

    suspend fun setPersonality(context: Context, value: Personality) {
        context.assistantSettingsDataStore.edit { it[KEY_PERSONALITY] = value.name }
        NovaPreferences.putString(context, NovaPreferences.Keys.PERSONALITY, value.name)
        VoiceSessionManager.refreshInstructions(context)
    }

    suspend fun setLanguage(context: Context, value: LanguagePreference) {
        context.assistantSettingsDataStore.edit { it[KEY_LANGUAGE] = value.name }
        NovaPreferences.putString(context, NovaPreferences.Keys.LANGUAGE, value.name)
        VoiceSessionManager.refreshInstructions(context)
    }

    suspend fun setAssistantName(context: Context, value: String) {
        val clean = value.trim().ifBlank { AssistantBrand.NAME }
        context.assistantSettingsDataStore.edit { it[KEY_ASSISTANT_NAME] = clean }
        NovaPreferences.putString(context, NovaPreferences.Keys.ASSISTANT_NAME, clean)
        VoiceSessionManager.refreshInstructions(context)
    }

    suspend fun setVoiceName(context: Context, value: String) {
        val clean = value.trim().ifBlank { "Aoede" }
        context.assistantSettingsDataStore.edit { it[KEY_VOICE_NAME] = clean }
        NovaPreferences.putString(context, NovaPreferences.Keys.VOICE_NAME, clean)
        VoiceSessionManager.refreshInstructions(context)
    }
}
