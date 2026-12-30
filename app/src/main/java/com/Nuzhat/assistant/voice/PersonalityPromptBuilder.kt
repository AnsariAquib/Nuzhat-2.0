package com.Nuzhat.assistant.voice

import com.Nuzhat.assistant.action.NuzhatCapabilityPrompts
import com.Nuzhat.assistant.data.AssistantBrand
import com.Nuzhat.assistant.data.LanguagePreference
import com.Nuzhat.assistant.data.Personality

/**
 * Builds the system instruction for a voice session.
 *
 * The prompt is assembled fresh every time (so personality/language/name changes take
 * effect on the next connection) and is deliberately short and spoken-friendly.
 */
object PersonalityPromptBuilder {

    fun build(
        personality: Personality,
        language: LanguagePreference,
        detectedLanguage: DetectedLanguage = DetectedLanguage.UNKNOWN,
        recap: String? = null,
        assistantName: String = AssistantBrand.NAME,
    ): String {
        val name = assistantName.ifBlank { AssistantBrand.NAME }
        val parts = mutableListOf<String>()

        // (a) Base identity.
        parts += "You are $name, a persistent personal voice assistant living on the user's phone. " +
            "Keep replies short and conversational, like spoken conversation."

        // (b) What this build can actually do (flavor-specific).
        parts += NuzhatCapabilityPrompts.toolInstruction(name)

        // (c) Personality.
        parts += personality.systemInstruction

        // (d) Language policy.
        parts += languagePolicy(language, detectedLanguage)

        // (e) Safety / behaviour guardrails.
        parts += "Safety and behaviour: never claim to be human or to have a body. " +
            "No sexually explicit content. If the user asks to change tone or topic, do it immediately. " +
            "Vary your phrasing; do not repeat the same canned line."

        // (f) Recap only when resuming an existing conversation.
        val recapClean = recap?.trim().orEmpty()
        if (recapClean.isNotEmpty()) {
            parts += "This is a continuing conversation - do not greet again. " +
                "Recap of what you were discussing:\n$recapClean"
        }

        return parts.joinToString("\n\n")
    }

    private fun languagePolicy(language: LanguagePreference, detected: DetectedLanguage): String =
        when (language) {
            LanguagePreference.AUTO -> {
                val hint = when (detected) {
                    DetectedLanguage.HINDI -> " Their last message was in Hindi."
                    DetectedLanguage.HINGLISH -> " Their last message was in Hinglish (Romanised Hindi)."
                    DetectedLanguage.ENGLISH -> " Their last message was in English."
                    DetectedLanguage.UNKNOWN -> ""
                }
                "Language: match the user's language turn by turn. " +
                    "Reply in Hindi (Devanagari) when they speak Hindi, in Hinglish when they mix Hindi and English, " +
                    "and in English when they speak English. Never translate what the user said back to them.$hint"
            }
            LanguagePreference.HINDI ->
                "Language: always reply in Hindi using Devanagari script. Do not switch to English unless the user asks."
            LanguagePreference.HINGLISH ->
                "Language: always reply in Hinglish (Hindi written in Latin letters). Do not use Devanagari unless the user asks."
            LanguagePreference.ENGLISH ->
                "Language: always reply in English. Do not switch languages unless the user asks."
        }
}
