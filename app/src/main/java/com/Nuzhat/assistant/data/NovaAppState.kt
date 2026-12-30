package com.Nuzhat.assistant.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * A single chat turn stored in the lightweight conversation history.
 * Pure data so it can be serialised to/from JSON without extra libraries.
 */
data class ConversationTurn(
    val text: String,
    val isUser: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("text", text)
        put("isUser", isUser)
        put("ts", timestampMs)
    }

    companion object {
        fun fromJson(o: JSONObject): ConversationTurn = ConversationTurn(
            text = o.optString("text", ""),
            isUser = o.optBoolean("isUser", false),
            timestampMs = o.optLong("ts", 0L),
        )
    }
}

/**
 * Root Compose state remembered once at the nav graph and passed down.
 *
 * Field names use the [applyX] convention (not [setX]) to avoid JVM setter-name
 * clashes with the generated Kotlin property setters.
 */
class NovaAppState(context: Context) {

    private val appContext = context.applicationContext
    private val ioScope = CoroutineScope(Dispatchers.IO)

    var themeMode by mutableStateOf(
        ThemeMode.fromStorage(NovaPreferences.getString(appContext, NovaPreferences.Keys.THEME_MODE, ThemeMode.DARK.name))
    )
        private set

    var reducedMotion by mutableStateOf(
        NovaPreferences.getBoolean(appContext, NovaPreferences.Keys.REDUCED_MOTION, false)
    )
        private set

    var orbStyle by mutableStateOf(
        NovaOrbStyle.fromStorage(NovaPreferences.getString(appContext, NovaPreferences.Keys.ORB_STYLE, NovaOrbStyle.NOVA.name))
    )
        private set

    var personality by mutableStateOf(
        Personality.fromStorage(NovaPreferences.getString(appContext, NovaPreferences.Keys.PERSONALITY, Personality.DEFAULT))
    )
        private set

    var assistantName by mutableStateOf(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME).ifBlank { AssistantBrand.NAME }
    )
        private set

    var userName by mutableStateOf(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.USER_NAME, "")
    )
        private set

    var language by mutableStateOf(
        LanguagePreference.fromStorage(NovaPreferences.getString(appContext, NovaPreferences.Keys.LANGUAGE, LanguagePreference.AUTO.name))
    )
        private set

    var voiceName by mutableStateOf(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.VOICE_NAME, "Aoede").ifBlank { "Aoede" }
    )
        private set

    var speechSpeed by mutableStateOf(
        NovaPreferences.getFloat(appContext, NovaPreferences.Keys.SPEECH_SPEED, 1.0f).coerceIn(0.5f, 2.0f)
    )
        private set

    var voiceVolume by mutableStateOf(
        NovaPreferences.getFloat(appContext, NovaPreferences.Keys.VOICE_VOLUME, 1.0f).coerceIn(0f, 1f)
    )
        private set

    var conversations by mutableStateOf(loadConversations(appContext))
        private set

    /** Local file path of the user-chosen hero avatar image ("" = none, show the orb). */
    var avatarPath by mutableStateOf(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.AVATAR_PATH, "")
    )
        private set

    fun applyAvatarPath(value: String) {
        avatarPath = value
        NovaPreferences.putString(appContext, NovaPreferences.Keys.AVATAR_PATH, value)
    }

    fun applyThemeMode(value: ThemeMode) {
        themeMode = value
        NovaPreferences.putString(appContext, NovaPreferences.Keys.THEME_MODE, value.name)
    }

    fun applyReducedMotion(value: Boolean) {
        reducedMotion = value
        NovaPreferences.putBoolean(appContext, NovaPreferences.Keys.REDUCED_MOTION, value)
    }

    fun applyOrbStyle(value: NovaOrbStyle) {
        orbStyle = value
        NovaPreferences.putString(appContext, NovaPreferences.Keys.ORB_STYLE, value.name)
    }

    fun applyPersonality(value: Personality) {
        personality = value
        NovaPreferences.putString(appContext, NovaPreferences.Keys.PERSONALITY, value.name)
        ioScope.launch { PersonalityRepository.setPersonality(appContext, value) }
    }

    fun applyAssistantName(value: String) {
        val clean = value.trim().ifBlank { AssistantBrand.NAME }
        assistantName = clean
        NovaPreferences.putString(appContext, NovaPreferences.Keys.ASSISTANT_NAME, clean)
        ioScope.launch { PersonalityRepository.setAssistantName(appContext, clean) }
    }

    fun applyUserName(value: String) {
        val clean = value.trim()
        userName = clean
        NovaPreferences.putString(appContext, NovaPreferences.Keys.USER_NAME, clean)
    }

    fun applyLanguage(value: LanguagePreference) {
        language = value
        NovaPreferences.putString(appContext, NovaPreferences.Keys.LANGUAGE, value.name)
        ioScope.launch { PersonalityRepository.setLanguage(appContext, value) }
    }

    fun applyVoiceName(value: String) {
        val clean = value.trim().ifBlank { "Aoede" }
        voiceName = clean
        NovaPreferences.putString(appContext, NovaPreferences.Keys.VOICE_NAME, clean)
        ioScope.launch { PersonalityRepository.setVoiceName(appContext, clean) }
    }

    fun applySpeechSpeed(value: Float) {
        val clamped = value.coerceIn(0.5f, 2.0f)
        speechSpeed = clamped
        NovaPreferences.putFloat(appContext, NovaPreferences.Keys.SPEECH_SPEED, clamped)
    }

    fun applyVoiceVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        voiceVolume = clamped
        NovaPreferences.putFloat(appContext, NovaPreferences.Keys.VOICE_VOLUME, clamped)
    }

    fun appendConversation(turn: ConversationTurn) {
        val next = (conversations + turn).takeLast(MAX_CONVERSATIONS)
        conversations = next
        NovaPreferences.putString(appContext, NovaPreferences.Keys.CONVERSATIONS, encodeConversations(next))
    }

    fun clearConversations() {
        conversations = emptyList()
        NovaPreferences.putString(appContext, NovaPreferences.Keys.CONVERSATIONS, "[]")
    }

    companion object {
        const val MAX_CONVERSATIONS = 200

        fun loadConversations(context: Context): List<ConversationTurn> {
            val raw = NovaPreferences.getString(context, NovaPreferences.Keys.CONVERSATIONS, "[]")
            return decodeConversations(raw)
        }

        fun decodeConversations(raw: String): List<ConversationTurn> = try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ConversationTurn.fromJson(o)
            }
        } catch (_: Exception) {
            emptyList()
        }

        fun encodeConversations(list: List<ConversationTurn>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}
