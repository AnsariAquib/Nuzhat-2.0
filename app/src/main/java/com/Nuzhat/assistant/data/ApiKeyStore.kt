package com.Nuzhat.assistant.data

import android.content.Context

/**
 * Stores the Gemini API key typed by the user in Settings.
 * The key never leaves the device, is never logged and is never hardcoded.
 */
object ApiKeyStore {

    private const val PREFS_NAME = "nova_prefs"
    private const val KEY_GEMINI_API_KEY = "gemini_api_key"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Returns the stored key or null when the user has not set one yet. */
    fun getKey(context: Context): String? = prefs(context).getString(KEY_GEMINI_API_KEY, null)

    /** Saves the key with surrounding whitespace removed. */
    fun saveKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
    }

    fun hasKey(context: Context): Boolean = !getKey(context).isNullOrBlank()

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_GEMINI_API_KEY).apply()
    }
}
