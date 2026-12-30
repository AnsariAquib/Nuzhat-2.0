package com.Nuzhat.assistant.data

/** In which language the assistant should answer. */
enum class LanguagePreference(val displayName: String, val description: String) {
    AUTO("Auto", "follows whatever you speak"),
    HINDI("हिन्दी", "Answer in Hindi (Devanagari)"),
    HINGLISH("Hinglish", "Answer in Hindi written in Latin letters"),
    ENGLISH("English", "Answer in English");

    companion object {
        /** Storage fallback: unknown or missing values resolve to AUTO. */
        fun fromStorage(raw: String?): LanguagePreference =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}
